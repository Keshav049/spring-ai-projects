package com.example.assistant.source.persistence;

import com.example.assistant.source.domain.SourceVersionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(
        name = "source_versions",
        indexes = @Index(
                name = "idx_source_versions_history",
                columnList = "source_document_id, version_number DESC"
        )
)
public class SourceVersionEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_document_id", nullable = false, updatable = false)
    private SourceDocumentEntity sourceDocument;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    @Column(name = "content_checksum", nullable = false, updatable = false, length = 64)
    private String contentChecksum;

    @Column(name = "original_content", nullable = false, updatable = false, length = 1_000_000)
    private String originalContent;

    @Column(name = "publication_date", updatable = false)
    private LocalDate publicationDate;

    @Column(name = "review_date")
    private LocalDate reviewDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "ingestion_status", nullable = false, length = 24)
    private SourceVersionStatus ingestionStatus;

    @Column(name = "published_slot")
    private Short publishedSlot;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SourceVersionEntity() {
    }

    public SourceVersionEntity(
            UUID id,
            SourceDocumentEntity sourceDocument,
            int versionNumber,
            String contentChecksum,
            String originalContent,
            LocalDate publicationDate
    ) {
        this.id = id;
        this.sourceDocument = sourceDocument;
        this.versionNumber = versionNumber;
        this.contentChecksum = contentChecksum;
        this.originalContent = originalContent;
        this.publicationDate = publicationDate;
        this.ingestionStatus = SourceVersionStatus.READY_FOR_REVIEW;
    }

    public SourceVersionStatus approve() {
        requireStatus(SourceVersionStatus.READY_FOR_REVIEW);
        ingestionStatus = SourceVersionStatus.APPROVED;
        reviewDate = LocalDate.now(java.time.Clock.systemUTC());
        updatedAt = now();
        return ingestionStatus;
    }

    public SourceVersionStatus publish() {
        requireStatus(SourceVersionStatus.APPROVED);
        ingestionStatus = SourceVersionStatus.PUBLISHED;
        publishedSlot = 1;
        updatedAt = now();
        return ingestionStatus;
    }

    public SourceVersionStatus supersede() {
        requireStatus(SourceVersionStatus.PUBLISHED);
        ingestionStatus = SourceVersionStatus.SUPERSEDED;
        publishedSlot = null;
        updatedAt = now();
        return ingestionStatus;
    }

    private void requireStatus(SourceVersionStatus expected) {
        if (ingestionStatus != expected) {
            throw new com.example.assistant.source.domain.InvalidSourceTransitionException();
        }
    }

    @jakarta.persistence.PrePersist
    void setCreationTimestamps() {
        Instant now = now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @jakarta.persistence.PreUpdate
    void setUpdatedAt() {
        updatedAt = now();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() { return id; }
    public SourceDocumentEntity getSourceDocument() { return sourceDocument; }
    public int getVersionNumber() { return versionNumber; }
    public String getContentChecksum() { return contentChecksum; }
    public String getOriginalContent() { return originalContent; }
    public LocalDate getPublicationDate() { return publicationDate; }
    public LocalDate getReviewDate() { return reviewDate; }
    public SourceVersionStatus getIngestionStatus() { return ingestionStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
