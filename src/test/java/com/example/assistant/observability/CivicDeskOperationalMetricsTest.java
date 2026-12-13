package com.example.assistant.observability;

import com.example.assistant.dto.CivicDeskAnswerStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class CivicDeskOperationalMetricsTest {

    @Test
    void recordsRequestLatencyAbstentionRetrievalAndNoResultWithoutUserLabels() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        CivicDeskOperationalMetrics metrics = new CivicDeskOperationalMetrics(registry);

        var sample = metrics.startChat();
        metrics.finishChat(sample, CivicDeskAnswerStatus.INSUFFICIENT_EVIDENCE);
        metrics.recordRetrieval(Duration.ofMillis(12), true);

        assertThat(registry.counter("civicdesk.chat.requests").count()).isEqualTo(1);
        assertThat(registry.timer("civicdesk.chat.latency").count()).isEqualTo(1);
        assertThat(registry.counter("civicdesk.chat.abstentions",
                "status", "insufficient_evidence").count()).isEqualTo(1);
        assertThat(registry.timer("civicdesk.retrieval.latency").count()).isEqualTo(1);
        assertThat(registry.counter("civicdesk.retrieval.no_result").count()).isEqualTo(1);
        assertThat(registry.getMeters().stream().flatMap(meter -> meter.getId().getTags().stream())
                .map(tag -> tag.getKey()).toList())
                .doesNotContain("question", "requestId", "actor", "user");
    }
}
