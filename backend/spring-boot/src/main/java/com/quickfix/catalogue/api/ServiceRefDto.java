package com.quickfix.catalogue.api;

import java.util.UUID;

public record ServiceRefDto(
        UUID serviceId, UUID categoryId, String slug, String categorySlug, boolean active, String requiredSkill) {}
