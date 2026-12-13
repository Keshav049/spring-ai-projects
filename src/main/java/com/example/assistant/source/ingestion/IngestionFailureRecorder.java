package com.example.assistant.source.ingestion;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.Set;

@Service
public class IngestionFailureRecorder {

    private static final Set<String> METRIC_ERROR_CODES = Set.of(
            "EMPTY_FILE",
            "INVALID_TEXT_ENCODING",
            "INVALID_TEXT_CONTENT",
            "UNSUPPORTED_FILE_TYPE",
            "ENCRYPTED_PDF",
            "PDF_PAGE_LIMIT_EXCEEDED",
            "DOCUMENT_TEXT_LIMIT_EXCEEDED",
            "UNREADABLE_PDF",
            "PDF_TEXT_UNAVAILABLE",
            "EMPTY_EXTRACTED_CONTENT",
            "FILE_TYPE_MISMATCH",
            "INVALID_FILE_NAME",
            "INVALID_MEDIA_TYPE",
            "HEADING_TOO_LARGE",
            "UNSPLITTABLE_TEXT",
            "FILE_TOO_LARGE",
            "UNREADABLE_UPLOAD",
            "DUPLICATE_CONTENT",
            "INGESTION_FAILED"
    );

    private final SourceIngestionAttemptJpaRepository attemptRepository;
    private final MeterRegistry meterRegistry;

    public IngestionFailureRecorder(
            SourceIngestionAttemptJpaRepository attemptRepository,
            MeterRegistry meterRegistry
    ) {
        this.attemptRepository = attemptRepository;
        this.meterRegistry = meterRegistry;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(
            UUID sourceId,
            String inputChecksum,
            String fileName,
            String mediaType,
            String errorCode
    ) {
        meterRegistry.counter("civicdesk.ingestion.failures", "error_code", safeErrorCode(errorCode))
                .increment();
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

    private static String safeErrorCode(String errorCode) {
        return METRIC_ERROR_CODES.contains(errorCode) ? errorCode : "UNKNOWN";
    }
}
