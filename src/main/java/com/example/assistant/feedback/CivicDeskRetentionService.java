package com.example.assistant.feedback;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CivicDeskRetentionService {

    private final CivicDeskAnswerJpaRepository answerRepository;

    public CivicDeskRetentionService(CivicDeskAnswerJpaRepository answerRepository) {
        this.answerRepository = answerRepository;
    }

    @Scheduled(cron = "${app.privacy.cleanup-cron:0 0 2 * * *}")
    @Transactional
    public RetentionResult cleanExpiredRecords() {
        Instant now = Instant.now();
        int clearedAnswerTexts = answerRepository.clearExpiredAnswerText(now);
        int deletedAnswers = answerRepository.deleteExpiredAnswers(now);
        return new RetentionResult(clearedAnswerTexts, deletedAnswers);
    }

    public record RetentionResult(int clearedAnswerTexts, int deletedAnswers) {
    }
}
