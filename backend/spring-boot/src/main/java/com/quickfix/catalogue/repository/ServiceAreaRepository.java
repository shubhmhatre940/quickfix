package com.quickfix.catalogue.repository;

import com.quickfix.catalogue.domain.ServiceAreaEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServiceAreaRepository extends JpaRepository<ServiceAreaEntity, UUID> {

    Optional<ServiceAreaEntity> findByCode(String code);

    List<ServiceAreaEntity> findAllByOrderByNameAsc();

    @Modifying
    @Query(
            value = "UPDATE service_areas SET centroid = ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography "
                    + "WHERE id = :id",
            nativeQuery = true)
    void updateCentroid(@Param("id") UUID id, @Param("lng") double longitude, @Param("lat") double latitude);

    @Query(
            value = "SELECT id AS id, ST_Y(centroid::geometry) AS latitude, ST_X(centroid::geometry) AS longitude "
                    + "FROM service_areas WHERE centroid IS NOT NULL",
            nativeQuery = true)
    List<AreaCentroidProjection> findAllCentroids();

    @Query(
            value = "SELECT id FROM service_areas "
                    + "WHERE active = TRUE AND centroid IS NOT NULL "
                    + "AND ST_DWithin(centroid, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :maxMeters) "
                    + "ORDER BY ST_Distance(centroid, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography) ASC "
                    + "LIMIT 1",
            nativeQuery = true)
    Optional<UUID> findNearestActiveAreaId(
            @Param("lat") double latitude, @Param("lng") double longitude, @Param("maxMeters") double maxMeters);

    interface AreaCentroidProjection {
        UUID getId();

        Double getLatitude();

        Double getLongitude();
    }
}
