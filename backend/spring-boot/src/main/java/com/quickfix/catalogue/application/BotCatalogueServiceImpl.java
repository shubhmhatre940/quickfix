package com.quickfix.catalogue.application;

import com.quickfix.catalogue.api.BotCataloguePageDto;
import com.quickfix.catalogue.api.BotCatalogueService;
import com.quickfix.catalogue.api.BotCategoryDto;
import com.quickfix.catalogue.api.BotIssueDto;
import com.quickfix.catalogue.api.BotServiceDto;
import com.quickfix.catalogue.api.LabelEntityType;
import com.quickfix.catalogue.api.TranslationReviewStatus;
import com.quickfix.catalogue.domain.LocalisedLabelEntity;
import com.quickfix.catalogue.domain.ServiceCategoryEntity;
import com.quickfix.catalogue.domain.ServiceEntity;
import com.quickfix.catalogue.domain.ServiceIssueTypeEntity;
import com.quickfix.catalogue.repository.LocalisedLabelRepository;
import com.quickfix.catalogue.repository.ServiceCategoryRepository;
import com.quickfix.catalogue.repository.ServiceIssueTypeRepository;
import com.quickfix.catalogue.repository.ServiceRepository;
import com.quickfix.shared.error.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BotCatalogueServiceImpl implements BotCatalogueService {

    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("en", "hi", "mr");
    private static final int MAX_PAGE_SIZE = 50;

    private final ServiceCategoryRepository categoryRepository;
    private final ServiceRepository serviceRepository;
    private final ServiceIssueTypeRepository issueTypeRepository;
    private final LocalisedLabelRepository labelRepository;
    private final BotCatalogueCache cache;
    private final Clock clock;

    public BotCatalogueServiceImpl(
            ServiceCategoryRepository categoryRepository,
            ServiceRepository serviceRepository,
            ServiceIssueTypeRepository issueTypeRepository,
            LocalisedLabelRepository labelRepository,
            BotCatalogueCache cache,
            Clock clock) {
        this.categoryRepository = categoryRepository;
        this.serviceRepository = serviceRepository;
        this.issueTypeRepository = issueTypeRepository;
        this.labelRepository = labelRepository;
        this.cache = cache;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public BotCataloguePageDto getActiveCatalogue(String languageCode, UUID categoryId, int page, int size) {
        String lang = normalizeLanguage(languageCode);
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Page index must be >= 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Page size must be between 1 and " + MAX_PAGE_SIZE);
        }

        String cacheKey =
                "lang=" + lang + "|cat=" + (categoryId != null ? categoryId : "ALL") + "|p=" + page + "|s=" + size;
        return cache.getOrLoad(cacheKey, cacheVersion -> loadActivePage(lang, categoryId, page, size, cacheVersion));
    }

    private BotCataloguePageDto loadActivePage(String lang, UUID categoryId, int page, int size, long cacheVersion) {
        List<ServiceCategoryEntity> allActiveCategories =
                categoryRepository.findByActiveTrueOrderByDisplayOrderAscSlugAsc();
        if (categoryId != null) {
            allActiveCategories = allActiveCategories.stream()
                    .filter(c -> c.getId().equals(categoryId))
                    .toList();
        }

        long totalCategories = allActiveCategories.size();
        int totalPages = totalCategories == 0 ? 0 : (int) Math.ceil((double) totalCategories / size);
        int fromIndex = Math.min(page * size, allActiveCategories.size());
        int toIndex = Math.min(fromIndex + size, allActiveCategories.size());
        List<ServiceCategoryEntity> pagedCategories = allActiveCategories.subList(fromIndex, toIndex);

        if (pagedCategories.isEmpty()) {
            return new BotCataloguePageDto(
                    lang, page, size, totalCategories, totalPages, cacheVersion, Instant.now(clock), List.of());
        }

        List<UUID> categoryIds =
                pagedCategories.stream().map(ServiceCategoryEntity::getId).toList();
        List<ServiceEntity> activeServices =
                serviceRepository.findByCategoryIdInAndActiveTrueOrderByDisplayOrderAscSlugAsc(categoryIds);
        List<UUID> serviceIds =
                activeServices.stream().map(ServiceEntity::getId).toList();
        List<ServiceIssueTypeEntity> activeIssues = serviceIds.isEmpty()
                ? List.of()
                : issueTypeRepository.findByServiceIdInAndActiveTrueOrderByDisplayOrderAscSlugAsc(serviceIds);
        List<UUID> issueIds =
                activeIssues.stream().map(ServiceIssueTypeEntity::getId).toList();

        Map<UUID, Map<String, LocalisedLabelEntity>> categoryLabels =
                indexLabels(labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.CATEGORY, categoryIds));
        Map<UUID, Map<String, LocalisedLabelEntity>> serviceLabels = serviceIds.isEmpty()
                ? Collections.emptyMap()
                : indexLabels(labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.SERVICE, serviceIds));
        Map<UUID, Map<String, LocalisedLabelEntity>> issueLabels = issueIds.isEmpty()
                ? Collections.emptyMap()
                : indexLabels(labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.ISSUE_TYPE, issueIds));

        Map<UUID, List<BotIssueDto>> issuesByService = new HashMap<>();
        for (ServiceIssueTypeEntity issue : activeIssues) {
            ResolvedLabel resolved = resolveLabel(issueLabels.get(issue.getId()), lang, issue.getSlug());
            issuesByService
                    .computeIfAbsent(issue.getServiceId(), ignored -> new ArrayList<>())
                    .add(new BotIssueDto(
                            issue.getId(),
                            issue.getSlug(),
                            issue.getDisplayOrder(),
                            resolved.text(),
                            resolved.languageUsed(),
                            resolved.status()));
        }

        Map<UUID, List<BotServiceDto>> servicesByCategory = new HashMap<>();
        for (ServiceEntity service : activeServices) {
            ResolvedLabel resolved = resolveLabel(serviceLabels.get(service.getId()), lang, service.getSlug());
            servicesByCategory
                    .computeIfAbsent(service.getCategoryId(), ignored -> new ArrayList<>())
                    .add(new BotServiceDto(
                            service.getId(),
                            service.getCategoryId(),
                            service.getSlug(),
                            service.getDisplayOrder(),
                            resolved.text(),
                            resolved.languageUsed(),
                            resolved.status(),
                            service.getQuotePolicy(),
                            service.getRequiredSkill(),
                            List.copyOf(issuesByService.getOrDefault(service.getId(), List.of()))));
        }

        List<BotCategoryDto> categories = new ArrayList<>();
        for (ServiceCategoryEntity category : pagedCategories) {
            ResolvedLabel resolved = resolveLabel(categoryLabels.get(category.getId()), lang, category.getSlug());
            categories.add(new BotCategoryDto(
                    category.getId(),
                    category.getSlug(),
                    category.getDisplayOrder(),
                    category.getIconKey(),
                    resolved.text(),
                    resolved.languageUsed(),
                    resolved.status(),
                    List.copyOf(servicesByCategory.getOrDefault(category.getId(), List.of()))));
        }

        return new BotCataloguePageDto(
                lang,
                page,
                size,
                totalCategories,
                totalPages,
                cacheVersion,
                Instant.now(clock),
                List.copyOf(categories));
    }

    private String normalizeLanguage(String languageCode) {
        if (languageCode == null || languageCode.isBlank()) {
            return "en";
        }
        String normalized = languageCode.trim().toLowerCase(Locale.ROOT);
        if (!SUPPORTED_LANGUAGES.contains(normalized)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_FAILED",
                    "Unsupported language '" + languageCode + "'. Supported languages are en, hi, mr.");
        }
        return normalized;
    }

    private Map<UUID, Map<String, LocalisedLabelEntity>> indexLabels(List<LocalisedLabelEntity> labels) {
        Map<UUID, Map<String, LocalisedLabelEntity>> indexed = new HashMap<>();
        for (LocalisedLabelEntity label : labels) {
            indexed.computeIfAbsent(label.getEntityId(), ignored -> new HashMap<>())
                    .put(label.getLanguageCode(), label);
        }
        return indexed;
    }

    private ResolvedLabel resolveLabel(
            Map<String, LocalisedLabelEntity> byLang, String requestedLang, String fallback) {
        if (byLang != null) {
            LocalisedLabelEntity exact = byLang.get(requestedLang);
            if (exact != null) {
                return new ResolvedLabel(
                        exact.getLabelText(), exact.getLanguageCode(), exact.getTranslationReviewStatus());
            }
            LocalisedLabelEntity english = byLang.get("en");
            if (english != null) {
                return new ResolvedLabel(
                        english.getLabelText(), english.getLanguageCode(), english.getTranslationReviewStatus());
            }
        }
        return new ResolvedLabel(fallback, "en", TranslationReviewStatus.NEEDS_REVIEW);
    }

    private record ResolvedLabel(String text, String languageUsed, TranslationReviewStatus status) {}
}
