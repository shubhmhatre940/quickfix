package com.quickfix.catalogue.repository;

import com.quickfix.catalogue.domain.ServiceEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceRepository extends JpaRepository<ServiceEntity, UUID> {

    Optional<ServiceEntity> findBySlug(String slug);

    List<ServiceEntity> findAllByOrderByDisplayOrderAscSlugAsc();

    List<ServiceEntity> findByCategoryIdOrderByDisplayOrderAscSlugAsc(UUID categoryId);

    List<ServiceEntity> findByCategoryIdInAndActiveTrueOrderByDisplayOrderAscSlugAsc(List<UUID> categoryIds);

    long countByCategoryId(UUID categoryId);
}
