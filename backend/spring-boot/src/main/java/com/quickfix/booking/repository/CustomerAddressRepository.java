package com.quickfix.booking.repository;

import com.quickfix.booking.domain.CustomerAddressEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerAddressRepository extends JpaRepository<CustomerAddressEntity, UUID> {

    @Modifying
    @Query(
            value = "UPDATE customer_addresses "
                    + "SET location = ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography "
                    + "WHERE id = :id",
            nativeQuery = true)
    void updateLocationPoint(@Param("id") UUID id, @Param("lng") double longitude, @Param("lat") double latitude);
}
