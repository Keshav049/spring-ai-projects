package com.example.assistant.feedback;

import com.example.assistant.dto.CivicDeskFeedbackRequest;
import com.example.assistant.dto.CivicDeskFeedbackResponse;
import com.example.assistant.exception.DuplicateResourceException;
import com.example.assistant.service.CivicDeskSensitiveInputRedactor;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class CivicDeskFeedbackService {

    private final CivicDeskAnswerJpaRepository answerRepository;
    private final CivicDeskFeedbackJpaRepository feedbackRepository;
    private final CivicDeskSensitiveInputRedactor redactor;
    private final MeterRegistry meterRegistry;

    public CivicDeskFeedbackService(
            CivicDeskAnswerJpaRepository answerRepository,
            CivicDeskFeedbackJpaRepository feedbackRepository,
            CivicDeskSensitiveInputRedactor redactor,
            MeterRegistry meterRegistry
    ) {
        this.answerRepository = answerRepository;
        this.feedbackRepository = feedbackRepository;
        this.redactor = redactor;
        this.meterRegistry = meterRegistry;
    }

    @Transactional
    public CivicDeskFeedbackResponse submit(CivicDeskFeedbackRequest request) {
        CivicDeskAnswerEntity answer = answerRepository.findById(request.requestId())
                .orElseThrow(FeedbackAnswerNotFoundException::new);
        if (!answerRepository.existsByRequestIdAndExpiresAtAfter(request.requestId(), Instant.now())) {
            throw new FeedbackAnswerNotFoundException();
        }
        if (feedbackRepository.existsByAnswer_RequestId(request.requestId())) {
            throw new DuplicateResourceException("Feedback was already submitted for this answer");
        }
        String explanation = request.explanation() == null || request.explanation().isBlank()
                ? null : redactor.redact(request.explanation().strip());
        Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        CivicDeskFeedbackEntity saved = feedbackRepository.saveAndFlush(new CivicDeskFeedbackEntity(
                UUID.randomUUID(),
                answer,
                request.type(),
                explanation,
                createdAt,
                answer.getExpiresAt()
        ));
        meterRegistry.counter("civicdesk.feedback.submissions", "type",
                request.type().name().toLowerCase(java.util.Locale.ROOT)).increment();
        return new CivicDeskFeedbackResponse(
                saved.getId(), request.requestId(), saved.getFeedbackType(), saved.getCreatedAt()
        );
    }
}
