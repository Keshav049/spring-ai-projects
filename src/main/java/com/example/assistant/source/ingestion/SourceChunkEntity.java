package com.example.assistant.source.ingestion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(
        name = "source_chunks",
        indexes = {
                @Index(
                        name = "idx_source_chunks_version_sequence",
                        columnList = "source_version_id, chunk_sequence"
                ),
                @Index(
                        name = "idx_source_chunks_source_version",
                        columnList = "source_document_id, source_version_id"
                )
        },
        uniqueConstraints = @UniqueConstraint(
                name = "uq_source_chunks_version_sequence",
                columnNames = {"source_version_id", "chunk_sequence"}
        )
)
public class SourceChunkEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "source_document_id", nullable = false, updatable = false)
    private UUID sourceDocumentId;

    @Column(name = "source_version_id", nullable = false, updatable = false)
    private UUID sourceVersionId;

    @Column(name = "chunk_sequence", nullable = false, updatable = false)
    private int chunkSequence;

    @Column(length = 1000, updatable = false)
    private String heading;

    @Column(name = "page_number", updatable = false)
    private Integer pageNumber;

    @Column(name = "text_content", nullable = false, updatable = false, length = 10000)
    private String textContent;

    @Column(name = "character_count", nullable = false, updatable = false)
    private int characterCount;

    @Column(name = "token_count", updatable = false)
    private Integer tokenCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SourceChunkEntity() {
    }

    public SourceChunkEntity(
            UUID id,
            UUID sourceDocumentId,
            UUID sourceVersionId,
            int chunkSequence,
            String heading,
            Integer pageNumber,
            String textContent,
            Integer tokenCount
    ) {
        this.id = id;
        this.sourceDocumentId = sourceDocumentId;
        this.sourceVersionId = sourceVersionId;
        this.chunkSequence = chunkSequence;
        this.heading = heading;
        this.pageNumber = pageNumber;
        this.textContent = textContent;
        this.characterCount = textContent.codePointCount(0, textContent.length());
        this.tokenCount = tokenCount;
    }

    @PrePersist
    void setCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        }
    }

    public UUID getId() { return id; }
    public UUID getSourceDocumentId() { return sourceDocumentId; }
    public UUID getSourceVersionId() { return sourceVersionId; }
    public int getChunkSequence() { return chunkSequence; }
    public String getHeading() { return heading; }
    public Integer getPageNumber() { return pageNumber; }
    public String getTextContent() { return textContent; }
    public int getCharacterCount() { return characterCount; }
    public Integer getTokenCount() { return tokenCount; }
    public Instant getCreatedAt() { return createdAt; }
}
