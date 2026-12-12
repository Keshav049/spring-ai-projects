package com.example.assistant.source.persistence;

import com.example.assistant.source.domain.SourceAuditEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "source_audit_events")
public class SourceAuditEventEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_document_id", nullable = false, updatable = false)
    private SourceDocumentEntity sourceDocument;

    @Column(name = "source_version_id", updatable = false)
    private UUID sourceVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false, length = 32)
    private SourceAuditEventType eventType;

    @Column(name = "previous_value", updatable = false, length = 64)
    private String previousValue;

    @Column(name = "new_value", updatable = false, length = 64)
    private String newValue;

    @Column(name = "reason_code", updatable = false, length = 64)
    private String reasonCode;

    @Column(name = "actor_subject", nullable = false, updatable = false, length = 255)
    private String actorSubject;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected SourceAuditEventEntity() {
    }

    public SourceAuditEventEntity(
            UUID id,
            SourceDocumentEntity sourceDocument,
            UUID sourceVersionId,
            SourceAuditEventType eventType,
            String previousValue,
            String newValue,
            String reasonCode,
            String actorSubject
    ) {
        this.id = id;
        this.sourceDocument = sourceDocument;
        this.sourceVersionId = sourceVersionId;
        this.eventType = eventType;
        this.previousValue = previousValue;
        this.newValue = newValue;
        this.reasonCode = reasonCode;
        this.actorSubject = actorSubject;
    }

    @jakarta.persistence.PrePersist
    void setOccurredAt() {
        occurredAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
