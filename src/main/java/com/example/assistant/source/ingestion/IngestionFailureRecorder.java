package com.example.assistant.source.ingestion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class IngestionFailureRecorder {

    private final SourceIngestionAttemptJpaRepository attemptRepository;

    public IngestionFailureRecorder(SourceIngestionAttemptJpaRepository attemptRepository) {
        this.attemptRepository = attemptRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(
            UUID sourceId,
            String inputChecksum,
            String fileName,
            String mediaType,
            String errorCode
    ) {
        attemptRepository.saveAndFlush(new SourceIngestionAttemptEntity(
                UUID.randomUUID(),
                sourceId,
                null,
                inputChecksum,
                fileName,
                mediaType,
                IngestionAttemptStatus.FAILED,
                errorCode
        ));
    }
}
