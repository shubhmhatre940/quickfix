package com.quickfix.catalogue.application;

import com.quickfix.catalogue.api.AreaOptionDto;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.catalogue.api.LabelEntityType;
import com.quickfix.catalogue.api.ServiceOptionDto;
import com.quickfix.catalogue.api.ServiceRefDto;
import com.quickfix.catalogue.domain.LocalisedLabelEntity;
import com.quickfix.catalogue.domain.ServiceAreaEntity;
import com.quickfix.catalogue.domain.ServiceCategoryEntity;
import com.quickfix.catalogue.domain.ServiceEntity;
import com.quickfix.catalogue.repository.LocalisedLabelRepository;
import com.quickfix.catalogue.repository.ServiceAreaRepository;
import com.quickfix.catalogue.repository.ServiceCategoryRepository;
import com.quickfix.catalogue.repository.ServiceRepository;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogueLookupServiceImpl implements CatalogueLookupService {

    private final ServiceCategoryRepository categoryRepository;
    private final ServiceRepository serviceRepository;
    private final ServiceAreaRepository areaRepository;
    private final LocalisedLabelRepository labelRepository;

    public CatalogueLookupServiceImpl(
            ServiceCategoryRepository categoryRepository,
            ServiceRepository serviceRepository,
            ServiceAreaRepository areaRepository,
            LocalisedLabelRepository labelRepository) {
        this.categoryRepository = categoryRepository;
        this.serviceRepository = serviceRepository;
        this.areaRepository = areaRepository;
        this.labelRepository = labelRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceRefDto> findServiceById(UUID serviceId) {
        if (serviceId == null) {
            return Optional.empty();
        }
        return serviceRepository.findById(serviceId).map(service -> {
            String categorySlug = categoryRepository
                    .findById(service.getCategoryId())
                    .map(ServiceCategoryEntity::getSlug)
                    .orElse("");
            return new ServiceRefDto(
                    service.getId(),
                    service.getCategoryId(),
                    service.getSlug(),
                    categorySlug,
                    service.isActive(),
                    service.getRequiredSkill());
        });
    }

    @Override
    @Transactional(readOnly = true)
    public boolean categoryExists(UUID categoryId) {
        return categoryId != null && categoryRepository.existsById(categoryId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean areaExists(UUID areaId) {
        return areaId != null && areaRepository.existsById(areaId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> findServiceEnglishNames(Collection<UUID> serviceIds) {
        Set<UUID> ids = sanitize(serviceIds);
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<UUID, String> result = new HashMap<>();
        for (ServiceEntity service : serviceRepository.findAllById(ids)) {
            result.put(service.getId(), service.getSlug());
        }
        for (LocalisedLabelEntity label : labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.SERVICE, ids)) {
            if ("en".equals(label.getLanguageCode())) {
                result.put(label.getEntityId(), label.getLabelText());
            }
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> findCategoryEnglishNames(Collection<UUID> categoryIds) {
        Set<UUID> ids = sanitize(categoryIds);
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<UUID, String> result = new HashMap<>();
        for (ServiceCategoryEntity category : categoryRepository.findAllById(ids)) {
            result.put(category.getId(), category.getSlug());
        }
        for (LocalisedLabelEntity label :
                labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.CATEGORY, ids)) {
            if ("en".equals(label.getLanguageCode())) {
                result.put(label.getEntityId(), label.getLabelText());
            }
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> findAreaNames(Collection<UUID> areaIds) {
        Set<UUID> ids = sanitize(areaIds);
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<UUID, String> result = new HashMap<>();
        for (ServiceAreaEntity area : areaRepository.findAllById(ids)) {
            result.put(area.getId(), area.getName() + " (" + area.getPincode() + ")");
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceOptionDto> listActiveServices() {
        List<ServiceEntity> activeServices = serviceRepository.findAllByOrderByDisplayOrderAscSlugAsc().stream()
                .filter(ServiceEntity::isActive)
                .toList();
        if (activeServices.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = activeServices.stream().map(ServiceEntity::getId).toList();
        Map<UUID, String> names = findServiceEnglishNames(ids);
        return activeServices.stream()
                .map(s -> new ServiceOptionDto(
                        s.getId(),
                        s.getCategoryId(),
                        s.getSlug(),
                        names.getOrDefault(s.getId(), s.getSlug()),
                        s.getRequiredSkill()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AreaOptionDto> listActiveAreas() {
        return areaRepository.findAllByOrderByNameAsc().stream()
                .filter(ServiceAreaEntity::isActive)
                .map(a -> new AreaOptionDto(a.getId(), a.getCode(), a.getName(), a.getPincode(), a.getTimezone()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AreaOptionDto> findNearestActiveArea(double latitude, double longitude, double maxMeters) {
        return areaRepository
                .findNearestActiveAreaId(latitude, longitude, maxMeters)
                .flatMap(areaRepository::findById)
                .filter(ServiceAreaEntity::isActive)
                .map(a -> new AreaOptionDto(a.getId(), a.getCode(), a.getName(), a.getPincode(), a.getTimezone()));
    }

    private Set<UUID> sanitize(Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptySet();
        }
        return ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
