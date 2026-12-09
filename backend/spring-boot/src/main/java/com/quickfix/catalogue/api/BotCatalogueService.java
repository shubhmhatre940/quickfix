package com.quickfix.catalogue.api;

import java.util.UUID;

public interface BotCatalogueService {

    BotCataloguePageDto getActiveCatalogue(String languageCode, UUID categoryId, int page, int size);
}
