package com.quickfix.technician.web.dto;

import com.quickfix.catalogue.api.AreaOptionDto;
import com.quickfix.catalogue.api.ServiceOptionDto;
import java.util.List;

public record TechnicianCatalogOptionsResponse(List<ServiceOptionDto> services, List<AreaOptionDto> areas) {}
