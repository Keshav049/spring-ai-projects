package com.example.assistant.source.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SourceChunkJpaRepository extends JpaRepository<SourceChunkEntity, UUID> {

    List<SourceChunkEntity> findBySourceVersionIdOrderByChunkSequence(UUID sourceVersionId);

    List<SourceChunkEntity> findBySourceDocumentIdAndSourceVersionIdOrderByChunkSequence(
            UUID sourceDocumentId,
            UUID sourceVersionId
    );

    boolean existsBySourceVersionId(UUID sourceVersionId);
}
