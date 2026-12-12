package com.example.assistant.source.persistence;

import com.example.assistant.source.domain.SourceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
        name = "source_documents",
        indexes = @Index(
                name = "idx_source_documents_public_listing",
                columnList = "status, jurisdiction, category, title"
        )
)
public class SourceDocumentEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 1000)
    private String description;

    @Column(name = "issuing_organization", nullable = false, length = 200)
    private String issuingOrganization;

    @Column(name = "official_url", nullable = false, length = 2048)
    private String officialUrl;

    @Column(nullable = false, length = 12)
    private String jurisdiction;

    @Column(nullable = false, length = 80)
    private String category;

    @Column(name = "publication_date")
    private LocalDate publicationDate;

    @Column(name = "current_version_id")
    private UUID currentVersionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SourceStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "row_version", nullable = false)
    private long rowVersion;

    @OneToMany(mappedBy = "sourceDocument")
    private List<SourceVersionEntity> versions = new ArrayList<>();

    protected SourceDocumentEntity() {
    }

    public SourceDocumentEntity(
            UUID id,
            String title,
            String description,
            String issuingOrganization,
            String officialUrl,
            String jurisdiction,
            String category,
            LocalDate publicationDate
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.issuingOrganization = issuingOrganization;
        this.officialUrl = officialUrl;
        this.jurisdiction = jurisdiction;
        this.category = category;
        this.publicationDate = publicationDate;
        this.status = SourceStatus.SUSPENDED;
    }

    public void changeStatus(SourceStatus newStatus) {
        boolean allowed = switch (status) {
            case ACTIVE -> newStatus == SourceStatus.SUSPENDED || newStatus == SourceStatus.ARCHIVED;
            case SUSPENDED -> newStatus == SourceStatus.ACTIVE || newStatus == SourceStatus.ARCHIVED;
            case ARCHIVED -> false;
        };
        if (!allowed) {
            throw new com.example.assistant.source.domain.InvalidSourceTransitionException();
        }
        status = newStatus;
        updatedAt = now();
    }

    public void setCurrentVersion(UUID versionId) {
        currentVersionId = versionId;
        updatedAt = now();
    }

    @jakarta.persistence.PrePersist
    void setCreationTimestamps() {
        Instant now = now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getIssuingOrganization() { return issuingOrganization; }
    public String getOfficialUrl() { return officialUrl; }
    public String getJurisdiction() { return jurisdiction; }
    public String getCategory() { return category; }
    public LocalDate getPublicationDate() { return publicationDate; }
    public UUID getCurrentVersionId() { return currentVersionId; }
    public SourceStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
