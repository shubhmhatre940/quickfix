package com.quickfix.catalogue.web.dto;

import java.time.Instant;
import java.util.UUID;

public record ServiceAreaResponse(
        UUID id,
        String code,
        String name,
        String locality,
        String city,
        String state,
        String pincode,
        String timezone,
        Double centroidLat,
        Double centroidLng,
        boolean active,
        int version,
        String updatedByName,
        Instant updatedAt) {}
