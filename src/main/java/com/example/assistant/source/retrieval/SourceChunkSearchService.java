package com.example.assistant.source.retrieval;

import com.example.assistant.config.RagProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SourceChunkSearchService {

    private static final Pattern WORD_SEPARATOR = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");
    private static final Pattern QUOTED_PHRASE = Pattern.compile("\"([^\"]+)\"");
    private static final String CHUNK_VECTOR =
            "to_tsvector('simple', coalesce(c.heading, '') || ' ' || c.text_content)";
    private static final String TITLE_VECTOR = "to_tsvector('simple', d.title)";
    private static final String BASE_FROM = """
            FROM source_chunks c
            JOIN source_documents d ON d.id = c.source_document_id
            JOIN source_versions v ON v.id = c.source_version_id
                                AND v.source_document_id = c.source_document_id
            WHERE d.status = 'ACTIVE'
              AND d.current_version_id = v.id
              AND v.ingestion_status = 'PUBLISHED'
            """;

    private final JdbcTemplate jdbcTemplate;
    private final boolean postgres;
    private final double minimumRelevance;

    public SourceChunkSearchService(
            JdbcTemplate jdbcTemplate,
            DataSource dataSource,
            RagProperties ragProperties
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.minimumRelevance = ragProperties.minimumRelevance();
        this.postgres = isPostgres(dataSource);
    }

    @Transactional(readOnly = true)
    public List<SourceChunkSearchResult> search(
            String query,
            String jurisdiction,
            String category,
            UUID sourceId,
            int limit
    ) {
        SearchQuery searchQuery = SearchQuery.parse(query);
        if (searchQuery == null || limit < 1) {
            return List.of();
        }
        List<SourceChunkSearchResult> candidates = postgres
                ? searchPostgres(searchQuery, jurisdiction, category, sourceId, limit)
                : searchPortable(searchQuery, jurisdiction, category, sourceId, limit);
        Set<String> seenContent = new HashSet<>();
        return candidates.stream()
                .filter(result -> result.relevance() >= minimumRelevance)
                .filter(result -> seenContent.add(normalizeDuplicateKey(result.text())))
                .limit(limit)
                .toList();
    }

    private List<SourceChunkSearchResult> searchPostgres(
            SearchQuery query,
            String jurisdiction,
            String category,
            UUID sourceId,
            int limit
    ) {
        String termQuery = query.asPostgresTsQuery();
        StringBuilder sql = new StringBuilder("""
                SELECT c.id, c.source_document_id, c.source_version_id, v.version_number,
                       d.title, d.official_url, d.jurisdiction, d.category, c.chunk_sequence,
                       c.heading, c.page_number, c.text_content, c.character_count
                """).append(BASE_FROM).append(" AND (")
                .append(CHUNK_VECTOR).append(" @@ to_tsquery('simple', ?) OR ")
                .append(TITLE_VECTOR).append(" @@ to_tsquery('simple', ?))");
        List<Object> parameters = new ArrayList<>();
        parameters.add(termQuery);
        parameters.add(termQuery);
        appendFilters(sql, parameters, jurisdiction, category, sourceId);
        sql.append(" ORDER BY c.source_document_id, c.chunk_sequence LIMIT ?");
        parameters.add(candidateLimit(limit));
        List<SourceChunkSearchResult> rows = jdbcTemplate.query(sql.toString(), (result, row) ->
                mapResult(result.getObject("id", UUID.class),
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
                        query
                ), parameters.toArray());
        return rankAndFilter(rows, query);
    }

    private List<SourceChunkSearchResult> searchPortable(
            SearchQuery query,
            String jurisdiction,
            String category,
            UUID sourceId,
            int limit
    ) {
        StringBuilder sql = new StringBuilder("""
                SELECT c.id, c.source_document_id, c.source_version_id, v.version_number,
                       d.title, d.official_url, d.jurisdiction, d.category, c.chunk_sequence,
                       c.heading, c.page_number, c.text_content, c.character_count
                """).append(BASE_FROM).append(" AND (");
        List<Object> parameters = new ArrayList<>();
        for (int index = 0; index < query.terms().size(); index++) {
            if (index > 0) {
                sql.append(" OR ");
            }
            sql.append("(LOWER(c.text_content) LIKE ? ESCAPE '\\' OR ")
                    .append("LOWER(COALESCE(c.heading, '')) LIKE ? ESCAPE '\\' OR ")
                    .append("LOWER(d.title) LIKE ? ESCAPE '\\')");
            String term = query.terms().get(index).value();
            String pattern = "%" + escapeLike(term.toLowerCase(Locale.ROOT)) + "%";
            parameters.add(pattern);
            parameters.add(pattern);
            parameters.add(pattern);
        }
        sql.append(')');
        appendFilters(sql, parameters, jurisdiction, category, sourceId);
        sql.append(" ORDER BY c.source_document_id, c.chunk_sequence LIMIT ?");
        parameters.add(candidateLimit(limit));
        List<SourceChunkSearchResult> rows = jdbcTemplate.query(sql.toString(), (result, row) ->
                mapResult(result.getObject("id", UUID.class),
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
                        query
                ), parameters.toArray());
        return rankAndFilter(rows, query);
    }

    private List<SourceChunkSearchResult> rankAndFilter(
            List<SourceChunkSearchResult> rows,
            SearchQuery query
    ) {
        return rows.stream()
                .filter(result -> query.matches(result.title(), result.heading(), result.text()))
                .map(result -> withRelevance(result, query.score(
                        result.title(), result.heading(), result.text()
                )))
                .sorted(Comparator.comparingDouble(SourceChunkSearchResult::relevance).reversed()
                        .thenComparing(SourceChunkSearchResult::title)
                        .thenComparing(SourceChunkSearchResult::sourceId)
                        .thenComparingInt(SourceChunkSearchResult::sequence))
                .toList();
    }

    private static SourceChunkSearchResult mapResult(
            UUID chunkId,
            UUID sourceId,
            UUID sourceVersionId,
            int versionNumber,
            String title,
            String officialUrl,
            String jurisdiction,
            String category,
            int sequence,
            String heading,
            Integer pageNumber,
            String text,
            int characterCount,
            SearchQuery query
    ) {
        return new SourceChunkSearchResult(
                chunkId, sourceId, sourceVersionId, versionNumber, title, officialUrl, jurisdiction,
                category, sequence, heading, pageNumber, text, characterCount,
                query.score(title, heading, text)
        );
    }

    private static SourceChunkSearchResult withRelevance(
            SourceChunkSearchResult result,
            double relevance
    ) {
        return new SourceChunkSearchResult(
                result.chunkId(), result.sourceId(), result.sourceVersionId(), result.versionNumber(),
                result.title(), result.officialUrl(), result.jurisdiction(), result.category(),
                result.sequence(), result.heading(), result.pageNumber(), result.text(),
                result.characterCount(), relevance
        );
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

    private static String normalizeDuplicateKey(String text) {
        return text.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static int candidateLimit(int limit) {
        return Math.min(500, Math.max(100, limit * 10));
    }

    private static boolean isPostgres(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT)
                    .contains("postgresql");
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not determine the database product for source retrieval",
                    exception);
        }
    }

    private record SearchTerm(String value, boolean prefix) {
    }

    private record SearchQuery(
            List<SearchTerm> terms,
            List<SearchTerm> unquotedTerms,
            List<String> phrase
    ) {

        private static SearchQuery parse(String input) {
            if (input == null || input.isBlank()) {
                return null;
            }
            String normalized = Normalizer.normalize(input.strip(), Normalizer.Form.NFKC)
                    .replaceAll("\\s+", " ")
                    .toLowerCase(Locale.ROOT);
            Matcher phraseMatcher = QUOTED_PHRASE.matcher(normalized);
            String phraseText = null;
            String withoutPhrase = normalized;
            if (phraseMatcher.find()) {
                phraseText = phraseMatcher.group(1).strip();
                withoutPhrase = normalized.substring(0, phraseMatcher.start()) + " "
                        + normalized.substring(phraseMatcher.end());
                if (phraseMatcher.find() || withoutPhrase.contains("\"")) {
                    return null;
                }
            } else if (normalized.contains("\"")) {
                return null;
            }

            List<String> phraseTerms = tokenize(phraseText);
            List<String> freeTerms = tokenize(withoutPhrase);
            if (phraseTerms.size() + freeTerms.size() > 40) {
                return null;
            }
            LinkedHashSet<String> ordered = new LinkedHashSet<>();
            ordered.addAll(freeTerms);
            ordered.addAll(phraseTerms);
            if (ordered.isEmpty()) {
                return null;
            }

            boolean finalFreeTermIsPrefix = !freeTerms.isEmpty();
            String finalFreeTerm = finalFreeTermIsPrefix
                    ? freeTerms.get(freeTerms.size() - 1) : null;
            List<SearchTerm> terms = ordered.stream()
                    .map(term -> new SearchTerm(term, term.equals(finalFreeTerm)))
                    .toList();
            List<SearchTerm> unquotedTerms = freeTerms.stream()
                    .map(term -> new SearchTerm(term, term.equals(finalFreeTerm)))
                    .toList();
            return new SearchQuery(terms, unquotedTerms, phraseTerms);
        }

        private String asPostgresTsQuery() {
            return terms.stream()
                    .map(term -> term.value() + (term.prefix() ? ":*" : ""))
                    .reduce((left, right) -> left + " | " + right)
                    .orElseThrow();
        }

        private boolean matches(String title, String heading, String text) {
            List<String> titleWords = tokenize(title);
            List<String> headingWords = tokenize(heading);
            List<String> textWords = tokenize(text);
            if (!phrase.isEmpty() && !containsPhrase(titleWords)
                    && !containsPhrase(headingWords) && !containsPhrase(textWords)) {
                return false;
            }
            if (!unquotedTerms.isEmpty() && unquotedTerms.stream().noneMatch(term ->
                    containsTerm(titleWords, term)
                            || containsTerm(headingWords, term)
                            || containsTerm(textWords, term))) {
                return false;
            }
            return true;
        }

        private double score(String title, String heading, String text) {
            List<String> titleWords = tokenize(title);
            List<String> headingWords = tokenize(heading);
            List<String> textWords = tokenize(text);
            double termScore = terms.stream()
                    .mapToDouble(term -> termWeight(titleWords, headingWords, textWords, term))
                    .sum() / terms.size();
            double phraseBoost = 0;
            if (!phrase.isEmpty()) {
                phraseBoost = containsPhrase(titleWords) ? 0.15
                        : containsPhrase(headingWords) ? 0.10 : 0.05;
            }
            return Math.min(1.0, termScore + phraseBoost);
        }

        private boolean containsPhrase(List<String> words) {
            if (phrase.isEmpty() || phrase.size() > words.size()) {
                return false;
            }
            for (int start = 0; start <= words.size() - phrase.size(); start++) {
                boolean matches = true;
                for (int offset = 0; offset < phrase.size(); offset++) {
                    if (!phrase.get(offset).equals(words.get(start + offset))) {
                        matches = false;
                        break;
                    }
                }
                if (matches) {
                    return true;
                }
            }
            return false;
        }

        private static double termWeight(
                List<String> title,
                List<String> heading,
                List<String> text,
                SearchTerm term
        ) {
            if (containsTerm(title, term)) {
                return 1.0;
            }
            if (containsTerm(heading, term)) {
                return 0.9;
            }
            if (containsTerm(text, term)) {
                return 0.8;
            }
            return 0;
        }

        private static boolean containsTerm(List<String> words, SearchTerm term) {
            return words.stream().anyMatch(word -> term.prefix()
                    ? word.startsWith(term.value())
                    : word.equals(term.value()));
        }

        private static List<String> tokenize(String value) {
            if (value == null || value.isBlank()) {
                return List.of();
            }
            return WORD_SEPARATOR.splitAsStream(Normalizer.normalize(value, Normalizer.Form.NFKC)
                            .toLowerCase(Locale.ROOT))
                    .filter(word -> !word.isEmpty())
                    .toList();
        }
    }
}
