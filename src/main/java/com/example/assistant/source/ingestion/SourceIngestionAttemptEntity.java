package com.example.assistant.source.ingestion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "source_ingestion_attempts")
public class SourceIngestionAttemptEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "source_document_id", nullable = false, updatable = false)
    private UUID sourceDocumentId;

    @Column(name = "source_version_id", updatable = false)
    private UUID sourceVersionId;

    @Column(name = "input_checksum", updatable = false, length = 64)
    private String inputChecksum;

    @Column(name = "file_name", nullable = false, updatable = false, length = 255)
    private String fileName;

    @Column(name = "media_type", nullable = false, updatable = false, length = 128)
    private String mediaType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private IngestionAttemptStatus status;

    @Column(name = "error_code", updatable = false, length = 64)
    private String errorCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SourceIngestionAttemptEntity() {
    }

    public SourceIngestionAttemptEntity(
            UUID id,
            UUID sourceDocumentId,
            UUID sourceVersionId,
            String inputChecksum,
            String fileName,
            String mediaType,
            IngestionAttemptStatus status,
            String errorCode
    ) {
        this.id = id;
        this.sourceDocumentId = sourceDocumentId;
        this.sourceVersionId = sourceVersionId;
        this.inputChecksum = inputChecksum;
        this.fileName = fileName;
        this.mediaType = mediaType;
        this.status = status;
        this.errorCode = errorCode;
    }

    public UUID getId() { return id; }
    public UUID getSourceDocumentId() { return sourceDocumentId; }
    public UUID getSourceVersionId() { return sourceVersionId; }
    public IngestionAttemptStatus getStatus() { return status; }
    public String getErrorCode() { return errorCode; }
    public Instant getCreatedAt() { return createdAt; }

    @PrePersist
    void setCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        }
    }
}
