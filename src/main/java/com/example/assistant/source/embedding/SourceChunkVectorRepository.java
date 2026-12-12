package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.source.retrieval.SourceChunkSearchResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Repository
public class SourceChunkVectorRepository {

    private static final String BASE_FROM = """
            FROM source_chunk_embeddings e
            JOIN source_chunks c ON c.id = e.chunk_id
            JOIN source_documents d ON d.id = c.source_document_id
            JOIN source_versions v ON v.id = c.source_version_id
                                AND v.source_document_id = c.source_document_id
            WHERE d.status = 'ACTIVE'
              AND d.current_version_id = v.id
              AND v.ingestion_status = 'PUBLISHED'
              AND e.model_identifier = ?
              AND e.embedding_dimensions = ?
            """;

    private final JdbcTemplate jdbcTemplate;
    private final EmbeddingProperties properties;
    private final boolean postgres;

    public SourceChunkVectorRepository(
            JdbcTemplate jdbcTemplate,
            DataSource dataSource,
            EmbeddingProperties properties
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
        this.postgres = isPostgres(dataSource);
    }

    public boolean hasCurrentEmbedding(UUID chunkId, String contentChecksum) {
        requirePostgres();
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM source_chunk_embeddings
                WHERE chunk_id = ?
                  AND content_checksum = ?
                  AND model_identifier = ?
                  AND embedding_dimensions = ?
                """, Long.class, chunkId, contentChecksum,
                properties.modelIdentifier(), properties.dimensions());
        return count != null && count > 0;
    }

    public void save(UUID chunkId, String contentChecksum, float[] vector) {
        requirePostgres();
        validateVector(vector);
        jdbcTemplate.update("""
                INSERT INTO source_chunk_embeddings (
                    chunk_id, embedding, model_identifier, embedding_dimensions,
                    content_checksum, generated_at
                )
                VALUES (?, CAST(? AS vector), ?, ?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT (chunk_id) DO UPDATE SET
                    embedding = EXCLUDED.embedding,
                    model_identifier = EXCLUDED.model_identifier,
                    embedding_dimensions = EXCLUDED.embedding_dimensions,
                    content_checksum = EXCLUDED.content_checksum,
                    generated_at = EXCLUDED.generated_at
                """, chunkId, toVectorLiteral(vector), properties.modelIdentifier(),
                properties.dimensions(), contentChecksum);
    }

    public List<SourceChunkSearchResult> search(
            float[] queryVector,
            String jurisdiction,
            String category,
            UUID sourceId,
            int limit
    ) {
        requirePostgres();
        validateVector(queryVector);
        StringBuilder sql = new StringBuilder("""
                SELECT c.id AS chunk_id, c.source_document_id, c.source_version_id, v.version_number,
                       d.title, d.official_url, d.jurisdiction, d.category, c.chunk_sequence,
                       c.heading, c.page_number, c.text_content, c.character_count,
                       1 - (e.embedding <=> CAST(? AS vector)) AS similarity
                """).append(BASE_FROM);
        List<Object> parameters = new ArrayList<>();
        parameters.add(toVectorLiteral(queryVector));
        parameters.add(properties.modelIdentifier());
        parameters.add(properties.dimensions());
        appendFilters(sql, parameters, jurisdiction, category, sourceId);
        sql.append("""
                 ORDER BY e.embedding <=> CAST(? AS vector), c.source_document_id, c.chunk_sequence
                 LIMIT ?
                """);
        parameters.add(toVectorLiteral(queryVector));
        parameters.add(limit);
        return jdbcTemplate.query(sql.toString(), (result, row) -> new SourceChunkSearchResult(
                result.getObject("chunk_id", UUID.class),
                result.getObject("source_document_id", UUID.class),
                result.getObject("source_version_id", UUID.class),
                result.getInt("version_number"),
                result.getString("title"),
                result.getString("official_url"),
                result.getString("jurisdiction"),
                result.getString("category"),
                result.getInt("chunk_sequence"),
                result.getString("heading"),
                (Integer) result.getObject("page_number"),
                result.getString("text_content"),
                result.getInt("character_count"),
                result.getDouble("similarity")
        ), parameters.toArray());
    }

    private static void appendFilters(
            StringBuilder sql,
            List<Object> parameters,
            String jurisdiction,
            String category,
            UUID sourceId
    ) {
        if (jurisdiction != null && !jurisdiction.isBlank()) {
            sql.append(" AND d.jurisdiction = ?");
            parameters.add(jurisdiction);
        }
        if (category != null && !category.isBlank()) {
            sql.append(" AND d.category = ?");
            parameters.add(category);
        }
        if (sourceId != null) {
            sql.append(" AND d.id = ?");
            parameters.add(sourceId);
        }
    }

    private void requirePostgres() {
        if (!postgres) {
            throw new SemanticRetrievalUnavailableException(
                    "Semantic retrieval requires PostgreSQL with the pgvector extension"
            );
        }
    }

    private static boolean isPostgres(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT)
                    .contains("postgresql");
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not determine the semantic retrieval database", exception);
        }
    }

    private void validateVector(float[] vector) {
        if (vector == null || vector.length != properties.dimensions()) {
            throw new IllegalArgumentException("Embedding vector has an incompatible dimension");
        }
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("Embedding vectors must contain only finite values");
            }
        }
    }

    private static String toVectorLiteral(float[] vector) {
        StringBuilder literal = new StringBuilder("[");
        for (int index = 0; index < vector.length; index++) {
            if (index > 0) {
                literal.append(',');
            }
            literal.append(Float.toString(vector[index]));
        }
        return literal.append(']').toString();
    }
}
