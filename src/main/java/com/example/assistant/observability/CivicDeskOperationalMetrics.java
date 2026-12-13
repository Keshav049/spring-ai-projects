package com.example.assistant.observability;

import com.example.assistant.dto.CivicDeskAnswerStatus;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class CivicDeskOperationalMetrics {

    private final MeterRegistry meterRegistry;

    public CivicDeskOperationalMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public Timer.Sample startChat() {
        meterRegistry.counter("civicdesk.chat.requests").increment();
        return Timer.start(meterRegistry);
    }

    public void finishChat(Timer.Sample sample, CivicDeskAnswerStatus status) {
        sample.stop(meterRegistry.timer("civicdesk.chat.latency"));
        meterRegistry.counter("civicdesk.chat.responses", "status",
                status.name().toLowerCase(java.util.Locale.ROOT)).increment();
        if (status == CivicDeskAnswerStatus.INSUFFICIENT_EVIDENCE
                || status == CivicDeskAnswerStatus.SOURCE_UNAVAILABLE) {
            meterRegistry.counter("civicdesk.chat.abstentions", "status",
                    status.name().toLowerCase(java.util.Locale.ROOT)).increment();
        }
    }

    public void failChat(Timer.Sample sample) {
        sample.stop(meterRegistry.timer("civicdesk.chat.latency"));
        meterRegistry.counter("civicdesk.chat.failures").increment();
    }

    public void recordRetrieval(Duration latency, boolean noResults) {
        meterRegistry.timer("civicdesk.retrieval.latency").record(latency);
        if (noResults) {
            meterRegistry.counter("civicdesk.retrieval.no_result").increment();
        }
    }
}
