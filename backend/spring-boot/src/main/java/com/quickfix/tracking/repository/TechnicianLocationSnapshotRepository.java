package com.quickfix.tracking.repository;

import com.quickfix.tracking.domain.TechnicianLocationSnapshotEntity;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TechnicianLocationSnapshotRepository extends JpaRepository<TechnicianLocationSnapshotEntity, UUID> {

    long countByTechnicianId(UUID technicianId);

    @Modifying
    @Query(
            value = "INSERT INTO technician_location_snapshots "
                    + "(id, technician_id, session_id, location, accuracy_m, source, location_mode, "
                    + "request_context_id, recorded_at, ingested_at) "
                    + "VALUES (:id, :techId, :sessionId, "
                    + "ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, "
                    + ":accuracyM, :source, :locationMode, :requestContextId, :recordedAt, :ingestedAt)",
            nativeQuery = true)
    void insertSnapshot(
            @Param("id") UUID id,
            @Param("techId") UUID technicianId,
            @Param("sessionId") UUID sessionId,
            @Param("lng") double longitude,
            @Param("lat") double latitude,
            @Param("accuracyM") float accuracyM,
            @Param("source") String source,
            @Param("locationMode") String locationMode,
            @Param("requestContextId") UUID requestContextId,
            @Param("recordedAt") Instant recordedAt,
            @Param("ingestedAt") Instant ingestedAt);

    @Modifying
    @Query(value = "DELETE FROM technician_location_snapshots WHERE recorded_at < :cutoff", nativeQuery = true)
    int deleteSnapshotsOlderThan(@Param("cutoff") Instant cutoff);
}
