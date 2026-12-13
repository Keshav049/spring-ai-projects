package com.example.assistant.source.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SourceIngestionAttemptJpaRepository
        extends JpaRepository<SourceIngestionAttemptEntity, UUID> {

    List<SourceIngestionAttemptEntity> findTop50BySourceDocumentIdOrderByCreatedAtDesc(UUID sourceDocumentId);
}
