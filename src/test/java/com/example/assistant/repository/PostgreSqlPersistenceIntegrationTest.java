package com.example.assistant.repository;

import com.example.assistant.dto.CreateDocumentRequest;
import com.example.assistant.service.KnowledgeDocumentService;
import com.example.assistant.source.api.ChangeSourceStatusRequest;
import com.example.assistant.source.api.CreateSourceRequest;
import com.example.assistant.source.api.CreateSourceVersionRequest;
import com.example.assistant.source.domain.SourceStatus;
import com.example.assistant.source.service.SourceDocumentService;
import com.example.assistant.source.ingestion.SourceChunkEntity;
import com.example.assistant.source.ingestion.SourceChunkJpaRepository;
import com.example.assistant.source.retrieval.SourceChunkSearchService;
import com.example.assistant.source.retrieval.SourceChunkSearchResult;
import com.example.assistant.source.embedding.SourceChunkVectorRepository;
import com.example.assistant.source.embedding.SourceChunkEmbeddingService;
import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.source.retrieval.SemanticSourceChunkSearchService;
import com.example.assistant.source.retrieval.HybridSourceChunkSearchService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class PostgreSqlPersistenceIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("pgvector/pgvector:pg16");

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private KnowledgeDocumentService documentService;

    @Autowired
    private SourceDocumentService sourceDocumentService;

    @Autowired
    private SourceChunkJpaRepository sourceChunkRepository;

    @Autowired
    private SourceChunkSearchService sourceChunkSearchService;

    @Autowired
    private SourceChunkVectorRepository sourceChunkVectorRepository;

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.locations",
                () -> "classpath:db/migration,classpath:db/postgresql-migration");
    }

    @Test
    void runsFlywayAndPersistsDocumentsOnPostgreSql() {
        assertThat(flyway.info().applied()).hasSize(7);

        var created = documentService.add(new CreateDocumentRequest(
                "PostgreSQL integration marker",
                "Persistence and schema migration were verified against PostgreSQL."
        ));

        assertThat(documentService.get(created.id())).isEqualTo(created);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge_documents WHERE id = ?",
                Long.class,
                java.util.UUID.fromString(created.id())
        )).isEqualTo(1L);

        var source = sourceDocumentService.create(new CreateSourceRequest(
                "Government service",
                "Official information",
                "Public Authority",
                "https://services.example.gov.in/public-service",
                "IN",
                "benefits",
                null
        ), "postgres-integration-test");
        var version = sourceDocumentService.createVersion(source.id(), new CreateSourceVersionRequest(
                "Versioned source content",
                null
        ), "postgres-integration-test");
        sourceDocumentService.approveVersion(source.id(), version.id(), "postgres-integration-test");
        sourceDocumentService.publishVersion(source.id(), version.id(), "postgres-integration-test");
        sourceDocumentService.changeStatus(source.id(), new ChangeSourceStatusRequest(
                SourceStatus.ACTIVE,
                "VERIFIED"
        ), "postgres-integration-test");

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM source_documents WHERE id = ? AND current_version_id = ?",
                Long.class,
                source.id(),
                version.id()
        )).isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT content FROM source_versions WHERE id = ?",
                String.class,
                version.id()
        )).isEqualTo("Versioned source content");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM source_audit_events WHERE source_document_id = ?",
                Long.class,
                source.id()
        )).isEqualTo(5L);
        sourceChunkRepository.saveAndFlush(new SourceChunkEntity(
                java.util.UUID.randomUUID(),
                source.id(),
                version.id(),
                0,
                "Public service",
                null,
                "Synthetic integration fixture: application submission details.",
                null
        ));
        sourceChunkRepository.saveAndFlush(new SourceChunkEntity(
                java.util.UUID.randomUUID(),
                source.id(),
                version.id(),
                1,
                "Reordered terms",
                null,
                "Synthetic integration fixture: submission information precedes application details.",
                null
        ));
        sourceChunkRepository.saveAndFlush(new SourceChunkEntity(
                java.util.UUID.randomUUID(),
                source.id(),
                version.id(),
                3,
                "Duplicate phrase",
                null,
                "Synthetic integration fixture: application submission details.",
                null
        ));
        var exactPhraseResults = sourceChunkSearchService.search(
                "\"application submission\"", "IN", "benefits", source.id(), 5
        );
        assertThat(exactPhraseResults).hasSize(1);
        assertThat(exactPhraseResults.get(0).sequence()).isZero();
        assertThat(exactPhraseResults.get(0).title()).isEqualTo("Government service");
        assertThat(sourceChunkSearchService.search(
                "applicatio", "IN", "benefits", source.id(), 5
        )).extracting(SourceChunkSearchResult::sequence).containsExactly(0, 1);
        assertThat(sourceChunkSearchService.search(
                "\"submission application\"", "IN", "benefits", source.id(), 5
        )).isEmpty();
        assertThat(sourceChunkSearchService.search(
                "", "IN", "benefits", source.id(), 5
        )).isEmpty();
        assertThat(sourceChunkSearchService.search(
                "noresultfixture", "IN", "benefits", source.id(), 5
        )).isEmpty();
        assertThat(sourceChunkSearchService.search(
                "application", "IN-DL", "benefits", source.id(), 5
        )).isEmpty();
        sourceChunkRepository.saveAndFlush(new SourceChunkEntity(
                java.util.UUID.randomUUID(), source.id(), version.id(), 2, "Prefix boundaries", null,
                "A prefixlike word for matching-boundary checks.", null
        ));
        assertThat(sourceChunkSearchService.search(
                "prefixl", "IN", "benefits", source.id(), 5
        )).extracting(SourceChunkSearchResult::sequence).containsExactly(2);
        assertThat(sourceChunkSearchService.search(
                "fixli", "IN", "benefits", source.id(), 5
        )).isEmpty();

        var titleRankSource = createActiveSource(
                "Synthetic rankingneedle title", "title result has unique content", null
        );
        var headingRankSource = createActiveSource(
                "Synthetic heading rank fixture", "heading result has unique content",
                "rankingneedle heading"
        );
        var bodyRankSource = createActiveSource(
                "Synthetic body rank fixture", "rankingneedle appears in body content", null
        );
        assertThat(sourceChunkSearchService.search(
                "rankingneedle", "IN", "benefits", null, 5
        )).extracting(SourceChunkSearchResult::sourceId)
                .containsExactly(titleRankSource, headingRankSource, bodyRankSource);

        assertThat(jdbcTemplate.queryForObject("""
                SELECT bool_and(i.indisvalid)
                FROM pg_index i
                JOIN pg_class index_class ON index_class.oid = i.indexrelid
                WHERE index_class.relname IN (
                    'idx_source_chunks_full_text',
                    'idx_source_documents_title_full_text'
                )
                """, Boolean.class)).isTrue();
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM pg_index i
                JOIN pg_class index_class ON index_class.oid = i.indexrelid
                WHERE index_class.relname IN (
                    'idx_source_chunks_full_text',
                    'idx_source_documents_title_full_text'
                )
                """, Long.class)).isEqualTo(2L);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_extension WHERE extname = 'vector'",
                Long.class
        )).isEqualTo(1L);
        java.util.UUID semanticChunkId = java.util.UUID.randomUUID();
        sourceChunkRepository.saveAndFlush(new SourceChunkEntity(
                semanticChunkId, source.id(), version.id(), 4, "Vector fixture", null,
                "Synthetic vector-search fixture.", null
        ));
        float[] queryVector = new float[768];
        queryVector[0] = 1.0f;
        assertThat(sourceChunkVectorRepository.search(
                queryVector, "IN", "benefits", source.id(), 5
        )).isEmpty();
        sourceChunkVectorRepository.save(semanticChunkId, "a".repeat(64), queryVector);
        assertThat(sourceChunkVectorRepository.search(
                queryVector, "IN", "benefits", source.id(), 5
        )).extracting(SourceChunkSearchResult::chunkId).containsExactly(semanticChunkId);
        assertThat(sourceChunkVectorRepository.search(
                queryVector, "IN-DL", "benefits", source.id(), 5
        )).isEmpty();
        assertThatThrownBy(() ->
                sourceChunkVectorRepository.save(semanticChunkId, "b".repeat(64), new float[3])
        ).isInstanceOf(IllegalArgumentException.class);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT model_identifier || ':' || embedding_dimensions
                FROM source_chunk_embeddings
                WHERE chunk_id = ?
                """, String.class, semanticChunkId)).isEqualTo("text-multilingual-embedding-002:768");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT i.indisvalid
                FROM pg_index i
                JOIN pg_class index_class ON index_class.oid = i.indexrelid
                WHERE index_class.relname = 'idx_source_chunk_embeddings_cosine'
                """, Boolean.class)).isTrue();

        java.util.UUID marathiChunkId = java.util.UUID.randomUUID();
        java.util.UUID englishChunkId = java.util.UUID.randomUUID();
        sourceChunkRepository.saveAndFlush(new SourceChunkEntity(
                marathiChunkId, source.id(), version.id(), 5, "मराठी अर्ज माहिती", null,
                "अर्जासाठी मराठी पुरावा आवश्यक आहे.", null
        ));
        sourceChunkRepository.saveAndFlush(new SourceChunkEntity(
                englishChunkId, source.id(), version.id(), 6, "English semantic fixture", null,
                "An English supporting document is required.", null
        ));
        float[] multilingualQueryVector = new float[768];
        multilingualQueryVector[0] = 1.0f;
        float[] englishCandidateVector = new float[768];
        englishCandidateVector[0] = 0.8f;
        englishCandidateVector[1] = 0.6f;
        sourceChunkVectorRepository.save(marathiChunkId, "c".repeat(64), multilingualQueryVector);
        sourceChunkVectorRepository.save(englishChunkId, "d".repeat(64), englishCandidateVector);
        SourceChunkEmbeddingService queryEmbeddings = mock(SourceChunkEmbeddingService.class);
        when(queryEmbeddings.embedQuery("अर्जासाठी")).thenReturn(multilingualQueryVector);
        SemanticSourceChunkSearchService semanticSearch = new SemanticSourceChunkSearchService(
                queryEmbeddings,
                sourceChunkVectorRepository,
                new EmbeddingProperties(true, "text-multilingual-embedding-002", 768, 5, 0.35, 10000)
        );
        HybridSourceChunkSearchService hybridSearch = new HybridSourceChunkSearchService(
                sourceChunkSearchService,
                semanticSearch
        );
        var hybridResults = hybridSearch.search("अर्जासाठी", "अर्जासाठी", "IN", "benefits", source.id(), 5);
        assertThat(hybridResults).extracting(SourceChunkSearchResult::chunkId)
                .containsExactly(marathiChunkId, englishChunkId);
        assertThat(hybridResults.getFirst().relevance()).isEqualTo(2.0 / 61.0);
        assertThat(hybridResults.getFirst().sourceVersionId()).isEqualTo(version.id());
        assertThat(hybridResults.getFirst().heading()).isEqualTo("मराठी अर्ज माहिती");
        assertThat(hybridResults.getLast().officialUrl()).isEqualTo(
                "https://services.example.gov.in/public-service"
        );
        assertThat(sourceChunkSearchService.search(
                "अर्जासाठी", "IN", "benefits", source.id(), 5
        )).extracting(SourceChunkSearchResult::chunkId).containsExactly(marathiChunkId);

        jdbcTemplate.execute("SET enable_seqscan = off");
        try {
            List<String> chunkPlan = jdbcTemplate.queryForList("""
                    EXPLAIN (COSTS OFF)
                    SELECT id FROM source_chunks
                    WHERE to_tsvector('simple', coalesce(heading, '') || ' ' || text_content)
                        @@ to_tsquery('simple', ?)
                    """, String.class, "prefixl:*");
            List<String> titlePlan = jdbcTemplate.queryForList("""
                    EXPLAIN (COSTS OFF)
                    SELECT id FROM source_documents
                    WHERE to_tsvector('simple', title) @@ to_tsquery('simple', ?)
                    """, String.class, "govern:*");
            assertThat(String.join("\n", chunkPlan)).contains("idx_source_chunks_full_text");
            assertThat(String.join("\n", titlePlan)).contains("idx_source_documents_title_full_text");
            List<String> vectorPlan = jdbcTemplate.queryForList("""
                    EXPLAIN (COSTS OFF)
                    SELECT chunk_id
                    FROM source_chunk_embeddings
                    ORDER BY embedding <=> CAST(? AS vector)
                    LIMIT 5
                    """, String.class, "[1.0" + ",0.0".repeat(767) + "]");
            assertThat(String.join("\n", vectorPlan)).contains("idx_source_chunk_embeddings_cosine");
        } finally {
            jdbcTemplate.execute("RESET enable_seqscan");
        }
    }

    private java.util.UUID createActiveSource(String title, String text, String heading) {
        var source = sourceDocumentService.create(new CreateSourceRequest(
                title,
                "Synthetic retrieval fixture; not official guidance",
                "Synthetic test fixture",
                "https://example.gov.in/postgresql/" + java.util.UUID.randomUUID(),
                "IN",
                "benefits",
                null
        ), "postgres-integration-test");
        var version = sourceDocumentService.createVersion(source.id(), new CreateSourceVersionRequest(
                text, null
        ), "postgres-integration-test");
        sourceDocumentService.approveVersion(source.id(), version.id(), "postgres-integration-test");
        sourceDocumentService.publishVersion(source.id(), version.id(), "postgres-integration-test");
        sourceDocumentService.changeStatus(source.id(), new ChangeSourceStatusRequest(
                SourceStatus.ACTIVE, "VERIFIED"
        ), "postgres-integration-test");
        sourceChunkRepository.saveAndFlush(new SourceChunkEntity(
                java.util.UUID.randomUUID(), source.id(), version.id(), 0, heading, null, text, null
        ));
        return source.id();
    }
}
