package com.quickfix.catalogue.repository;

import com.quickfix.catalogue.api.LabelEntityType;
import com.quickfix.catalogue.domain.LocalisedLabelEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocalisedLabelRepository extends JpaRepository<LocalisedLabelEntity, UUID> {

    List<LocalisedLabelEntity> findByEntityTypeAndEntityIdIn(LabelEntityType entityType, Collection<UUID> entityIds);

    List<LocalisedLabelEntity> findByEntityTypeAndEntityId(LabelEntityType entityType, UUID entityId);

    Optional<LocalisedLabelEntity> findByEntityTypeAndEntityIdAndLanguageCode(
            LabelEntityType entityType, UUID entityId, String languageCode);

    void deleteByEntityTypeAndEntityId(LabelEntityType entityType, UUID entityId);
}
