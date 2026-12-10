package com.quickfix.catalogue.api;

import java.util.UUID;

public record AreaOptionDto(UUID areaId, String code, String name, String pincode, String timezone) {}
