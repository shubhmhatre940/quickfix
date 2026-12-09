package com.quickfix.catalogue.repository;

import com.quickfix.catalogue.domain.ServiceCategoryEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceCategoryRepository extends JpaRepository<ServiceCategoryEntity, UUID> {

    Optional<ServiceCategoryEntity> findBySlug(String slug);

    List<ServiceCategoryEntity> findAllByOrderByDisplayOrderAscSlugAsc();

    List<ServiceCategoryEntity> findByActiveTrueOrderByDisplayOrderAscSlugAsc();
}
