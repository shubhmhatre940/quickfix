package com.quickfix.catalogue.web.dto;

import java.util.UUID;

public record CatalogueActionResponse(UUID id, String outcome, boolean active, int version, String message) {}
