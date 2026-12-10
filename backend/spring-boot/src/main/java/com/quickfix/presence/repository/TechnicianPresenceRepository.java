package com.quickfix.presence.repository;

import com.quickfix.presence.domain.TechnicianPresenceEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TechnicianPresenceRepository extends JpaRepository<TechnicianPresenceEntity, UUID> {

    List<TechnicianPresenceEntity> findByOnlineTrue();

    @Modifying
    @Query(
            value = "UPDATE technician_presence "
                    + "SET latest_location = ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography "
                    + "WHERE technician_id = :techId",
            nativeQuery = true)
    void updateLatestLocation(
            @Param("techId") UUID technicianId, @Param("lng") double longitude, @Param("lat") double latitude);

    @Query(
            value = "SELECT ST_Y(latest_location::geometry) AS latitude, ST_X(latest_location::geometry) AS longitude "
                    + "FROM technician_presence WHERE technician_id = :techId AND latest_location IS NOT NULL",
            nativeQuery = true)
    Optional<LatestCoordinateProjection> findLatestCoordinate(@Param("techId") UUID technicianId);

    interface LatestCoordinateProjection {
        Double getLatitude();

        Double getLongitude();
    }
}
