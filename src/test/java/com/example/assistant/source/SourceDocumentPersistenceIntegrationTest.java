package com.example.assistant.source;

import com.example.assistant.source.api.ChangeSourceStatusRequest;
import com.example.assistant.source.api.CreateSourceRequest;
import com.example.assistant.source.api.CreateSourceVersionRequest;
import com.example.assistant.source.domain.InvalidSourceTransitionException;
import com.example.assistant.source.domain.Jurisdiction;
import com.example.assistant.source.domain.SourceStatus;
import com.example.assistant.source.domain.SourceVersionStatus;
import com.example.assistant.source.persistence.SourceAuditEventJpaRepository;
import com.example.assistant.source.persistence.SourceDocumentJpaRepository;
import com.example.assistant.source.persistence.SourceVersionJpaRepository;
import com.example.assistant.source.service.SourceDocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class SourceDocumentPersistenceIntegrationTest {

    private static final String ACTOR = "test-editor";

    @Autowired
    private SourceDocumentService sourceService;

    @Autowired
    private SourceDocumentJpaRepository sourceRepository;

    @Autowired
    private SourceVersionJpaRepository versionRepository;

    @Autowired
    private SourceAuditEventJpaRepository auditRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void createsSourceAndPersistsInitialAuditHistory() {
        var source = sourceService.create(sourceRequest(), ACTOR);

        assertThat(source.status()).isEqualTo(SourceStatus.SUSPENDED);
        assertThat(source.jurisdiction()).isEqualTo("IN-MH");
        assertThat(source.currentVersionId()).isNull();
        assertThat(auditCount(source.id())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT actor_subject FROM source_audit_events WHERE source_document_id = ?",
                String.class,
                source.id()
        )).isEqualTo(ACTOR);
    }

    @Test
    void recordsAdministrativeOperationWithActorAndSafeMetadata() {
        var source = sourceService.create(sourceRequest(), ACTOR);
        var version = sourceService.createVersion(source.id(), versionRequest("audit target"), ACTOR);

        sourceService.recordAdministrativeOperation(
                source.id(), version.id(), "EMBEDDING_RETRY", "4", ACTOR
        );

        assertThat(jdbcTemplate.queryForMap("""
                SELECT event_type, actor_subject, source_version_id, reason_code, new_value, occurred_at
                FROM source_audit_events
                WHERE source_document_id = ? AND event_type = 'ADMIN_OPERATION'
                """, source.id()))
                .containsEntry("event_type", "ADMIN_OPERATION")
                .containsEntry("actor_subject", ACTOR)
                .containsEntry("source_version_id", version.id())
                .containsEntry("reason_code", "EMBEDDING_RETRY")
                .containsEntry("new_value", "4");
    }

    @Test
    void assignsMonotonicVersionNumbersAndRejectsDuplicateContent() {
        var source = sourceService.create(sourceRequest(), ACTOR);
        var first = sourceService.createVersion(source.id(), versionRequest("official text one"), ACTOR);
        var second = sourceService.createVersion(source.id(), versionRequest("official text two"), ACTOR);

        assertThat(first.versionNumber()).isEqualTo(1);
        assertThat(second.versionNumber()).isEqualTo(2);
        assertThat(first.contentChecksum()).hasSize(64).matches("[0-9a-f]{64}");
        assertThatThrownBy(() -> sourceService.createVersion(
                source.id(), versionRequest("official text one"), ACTOR
        )).isInstanceOf(com.example.assistant.exception.DuplicateResourceException.class);
        assertThat(versionRepository.findMaximumVersionNumber(source.id())).isEqualTo(2);
    }

    @Test
    void publishingANewVersionKeepsPriorEvidenceAndMarksItSuperseded() {
        var source = sourceService.create(sourceRequest(), ACTOR);
        var first = sourceService.createVersion(source.id(), versionRequest("older legal evidence"), ACTOR);
        sourceService.approveVersion(source.id(), first.id(), ACTOR);
        sourceService.publishVersion(source.id(), first.id(), ACTOR);
        sourceService.changeStatus(
                source.id(), new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "SOURCE_VERIFIED"), ACTOR
        );

        var next = sourceService.createVersion(source.id(), versionRequest("newer legal evidence"), ACTOR);
        sourceService.approveVersion(source.id(), next.id(), ACTOR);
        sourceService.publishVersion(source.id(), next.id(), ACTOR);

        assertThat(sourceService.getPublic(source.id()).currentVersionId()).isEqualTo(next.id());
        assertThat(versionRepository.findById(first.id()).orElseThrow().getIngestionStatus())
                .isEqualTo(SourceVersionStatus.SUPERSEDED);
        assertThat(versionRepository.findById(first.id()).orElseThrow().getOriginalContent())
                .isEqualTo("older legal evidence");
        assertThat(sourceService.listPublicVersions(source.id()))
                .extracting("versionNumber")
                .containsExactly(2, 1);
        assertThat(auditCount(source.id())).isEqualTo(8);
    }

    @Test
    void validatesSourceLifecycleAndRequiresPublishedVersionForActivation() {
        CreateSourceRequest request = sourceRequest();
        var source = sourceService.create(request, ACTOR);
        assertThatThrownBy(() -> sourceService.changeStatus(
                source.id(), new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "ACTIVATE"), ACTOR
        )).isInstanceOf(InvalidSourceTransitionException.class);

        var version = sourceService.createVersion(source.id(), versionRequest("publication evidence"), ACTOR);
        sourceService.approveVersion(source.id(), version.id(), ACTOR);
        sourceService.publishVersion(source.id(), version.id(), ACTOR);
        sourceService.changeStatus(
                source.id(), new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "SOURCE_VERIFIED"), ACTOR
        );
        sourceService.changeStatus(
                source.id(), new ChangeSourceStatusRequest(SourceStatus.ARCHIVED, "SOURCE_WITHDRAWN"), ACTOR
        );

        assertThatThrownBy(() -> sourceService.changeStatus(
                source.id(), new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "RESTORE"), ACTOR
        )).isInstanceOf(InvalidSourceTransitionException.class);
        assertThatThrownBy(() -> sourceService.createVersion(
                source.id(), versionRequest("post-withdrawal content"), ACTOR
        )).isInstanceOf(InvalidSourceTransitionException.class);
        assertThat(sourceService.listPublic(null, null, 0, 25).content())
                .extracting("id")
                .doesNotContain(source.id());
    }

    @Test
    void rollsBackSourceAndAuditWritesTogether() {
        long sourcesBefore = sourceRepository.count();
        long auditBefore = auditRepository.count();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.execute(status -> {
            sourceService.create(sourceRequest(), ACTOR);
            throw new IllegalStateException("trigger rollback");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(sourceRepository.count()).isEqualTo(sourcesBefore);
        assertThat(auditRepository.count()).isEqualTo(auditBefore);
    }

    @Test
    void databaseEnforcesUniqueVersionSequenceAndChecksum() {
        var source = sourceService.create(sourceRequest(), ACTOR);
        var version = sourceService.createVersion(source.id(), versionRequest("unique evidence"), ACTOR);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO source_versions
                    (id, source_document_id, version_number, content_checksum, original_content,
                     ingestion_status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'READY_FOR_REVIEW', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, UUID.randomUUID(), source.id(), version.versionNumber(),
                "0".repeat(64), "duplicate sequence"))
                .isInstanceOf(RuntimeException.class);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO source_versions
                    (id, source_document_id, version_number, content_checksum, original_content,
                     ingestion_status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'READY_FOR_REVIEW', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, UUID.randomUUID(), source.id(), 99,
                version.contentChecksum(), "duplicate checksum"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void filtersPublicSourcesByJurisdictionAndCategoryWithPagination() {
        CreateSourceRequest request = sourceRequest();
        var source = sourceService.create(request, ACTOR);
        var version = sourceService.createVersion(source.id(), versionRequest("searchable content"), ACTOR);
        sourceService.approveVersion(source.id(), version.id(), ACTOR);
        sourceService.publishVersion(source.id(), version.id(), ACTOR);
        sourceService.changeStatus(
                source.id(), new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "SOURCE_VERIFIED"), ACTOR
        );

        var page = sourceService.listPublic(request.jurisdiction(), request.category(), 0, 1);
        var wrongJurisdiction = sourceService.listPublic("IN-DL", request.category(), 0, 10);

        assertThat(page.content()).extracting("id").contains(source.id());
        assertThat(page.size()).isEqualTo(1);
        assertThat(wrongJurisdiction.content()).isEmpty();
    }

    @Test
    void adminListingsIncludeSuspendedSourcesAndVersionsAwaitingReview() {
        var source = sourceService.create(sourceRequest(), ACTOR);
        var draft = sourceService.createVersion(source.id(), versionRequest("pending review content"), ACTOR);

        assertThat(sourceService.listAdmin(0, 100).content())
                .extracting("id")
                .contains(source.id());
        assertThat(sourceService.listAdminVersions(source.id()))
                .extracting("status")
                .containsExactly(SourceVersionStatus.READY_FOR_REVIEW);
        assertThat(sourceService.listPublic(null, null, 0, 100).content())
                .extracting("id")
                .doesNotContain(source.id());
        assertThat(draft.id()).isNotNull();
    }

    @Test
    void supportsCountrywideAndStateSubdivisionJurisdictions() {
        assertThat(Jurisdiction.fromCode("IN").code()).isEqualTo("IN");
        assertThat(Jurisdiction.fromCode("IN-MH").code()).isEqualTo("IN-MH");
        assertThat(Jurisdiction.fromCode("IN-TG").code()).isEqualTo("IN-TG");
        assertThatThrownBy(() -> Jurisdiction.fromCode("US-CA"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private long auditCount(UUID sourceId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM source_audit_events WHERE source_document_id = ?",
                Long.class,
                sourceId
        );
    }

    private static CreateSourceRequest sourceRequest() {
        return new CreateSourceRequest(
                "Public benefits " + UUID.randomUUID(),
                "Official government scheme reference",
                "Ministry of Public Service",
                "https://services.example.gov.in/schemes/" + UUID.randomUUID(),
                "IN-MH",
                "benefits-" + UUID.randomUUID().toString().substring(0, 8),
                LocalDate.of(2025, 1, 1)
        );
    }

    private static CreateSourceVersionRequest versionRequest(String content) {
        return new CreateSourceVersionRequest(content, LocalDate.of(2025, 1, 1));
    }
}
