package com.example.assistant.feedback;

import com.example.assistant.config.PrivacyProperties;
import com.example.assistant.dto.CivicDeskChatResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class CivicDeskAnswerRecorder {

    private final CivicDeskAnswerJpaRepository answerRepository;
    private final PrivacyProperties privacyProperties;

    public CivicDeskAnswerRecorder(
            CivicDeskAnswerJpaRepository answerRepository,
            PrivacyProperties privacyProperties
    ) {
        this.answerRepository = answerRepository;
        this.privacyProperties = privacyProperties;
    }

    @Transactional
    public void record(CivicDeskChatResponse response) {
        UUID requestId = UUID.fromString(response.requestId());
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        answerRepository.save(new CivicDeskAnswerEntity(
                requestId,
                response.answer(),
                response.status(),
                response.answerLanguage(),
                now,
                now.plus(privacyProperties.answerContentRetentionDays(), ChronoUnit.DAYS),
                now.plus(privacyProperties.feedbackRetentionDays(), ChronoUnit.DAYS)
        ));
    }
}
