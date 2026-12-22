package com.quickfix.presence.repository;

import com.quickfix.presence.domain.TechnicianPresenceEntity;
import java.time.Instant;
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

    @Query(
            value = "SELECT technician_id AS \"technicianId\", "
                    + "ST_Y(latest_location::geometry) AS latitude, "
                    + "ST_X(latest_location::geometry) AS longitude "
                    + "FROM technician_presence WHERE latest_location IS NOT NULL",
            nativeQuery = true)
    List<TechnicianCoordinateProjection> findAllLatestCoordinates();

    /**
     * PostGIS geography radius filter using ST_DWithin (indexed by technician_presence_location_gix)
     * and ST_Distance for exact spherical distance in meters.
     */
    @Query(
            value = "SELECT tp.technician_id AS \"technicianId\", "
                    + "ST_Y(tp.latest_location::geometry) AS latitude, "
                    + "ST_X(tp.latest_location::geometry) AS longitude, "
                    + "tp.latest_accuracy_m AS \"accuracyM\", "
                    + "tp.latest_location_at AS \"locationAt\", "
                    + "tp.location_state AS \"locationState\", "
                    + "CAST(ROUND(ST_Distance(tp.latest_location, "
                    + "  ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography)) AS INTEGER) AS \"distanceMeters\" "
                    + "FROM technician_presence tp "
                    + "WHERE tp.is_online = TRUE "
                    + "  AND tp.status = 'AVAILABLE' "
                    + "  AND tp.location_sharing_enabled = TRUE "
                    + "  AND tp.location_state IN ('LIVE', 'DEGRADED') "
                    + "  AND tp.online_until IS NOT NULL AND tp.online_until > :now "
                    + "  AND tp.latest_location IS NOT NULL "
                    + "  AND tp.latest_location_at IS NOT NULL AND tp.latest_location_at >= :freshAfter "
                    + "  AND ST_DWithin(tp.latest_location, "
                    + "      ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :maxMeters) "
                    + "  AND ST_Distance(tp.latest_location, "
                    + "      ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography) >= :minMeters "
                    + "ORDER BY \"distanceMeters\" ASC",
            nativeQuery = true)
    List<PostGisCandidateProjection> findFreshCandidatesWithinBand(
            @Param("lat") double latitude,
            @Param("lng") double longitude,
            @Param("minMeters") double minMeters,
            @Param("maxMeters") double maxMeters,
            @Param("freshAfter") Instant freshAfter,
            @Param("now") Instant now);

    interface LatestCoordinateProjection {
        Double getLatitude();

        Double getLongitude();
    }

    interface TechnicianCoordinateProjection {
        UUID getTechnicianId();

        Double getLatitude();

        Double getLongitude();
    }

    interface PostGisCandidateProjection {
        UUID getTechnicianId();

        Double getLatitude();

        Double getLongitude();

        Float getAccuracyM();

        Instant getLocationAt();

        String getLocationState();

        Integer getDistanceMeters();
    }
}
