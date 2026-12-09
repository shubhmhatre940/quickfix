package com.quickfix.catalogue.web;

import com.quickfix.catalogue.api.BotCataloguePageDto;
import com.quickfix.catalogue.api.BotCatalogueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/catalog")
@Tag(name = "Public Bot Catalogue", description = "Short-lived cached active service catalogue for WhatsApp bot menus")
public class PublicBotCatalogueController {

    private final BotCatalogueService botCatalogueService;

    public PublicBotCatalogueController(BotCatalogueService botCatalogueService) {
        this.botCatalogueService = botCatalogueService;
    }

    @GetMapping("/active")
    @Operation(summary = "Return paginated active categories, services, and issues in the requested language")
    public BotCataloguePageDto getActiveCatalogue(
            @RequestParam(defaultValue = "en") String lang,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return botCatalogueService.getActiveCatalogue(lang, categoryId, page, size);
    }
}
