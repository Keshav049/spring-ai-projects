package com.example.assistant.source.retrieval;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class SourceCitationRepository {

    private final JdbcTemplate jdbcTemplate;

    public SourceCitationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<CurrentSourceCitation> findCurrent(List<UUID> chunkIds) {
        if (chunkIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(chunkIds.size(), "?"));
        String sql = """
                SELECT c.id AS chunk_id, d.id AS source_id, v.id AS source_version_id,
                       d.title, d.issuing_organization, d.official_url,
                       c.heading, c.page_number,
                       COALESCE(v.publication_date, d.publication_date) AS publication_date,
                       v.review_date
                FROM source_chunks c
                JOIN source_documents d ON d.id = c.source_document_id
                JOIN source_versions v ON v.id = c.source_version_id
                                    AND v.source_document_id = c.source_document_id
                WHERE c.id IN (%s)
                  AND d.status = 'ACTIVE'
                  AND d.current_version_id = v.id
                  AND v.ingestion_status = 'PUBLISHED'
                """.formatted(placeholders);
        return jdbcTemplate.query(sql, (result, row) -> new CurrentSourceCitation(
                result.getObject("chunk_id", UUID.class),
                result.getObject("source_id", UUID.class),
                result.getObject("source_version_id", UUID.class),
                result.getString("title"),
                result.getString("issuing_organization"),
                result.getString("official_url"),
                result.getString("heading"),
                (Integer) result.getObject("page_number"),
                result.getDate("publication_date") == null
                        ? null : result.getDate("publication_date").toLocalDate(),
                result.getDate("review_date") == null
                        ? null : result.getDate("review_date").toLocalDate()
        ), chunkIds.toArray());
    }
}
