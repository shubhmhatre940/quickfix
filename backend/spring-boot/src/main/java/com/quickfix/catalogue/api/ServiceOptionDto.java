package com.quickfix.catalogue.api;

import java.util.UUID;

public record ServiceOptionDto(UUID serviceId, UUID categoryId, String slug, String nameEn, String requiredSkill) {}
