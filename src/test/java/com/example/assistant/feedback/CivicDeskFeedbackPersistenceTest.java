package com.example.assistant.feedback;

import com.example.assistant.dto.CivicDeskAnswerStatus;
import com.example.assistant.dto.CivicDeskChatResponse;
import com.example.assistant.dto.CivicDeskFeedbackRequest;
import com.example.assistant.dto.CivicDeskFeedbackType;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class CivicDeskFeedbackPersistenceTest {

    @Autowired
    private CivicDeskAnswerRecorder answerRecorder;

    @Autowired
    private CivicDeskFeedbackService feedbackService;

    @Autowired
    private CivicDeskFeedbackJpaRepository feedbackRepository;

    @Autowired
    private CivicDeskAnswerJpaRepository answerRepository;

    @Autowired
    private CivicDeskRetentionService retentionService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void persistsFeedbackAgainstTheRecordedAnswerAndRedactsExplanation() {
        UUID requestId = recordAnswer();
        double feedbackCountBefore = meterRegistry.counter(
                "civicdesk.feedback.submissions", "type", "incorrect_citation"
        ).count();

        var result = feedbackService.submit(new CivicDeskFeedbackRequest(
                requestId, CivicDeskFeedbackType.INCORRECT_CITATION,
                "Email citizen@example.com; phone 9123456789"
        ));

        assertThat(result.requestId()).isEqualTo(requestId);
        assertThat(result.type()).isEqualTo(CivicDeskFeedbackType.INCORRECT_CITATION);
        assertThat(meterRegistry.counter(
                "civicdesk.feedback.submissions", "type", "incorrect_citation"
        ).count()).isEqualTo(feedbackCountBefore + 1);
        assertThat(feedbackRepository.existsByAnswer_RequestId(requestId)).isTrue();
        String storedExplanation = jdbcTemplate.queryForObject(
                "SELECT explanation FROM civicdesk_feedback WHERE request_id = ?",
                String.class,
                requestId
        );
        assertThat(storedExplanation).contains("[REDACTED EMAIL]", "[REDACTED PHONE]")
                .doesNotContain("citizen@example.com", "9123456789");
        assertThat(jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_name = 'civicdesk_feedback'", String.class
        )).doesNotContain("actor_subject", "user_email", "ip_address");
    }

    @Test
    void rejectsUnknownOrExpiredAnswersAndDuplicateFeedback() {
        UUID unknownRequestId = UUID.randomUUID();
        assertThatThrownBy(() -> feedbackService.submit(new CivicDeskFeedbackRequest(
                unknownRequestId, CivicDeskFeedbackType.HELPFUL, null
        ))).isInstanceOf(FeedbackAnswerNotFoundException.class);

        UUID requestId = recordAnswer();
        CivicDeskFeedbackRequest request =
                new CivicDeskFeedbackRequest(requestId, CivicDeskFeedbackType.HELPFUL, null);
        feedbackService.submit(request);
        assertThatThrownBy(() -> feedbackService.submit(request))
                .isInstanceOf(com.example.assistant.exception.DuplicateResourceException.class);

        jdbcTemplate.update("""
                UPDATE civicdesk_answers SET content_expires_at = ?, expires_at = ?
                WHERE request_id = ?
                """, Instant.now().minusSeconds(2), Instant.now().minusSeconds(1), requestId);
        assertThatThrownBy(() -> feedbackService.submit(
                new CivicDeskFeedbackRequest(requestId, CivicDeskFeedbackType.HELPFUL, null)
        )).isInstanceOf(FeedbackAnswerNotFoundException.class);
    }

    @Test
    void clearsExpiredAnswerTextAndDeletesExpiredFeedbackWithItsAnswer() {
        UUID requestId = recordAnswer();
        feedbackService.submit(new CivicDeskFeedbackRequest(
                requestId, CivicDeskFeedbackType.MISSING_INFORMATION, "Need more detail"
        ));
        jdbcTemplate.update("""
                UPDATE civicdesk_answers
                SET content_expires_at = ?, expires_at = ?
                WHERE request_id = ?
                """, Instant.now().minusSeconds(2), Instant.now().minusSeconds(1), requestId);

        CivicDeskRetentionService.RetentionResult result = retentionService.cleanExpiredRecords();

        assertThat(result.clearedAnswerTexts()).isEqualTo(1);
        assertThat(result.deletedAnswers()).isEqualTo(1);
        assertThat(answerRepository.existsById(requestId)).isFalse();
        assertThat(feedbackRepository.existsByAnswer_RequestId(requestId)).isFalse();
    }

    @Test
    void clearsAnswerTextAtItsContentRetentionDeadlineBeforeFeedbackExpires() {
        UUID requestId = recordAnswer();
        feedbackService.submit(new CivicDeskFeedbackRequest(
                requestId, CivicDeskFeedbackType.NOT_HELPFUL, null
        ));
        jdbcTemplate.update("""
                UPDATE civicdesk_answers SET content_expires_at = ?
                WHERE request_id = ?
                """, Instant.now().minusSeconds(1), requestId);

        CivicDeskRetentionService.RetentionResult result = retentionService.cleanExpiredRecords();

        assertThat(result.clearedAnswerTexts()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT answer_text FROM civicdesk_answers WHERE request_id = ?",
                String.class,
                requestId
        )).isNull();
        assertThat(feedbackRepository.existsByAnswer_RequestId(requestId)).isTrue();
    }

    private UUID recordAnswer() {
        UUID requestId = UUID.randomUUID();
        answerRecorder.record(new CivicDeskChatResponse(
                "A recorded answer.", "en", CivicDeskAnswerStatus.ANSWERED, List.of(),
                null, requestId.toString(), null, null, "Citation marker check only",
                "en", "en", "en"
        ));
        return requestId;
    }
}
