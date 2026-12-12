package com.example.assistant.source.ingestion;

import com.example.assistant.source.api.ChangeSourceStatusRequest;
import com.example.assistant.source.api.CreateSourceRequest;
import com.example.assistant.source.domain.SourceStatus;
import com.example.assistant.source.retrieval.SourceCitationRepository;
import com.example.assistant.source.persistence.SourceVersionJpaRepository;
import com.example.assistant.source.service.SourceDocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class SourceIngestionPersistenceIntegrationTest {

    private static final String ACTOR = "ingestion-test";

    @Autowired
    private SourceDocumentService sourceService;

    @Autowired
    private SourceIngestionService ingestionService;

    @Autowired
    private SourceVersionPersistenceService persistenceService;

    @Autowired
    private SourceVersionJpaRepository versionRepository;

    @Autowired
    private SourceChunkJpaRepository chunkRepository;

    @Autowired
    private SourceIngestionAttemptJpaRepository attemptRepository;

    @Autowired
    private SourceCitationRepository citationRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void ingestsMarkdownAndPersistsVersionChunksAndSuccessfulAttempt() {
        UUID sourceId = createSource();
        byte[] markdown = """
                # Citizen services

                ## Information desk
                Office hours are listed in this synthetic test fixture.
                Contact information is also stored with the section heading.
                """.getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "services.md", "text/markdown", markdown
        );

        SourceIngestionResponse result = ingestionService.ingest(sourceId, file, null, ACTOR);

        assertThat(result.sourceId()).isEqualTo(sourceId);
        assertThat(result.format()).isEqualTo("markdown");
        assertThat(result.inputChecksum()).hasSize(64);
        assertThat(result.chunkCount()).isGreaterThan(0);
        var storedChunks = chunkRepository.findBySourceVersionIdOrderByChunkSequence(result.version().id());
        assertThat(storedChunks).extracting(SourceChunkEntity::getHeading)
                .containsOnly("Citizen services > Information desk");
        assertThat(storedChunks).extracting(SourceChunkEntity::getTextContent)
                .anySatisfy(text -> assertThat(text).contains("Office hours"));
        assertThat(attemptStatus(sourceId, "SUCCEEDED")).isEqualTo(1);
        assertThat(attemptStatus(sourceId, "FAILED")).isZero();
    }

    @Test
    void citationMetadataComesFromCurrentPublishedDatabaseVersion() {
        UUID sourceId = createSource();
        var ingested = ingestionService.ingest(sourceId, new MockMultipartFile(
                "file", "citation.txt", "text/plain",
                "Synthetic content used to verify citation metadata.".getBytes(StandardCharsets.UTF_8)
        ), null, ACTOR);
        sourceService.approveVersion(sourceId, ingested.version().id(), ACTOR);
        sourceService.publishVersion(sourceId, ingested.version().id(), ACTOR);
        sourceService.changeStatus(
                sourceId, new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "SOURCE_VERIFIED"), ACTOR
        );
        UUID chunkId = chunkRepository.findBySourceVersionIdOrderByChunkSequence(ingested.version().id())
                .getFirst().getId();

        var citations = citationRepository.findCurrent(List.of(chunkId));

        assertThat(citations).hasSize(1);
        assertThat(citations.getFirst().sourceId()).isEqualTo(sourceId);
        assertThat(citations.getFirst().sourceVersionId()).isEqualTo(ingested.version().id());
        assertThat(citations.getFirst().title()).startsWith("Ingestion fixture");
        assertThat(citations.getFirst().issuingOrganization()).isEqualTo("Test fixture");
        assertThat(citations.getFirst().officialUrl()).contains("example.gov.in/ingestion/");
        assertThat(citations.getFirst().publicationDate()).isEqualTo(
                java.time.LocalDate.of(2025, 1, 1)
        );
        assertThat(citations.getFirst().lastReviewedDate()).isNotNull();
    }

    @Test
    void rejectsDuplicateContentWithoutDuplicatingVersionsOrChunks() {
        UUID sourceId = createSource();
        byte[] text = "A repeated synthetic source text.".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile first = new MockMultipartFile("file", "source.txt", "text/plain", text);
        ingestionService.ingest(sourceId, first, null, ACTOR);
        long chunksBefore = chunkRepository.count();
        long versionsBefore = versionRepository.count();

        assertThatThrownBy(() -> ingestionService.ingest(
                sourceId,
                new MockMultipartFile("file", "another.txt", "text/plain", text),
                null,
                ACTOR
        )).isInstanceOf(com.example.assistant.exception.DuplicateResourceException.class);

        assertThat(chunkRepository.count()).isEqualTo(chunksBefore);
        assertThat(versionRepository.count()).isEqualTo(versionsBefore);
        assertThat(attemptStatus(sourceId, "SUCCEEDED")).isEqualTo(1);
        assertThat(attemptStatus(sourceId, "FAILED")).isEqualTo(1);
    }

    @Test
    void failedChunkingStoresFailureStatusWithoutPartialVersionOrChunks() {
        UUID sourceId = createSource();
        byte[] text = ("x".repeat(10_001)).getBytes(StandardCharsets.UTF_8);
        long versionsBefore = versionRepository.count();
        long chunksBefore = chunkRepository.count();

        assertThatThrownBy(() -> ingestionService.ingest(
                sourceId,
                new MockMultipartFile("file", "unbroken.txt", "text/plain", text),
                null,
                ACTOR
        )).isInstanceOfSatisfying(
                com.example.assistant.source.ingestion.IngestionFailureException.class,
                failure -> assertThat(failure.errorCode()).isEqualTo("UNSPLITTABLE_TEXT")
        );

        assertThat(versionRepository.count()).isEqualTo(versionsBefore);
        assertThat(chunkRepository.count()).isEqualTo(chunksBefore);
        assertThat(attemptStatus(sourceId, "FAILED")).isEqualTo(1);
    }

    @Test
    void oversizedUploadIsRejectedAndRecordedBeforeReadingItsBytes() {
        UUID sourceId = createSource();
        long versionsBefore = versionRepository.count();
        long chunksBefore = chunkRepository.count();
        byte[] oversized = new byte[10 * 1024 * 1024 + 1];

        assertThatThrownBy(() -> ingestionService.ingest(
                sourceId,
                new MockMultipartFile("file", "large.txt", "text/plain", oversized),
                null,
                ACTOR
        )).isInstanceOfSatisfying(
                IngestionFailureException.class,
                failure -> assertThat(failure.errorCode()).isEqualTo("FILE_TOO_LARGE")
        );

        assertThat(versionRepository.count()).isEqualTo(versionsBefore);
        assertThat(chunkRepository.count()).isEqualTo(chunksBefore);
        assertThat(attemptStatus(sourceId, "FAILED")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM source_ingestion_attempts "
                        + "WHERE source_document_id = ? AND input_checksum IS NULL",
                Long.class,
                sourceId
        )).isEqualTo(1L);
    }

    @Test
    void invalidMediaTypeIsRejectedAndFailureIsRecorded() {
        UUID sourceId = createSource();

        assertThatThrownBy(() -> ingestionService.ingest(
                sourceId,
                new MockMultipartFile(
                        "file", "source.txt", "invalid media type",
                        "safe fixture text".getBytes(StandardCharsets.UTF_8)
                ),
                null,
                ACTOR
        )).isInstanceOfSatisfying(
                IngestionFailureException.class,
                failure -> assertThat(failure.errorCode()).isEqualTo("INVALID_MEDIA_TYPE")
        );

        assertThat(attemptStatus(sourceId, "FAILED")).isEqualTo(1);
    }

    @Test
    void rollsBackVersionAndChunksTogetherWhenChunkPersistenceFails() {
        UUID sourceId = createSource();
        long versionsBefore = versionRepository.count();
        long chunksBefore = chunkRepository.count();
        long attemptsBefore = attemptRepository.count();
        long auditBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM source_audit_events WHERE source_document_id = ?",
                Long.class,
                sourceId
        );
        String content = "safe synthetic content";

        assertThatThrownBy(() -> persistenceService.persist(
                sourceId,
                new ParsedSourceDocument("text", content,
                        java.util.List.of(new ExtractedPage(null, content))),
                java.util.List.of(new ChunkDraft(null, 0, content)),
                null,
                "a".repeat(64),
                "source.txt",
                "text/plain",
                ACTOR
        )).isInstanceOf(RuntimeException.class);

        assertThat(versionRepository.count()).isEqualTo(versionsBefore);
        assertThat(chunkRepository.count()).isEqualTo(chunksBefore);
        assertThat(attemptRepository.count()).isEqualTo(attemptsBefore);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM source_audit_events WHERE source_document_id = ?",
                Long.class,
                sourceId
        )).isEqualTo(auditBefore);
    }

    private UUID createSource() {
        return sourceService.create(new CreateSourceRequest(
                "Ingestion fixture " + UUID.randomUUID(),
                "Synthetic test source",
                "Test fixture",
                "https://example.gov.in/ingestion/" + UUID.randomUUID(),
                "IN",
                "test-fixture",
                java.time.LocalDate.of(2025, 1, 1)
        ), ACTOR).id();
    }

    private long attemptStatus(UUID sourceId, String status) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM source_ingestion_attempts WHERE source_document_id = ? AND status = ?",
                Long.class,
                sourceId,
                status
        );
    }
}
