package com.example.assistant.source.persistence;

import com.example.assistant.source.domain.SourceVersionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SourceVersionJpaRepository extends JpaRepository<SourceVersionEntity, UUID> {

    @Query("select coalesce(max(version.versionNumber), 0) "
            + "from SourceVersionEntity version where version.sourceDocument.id = :sourceId")
    int findMaximumVersionNumber(@Param("sourceId") UUID sourceId);

    boolean existsBySourceDocument_IdAndContentChecksum(UUID sourceId, String contentChecksum);

    Optional<SourceVersionEntity> findByIdAndSourceDocument_Id(UUID id, UUID sourceId);

    List<SourceVersionEntity> findBySourceDocument_IdAndIngestionStatusInOrderByVersionNumberDesc(
            UUID sourceId,
            Collection<SourceVersionStatus> statuses
    );

    List<SourceVersionEntity> findBySourceDocument_IdOrderByVersionNumberDesc(UUID sourceId);

    List<SourceVersionEntity> findByIdIn(Collection<UUID> ids);
}
