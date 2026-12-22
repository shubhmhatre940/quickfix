package com.quickfix.technician.repository;

import com.quickfix.technician.api.TechnicianVerificationStatus;
import com.quickfix.technician.domain.TechnicianEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TechnicianRepository extends JpaRepository<TechnicianEntity, UUID> {

    List<TechnicianEntity> findAllByOrderByCreatedAtDesc();

    List<TechnicianEntity> findByVerificationStatusOrderByCreatedAtDesc(TechnicianVerificationStatus status);

    @Modifying
    @Query(
            value = "UPDATE technicians "
                    + "SET base_location = ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography "
                    + "WHERE user_id = :userId",
            nativeQuery = true)
    void updateBaseLocation(
            @Param("userId") UUID userId, @Param("lng") double longitude, @Param("lat") double latitude);

    @Query(
            value = "SELECT user_id AS \"technicianId\", ST_Y(base_location::geometry) AS latitude, "
                    + "ST_X(base_location::geometry) AS longitude "
                    + "FROM technicians WHERE base_location IS NOT NULL",
            nativeQuery = true)
    List<BaseCoordinateProjection> findAllBaseCoordinates();

    @Query(
            value = "SELECT user_id AS \"technicianId\", ST_Y(base_location::geometry) AS latitude, "
                    + "ST_X(base_location::geometry) AS longitude "
                    + "FROM technicians WHERE user_id = :userId AND base_location IS NOT NULL",
            nativeQuery = true)
    Optional<BaseCoordinateProjection> findBaseCoordinate(@Param("userId") UUID userId);

    interface BaseCoordinateProjection {
        UUID getTechnicianId();

        Double getLatitude();

        Double getLongitude();
    }
}
