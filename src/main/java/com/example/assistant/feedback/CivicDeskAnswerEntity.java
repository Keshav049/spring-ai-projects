package com.example.assistant.feedback;

import com.example.assistant.dto.CivicDeskAnswerStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "civicdesk_answers")
public class CivicDeskAnswerEntity {

    @Id
    @Column(name = "request_id", nullable = false, updatable = false)
    private UUID requestId;

    @Column(name = "answer_text", length = 20000)
    private String answerText;

    @Enumerated(EnumType.STRING)
    @Column(name = "answer_status", nullable = false, updatable = false, length = 32)
    private CivicDeskAnswerStatus answerStatus;

    @Column(nullable = false, updatable = false, length = 8)
    private String language;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "content_expires_at", nullable = false, updatable = false)
    private Instant contentExpiresAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    protected CivicDeskAnswerEntity() {
    }

    public CivicDeskAnswerEntity(
            UUID requestId,
            String answerText,
            CivicDeskAnswerStatus answerStatus,
            String language,
            Instant createdAt,
            Instant contentExpiresAt,
            Instant expiresAt
    ) {
        this.requestId = requestId;
        this.answerText = answerText;
        this.answerStatus = answerStatus;
        this.language = language;
        this.createdAt = createdAt;
        this.contentExpiresAt = contentExpiresAt;
        this.expiresAt = expiresAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    @PrePersist
    void setCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
