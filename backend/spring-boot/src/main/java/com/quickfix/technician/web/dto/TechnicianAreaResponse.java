package com.quickfix.technician.web.dto;

import java.util.UUID;

public record TechnicianAreaResponse(UUID id, UUID serviceAreaId, String areaName, boolean active, int priority) {}
