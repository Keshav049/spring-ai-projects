package com.example.assistant.source.ingestion;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class IngestionFailureRecorderTest {

    @Test
    void recordsFailureAndIncrementsBoundedFailureMetricWithoutSensitiveTags() {
        SourceIngestionAttemptJpaRepository repository = mock(SourceIngestionAttemptJpaRepository.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        IngestionFailureRecorder recorder = new IngestionFailureRecorder(repository, meterRegistry);

        recorder.record(
                UUID.randomUUID(), "a".repeat(64), "citizen-name.pdf", "application/pdf", "FILE_TOO_LARGE"
        );

        assertThat(meterRegistry.counter(
                "civicdesk.ingestion.failures", "error_code", "FILE_TOO_LARGE"
        ).count()).isEqualTo(1);
        assertThat(meterRegistry.getMeters().stream().flatMap(meter -> meter.getId().getTags().stream())
                .map(tag -> tag.getKey()).toList())
                .doesNotContain("file_name", "request_id", "actor", "content");
        verify(repository).saveAndFlush(any(SourceIngestionAttemptEntity.class));
    }

    @Test
    void normalizesUnexpectedErrorCodesBeforeUsingThemAsMetricTags() {
        SourceIngestionAttemptJpaRepository repository = mock(SourceIngestionAttemptJpaRepository.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        IngestionFailureRecorder recorder = new IngestionFailureRecorder(repository, meterRegistry);

        recorder.record(UUID.randomUUID(), null, "upload", "application/pdf", "Unsafe value");

        assertThat(meterRegistry.counter(
                "civicdesk.ingestion.failures", "error_code", "UNKNOWN"
        ).count()).isEqualTo(1);
    }
}
