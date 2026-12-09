package com.quickfix.catalogue.repository;

import com.quickfix.catalogue.domain.ServiceIssueTypeEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceIssueTypeRepository extends JpaRepository<ServiceIssueTypeEntity, UUID> {

    Optional<ServiceIssueTypeEntity> findBySlug(String slug);

    List<ServiceIssueTypeEntity> findByServiceIdInOrderByDisplayOrderAscSlugAsc(Collection<UUID> serviceIds);

    List<ServiceIssueTypeEntity> findByServiceIdInAndActiveTrueOrderByDisplayOrderAscSlugAsc(
            Collection<UUID> serviceIds);

    long countByServiceId(UUID serviceId);
}
