package com.quickfix.catalogue.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface CatalogueLookupService {

    Optional<ServiceRefDto> findServiceById(UUID serviceId);

    boolean categoryExists(UUID categoryId);

    boolean areaExists(UUID areaId);

    Map<UUID, String> findServiceEnglishNames(Collection<UUID> serviceIds);

    Map<UUID, String> findCategoryEnglishNames(Collection<UUID> categoryIds);

    Map<UUID, String> findAreaNames(Collection<UUID> areaIds);

    List<ServiceOptionDto> listActiveServices();

    List<AreaOptionDto> listActiveAreas();

    Optional<AreaOptionDto> findNearestActiveArea(double latitude, double longitude, double maxMeters);
}
