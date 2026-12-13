package com.example.assistant.feedback;

import com.example.assistant.dto.CivicDeskFeedbackType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "civicdesk_feedback")
public class CivicDeskFeedbackEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false, updatable = false)
    private CivicDeskAnswerEntity answer;

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_type", nullable = false, updatable = false, length = 32)
    private CivicDeskFeedbackType feedbackType;

    @Column(length = 4000, updatable = false)
    private String explanation;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    protected CivicDeskFeedbackEntity() {
    }

    public CivicDeskFeedbackEntity(
            UUID id,
            CivicDeskAnswerEntity answer,
            CivicDeskFeedbackType feedbackType,
            String explanation,
            Instant createdAt,
            Instant expiresAt
    ) {
        this.id = id;
        this.answer = answer;
        this.feedbackType = feedbackType;
        this.explanation = explanation;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    @PrePersist
    void setCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public CivicDeskAnswerEntity getAnswer() {
        return answer;
    }

    public CivicDeskFeedbackType getFeedbackType() {
        return feedbackType;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
