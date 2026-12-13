package com.example.assistant.source.retrieval;

import com.example.assistant.source.api.ChangeSourceStatusRequest;
import com.example.assistant.source.api.CreateSourceRequest;
import com.example.assistant.source.domain.SourceStatus;
import com.example.assistant.source.ingestion.SourceChunkEntity;
import com.example.assistant.source.ingestion.SourceChunkJpaRepository;
import com.example.assistant.source.service.SourceDocumentService;
import com.example.assistant.dto.CreateDocumentRequest;
import com.example.assistant.service.KnowledgeDocumentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SourceChunkRetrievalEvaluationTest {

    private static final int EVALUATION_K = 3;
    private static final int TIMED_PASSES = 5;
    private static final String ACTOR = "retrieval-evaluation-test";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SourceDocumentService sourceDocumentService;

    @Autowired
    private SourceChunkJpaRepository chunkRepository;

    @Autowired
    private SourceChunkSearchService searchService;

    @Autowired
    private KnowledgeDocumentService knowledgeDocumentService;

    @Test
    void measuresRankedRetrievalAgainstLabeledSyntheticQueries() throws IOException {
        EvaluationDataset dataset = objectMapper.readValue(
                new ClassPathResource("retrieval/evaluation.json").getInputStream(),
                EvaluationDataset.class
        );
        assertThat(dataset.notice()).contains("synthetic", "not official");
        Map<String, UUID> sourceIds = new HashMap<>();
        Map<String, String> legacyDocumentIds = new HashMap<>();
        for (EvaluationDocument document : dataset.documents()) {
            UUID sourceId = createPublishedSource(document);
            sourceIds.put(document.key(), sourceId);
            legacyDocumentIds.put(document.key(), knowledgeDocumentService.add(new CreateDocumentRequest(
                    document.title(),
                    document.text()
            )).id());
        }

        MetricTotals rankedMetrics = measure(dataset, query -> searchService.search(
                query.query(), null, null, null, EVALUATION_K
        ).stream().map(SourceChunkSearchResult::sourceId).toList(), sourceIds);
        MetricTotals legacyMetrics = measure(dataset, query -> knowledgeDocumentService.search(
                query.query(), EVALUATION_K
        ).stream().map(result -> result.id()).toList(), legacyDocumentIds);

        System.out.printf(
                "Synthetic retrieval metrics (H2, not official): "
                        + "ranked Recall@%d=%.3f Precision@%d=%.3f MRR=%.3f "
                        + "no-result-rate=%.3f avg-latency-ms=%.3f; "
                        + "legacy knowledge search Recall@%d=%.3f Precision@%d=%.3f MRR=%.3f "
                        + "no-result-rate=%.3f avg-latency-ms=%.3f (%d queries)%n",
                EVALUATION_K, rankedMetrics.recallAtK(), EVALUATION_K, rankedMetrics.precisionAtK(),
                rankedMetrics.mrr(), rankedMetrics.noResultRate(), rankedMetrics.averageLatencyMillis(),
                EVALUATION_K, legacyMetrics.recallAtK(), EVALUATION_K, legacyMetrics.precisionAtK(),
                legacyMetrics.mrr(), legacyMetrics.noResultRate(), legacyMetrics.averageLatencyMillis(),
                rankedMetrics.queries
        );
        assertThat(rankedMetrics.recallAtK()).isGreaterThan(0.0);
        assertThat(rankedMetrics.mrr()).isGreaterThan(0.0);
        assertThat(rankedMetrics.noResultRate()).isGreaterThan(0.0);
    }

    @Test
    void measuresSyntheticMultilingualRetrievalByQuestionLanguage() throws IOException {
        EvaluationDataset dataset = objectMapper.readValue(
                new ClassPathResource("retrieval/civicdesk-multilingual-evaluation.json")
                        .getInputStream(),
                EvaluationDataset.class
        );
        assertThat(dataset.datasetVersion()).isEqualTo("1.0.0");
        assertThat(dataset.datasetDescription()).contains("Synthetic", "not official");
        Map<String, UUID> sourceIds = new HashMap<>();
        Map<String, UUID> chunkIds = new HashMap<>();
        for (EvaluationDocument document : dataset.documents()) {
            UUID sourceId = createPublishedSource(document);
            sourceIds.put(document.expectedSourceId(), sourceId);
            var source = sourceDocumentService.getPublic(sourceId);
            var chunks = chunkRepository.findBySourceDocumentIdAndSourceVersionIdOrderByChunkSequence(
                    sourceId, source.currentVersionId()
            );
            assertThat(chunks).hasSize(1);
            chunkIds.put(document.expectedRelevantChunkId(), chunks.getFirst().getId());
        }

        assertThat(dataset.queries()).allSatisfy(evaluationQuery -> {
            assertThat(evaluationQuery.evaluationNotes()).isNotBlank();
            assertThat(evaluationQuery.expectedAnswerable()).isEqualTo(evaluationQuery.answerable());
            assertThat(evaluationQuery.expectedRelevantChunks())
                    .hasSameSizeAs(evaluationQuery.expectedSourceIds());
            evaluationQuery.expectedSourceIds()
                    .forEach(sourceId -> assertThat(sourceIds).containsKey(sourceId));
            evaluationQuery.expectedRelevantChunks()
                    .forEach(chunkId -> assertThat(chunkIds).containsKey(chunkId));
        });
        Map<String, List<EvaluationQuery>> queriesByLanguage = dataset.queries().stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        EvaluationQuery::language, LinkedHashMap::new, java.util.stream.Collectors.toList()
                ));
        Map<String, List<SourceChunkSearchResult>> retrievedByQuery = new HashMap<>();
        Map<String, Double> latencyByQuery = new HashMap<>();
        for (EvaluationQuery query : dataset.queries()) {
            long totalNanos = 0;
            List<SourceChunkSearchResult> latestResults = List.of();
            for (int pass = 0; pass < TIMED_PASSES; pass++) {
                long started = System.nanoTime();
                latestResults = searchService.search(query.query(), null, null, null, EVALUATION_K);
                totalNanos += System.nanoTime() - started;
            }
            retrievedByQuery.put(query.key(), latestResults);
            latencyByQuery.put(query.key(), totalNanos / (TIMED_PASSES * 1_000_000.0));
        }

        for (Map.Entry<String, List<EvaluationQuery>> languageGroup : queriesByLanguage.entrySet()) {
            int answerable = 0;
            int noResults = 0;
            int abstentionTruePositives = 0;
            int abstentionFalsePositives = 0;
            int abstentionFalseNegatives = 0;
            long retrievedChunkCount = 0;
            long labeledRelevantChunkCount = 0;
            long relevantRetrievedChunkCount = 0;
            int crossLanguageQueries = 0;
            int crossLanguageHits = 0;
            double recallAtK = 0.0;
            double precisionAtK = 0.0;
            double reciprocalRank = 0.0;
            double totalLatencyMillis = 0.0;
            for (EvaluationQuery query : languageGroup.getValue()) {
                List<UUID> actual = retrievedByQuery.get(query.key()).stream()
                        .map(SourceChunkSearchResult::sourceId).toList();
                totalLatencyMillis += latencyByQuery.get(query.key());
                if (actual.isEmpty()) {
                    noResults++;
                }
                boolean predictedAbstention = retrievedByQuery.get(query.key()).isEmpty();
                boolean expectedAbstention = !query.expectedAnswerable();
                if (predictedAbstention && expectedAbstention) {
                    abstentionTruePositives++;
                } else if (predictedAbstention) {
                    abstentionFalsePositives++;
                } else if (expectedAbstention) {
                    abstentionFalseNegatives++;
                }
                List<UUID> actualChunkIds = retrievedByQuery.get(query.key()).stream()
                        .map(SourceChunkSearchResult::chunkId).toList();
                Set<UUID> expectedChunkIds = query.expectedRelevantChunks().stream()
                        .map(chunkIds::get)
                        .collect(java.util.stream.Collectors.toSet());
                retrievedChunkCount += actualChunkIds.size();
                labeledRelevantChunkCount += expectedChunkIds.size();
                relevantRetrievedChunkCount += actualChunkIds.stream().filter(expectedChunkIds::contains).count();
                if (!query.answerable()) {
                    continue;
                }
                answerable++;
                Set<UUID> expected = query.expectedSourceIds().stream()
                        .map(sourceIds::get)
                        .collect(java.util.stream.Collectors.toSet());
                assertThat(expected).doesNotContainNull();
                long relevantFound = actual.stream().filter(expected::contains).count();
                if (query.crossLanguage()) {
                    crossLanguageQueries++;
                    if (relevantFound > 0) {
                        crossLanguageHits++;
                    }
                }

                recallAtK += relevantFound / (double) expected.size();
                precisionAtK += relevantFound / (double) EVALUATION_K;
                for (int rank = 0; rank < actual.size(); rank++) {
                    if (expected.contains(actual.get(rank))) {
                        reciprocalRank += 1.0 / (rank + 1);
                        break;
                    }
                }
            }
            String recallValue = answerable == 0 ? "n/a"
                    : String.format(java.util.Locale.ROOT, "%.3f", recallAtK / answerable);
            String precisionValue = answerable == 0 ? "n/a"
                    : String.format(java.util.Locale.ROOT, "%.3f", precisionAtK / answerable);
            String mrr = answerable == 0 ? "n/a"
                    : String.format(java.util.Locale.ROOT, "%.3f", reciprocalRank / answerable);
            double noResultRate = noResults / (double) languageGroup.getValue().size();
            System.out.printf(
                    "Synthetic CivicDesk H2 keyword metrics language=%s queries=%d "
                            + "Recall@%d=%s Precision@%d=%s MRR=%s no-result-rate=%.3f "
                            + "cross-language-success=%d/%d avg-latency-ms=%.3f (%d timed passes)%n",
                    languageGroup.getKey(), languageGroup.getValue().size(),
                    EVALUATION_K, recallValue, EVALUATION_K, precisionValue, mrr, noResultRate,
                    crossLanguageHits, crossLanguageQueries,
                    totalLatencyMillis / languageGroup.getValue().size(), TIMED_PASSES
            );
            double abstentionPrecision = abstentionTruePositives
                    / (double) Math.max(1, abstentionTruePositives + abstentionFalsePositives);
            double abstentionRecall = abstentionTruePositives
                    / (double) Math.max(1, abstentionTruePositives + abstentionFalseNegatives);
            double chunkLabelPrecision = retrievedChunkCount == 0 ? 0
                    : relevantRetrievedChunkCount / (double) retrievedChunkCount;
            double chunkLabelRecall = labeledRelevantChunkCount == 0 ? 0
                    : relevantRetrievedChunkCount / (double) labeledRelevantChunkCount;
            System.out.printf(
                    "Synthetic CivicDesk H2 retrieval-label metrics language=%s "
                            + "empty-retrieval-as-abstention precision=%.3f recall=%.3f "
                            + "retrieved-chunk-label-precision=%.3f retrieved-chunk-label-recall=%.3f%n",
                    languageGroup.getKey(), abstentionPrecision, abstentionRecall,
                    chunkLabelPrecision, chunkLabelRecall
            );
        }

        assertThat(retrievedByQuery.get("marathi-residence-native"))
                .extracting(SourceChunkSearchResult::sourceId)
                .contains(sourceIds.get("source-marathi-residence"));
        assertThat(retrievedByQuery.get("hindi-residence-native"))
                .extracting(SourceChunkSearchResult::sourceId)
                .contains(sourceIds.get("source-hindi-residence"));
        assertThat(retrievedByQuery.get("english-residence-native"))
                .extracting(SourceChunkSearchResult::sourceId)
                .contains(sourceIds.get("source-english-residence"));
        assertThat(retrievedByQuery.get("marathi-cross-language")).isEmpty();
        assertThat(retrievedByQuery.get("marathi-romanized-cross-language")).isEmpty();
        assertThat(retrievedByQuery.get("hindi-cross-language")).isEmpty();
        assertThat(retrievedByQuery.get("hindi-romanized-cross-language")).isEmpty();
        assertThat(retrievedByQuery.get("mixed-language"))
                .extracting(SourceChunkSearchResult::sourceId)
                .contains(sourceIds.get("source-english-residence"));
        assertThat(retrievedByQuery.get("english-to-marathi"))
                .extracting(SourceChunkSearchResult::sourceId)
                .containsAnyOf(sourceIds.get("source-marathi-residence"),
                        sourceIds.get("source-marathi-assistance"));
    }

    @Test
    void filtersJurisdictionAndSourceAndExcludesNonCurrentOrInactiveSources() throws IOException {
        EvaluationDataset dataset = readDataset();
        EvaluationDocument office = dataset.documents().stream()
                .filter(document -> document.key().equals("office"))
                .findFirst()
                .orElseThrow();
        UUID officeSource = createPublishedSource(office);
        UUID suspendedSource = createSuspendedMatchingSource();
        UUID replacedSource = createSupersededMatchingSource();

        assertThat(searchService.search("office schedule", "IN-MH", null, officeSource, 5))
                .extracting(SourceChunkSearchResult::sourceId)
                .containsExactly(officeSource);
        assertThat(searchService.search("office schedule", "IN-DL", null, null, 5)).isEmpty();
        assertThat(searchService.search("office schedule", null, null, UUID.randomUUID(), 5)).isEmpty();
        assertThat(searchService.search("inactive fixture phrase", null, null, null, 5))
                .extracting(SourceChunkSearchResult::sourceId)
                .doesNotContain(suspendedSource);
        assertThat(searchService.search("historical withdrawn phrase", null, null, null, 5))
                .extracting(SourceChunkSearchResult::sourceVersionId)
                .doesNotContain(replacedSource);
        assertThat(searchService.search("   ", null, null, null, 5)).isEmpty();
    }

    @Test
    void supportsExactPhrasesPartialTermsRankingAndSourceMetadata() {
        UUID exactPhraseSource = createFixtureSource(
                "Exact phrase fixture", "IN-MH", "amber cobalt phrase fixture"
        );
        createFixtureSource("Reordered phrase fixture", "IN-MH", "cobalt amber phrase fixture");
        createFixtureSource("Partial term fixture", "IN-MH", "retrievalprefix fixture");
        createFixtureSource("Partial term duplicate", "IN-MH", "retrievalprefix fixture");
        UUID highRankSource = createFixtureSource(
                "High rank fixture", "IN-MH", "ranktoken red blue green"
        );
        createFixtureSource("Lower rank fixture", "IN-MH", "ranktoken red");

        assertThat(searchService.search("\"amber cobalt\"", null, null, null, 5))
                .extracting(SourceChunkSearchResult::sourceId)
                .containsExactly(exactPhraseSource);
        assertThat(searchService.search("\"amber cobalt\" fixture", null, null, null, 5))
                .extracting(SourceChunkSearchResult::sourceId)
                .containsExactly(exactPhraseSource);
        assertThat(searchService.search("\"amber cobalt\" absent", null, null, null, 5)).isEmpty();
        List<SourceChunkSearchResult> partialResults = searchService.search(
                "retrievalpref", null, null, null, 5
        );
        assertThat(partialResults).hasSize(1);
        assertThat(partialResults.get(0).text()).isEqualTo("retrievalprefix fixture");

        List<SourceChunkSearchResult> ranked = searchService.search(
                "ranktoken red blue", "IN-MH", null, null, 5
        );
        assertThat(ranked).isNotEmpty();
        assertThat(ranked.get(0).sourceId()).isEqualTo(highRankSource);
        assertThat(ranked.get(0).title()).startsWith("High rank fixture");
        assertThat(ranked.get(0).officialUrl()).startsWith("https://example.gov.in/");
        assertThat(ranked.get(0).jurisdiction()).isEqualTo("IN-MH");
        assertThat(ranked.get(0).versionNumber()).isEqualTo(1);
        assertThat(searchService.search("nomatchdeterministic", null, null, null, 5)).isEmpty();
    }

    @Test
    void matchesPrefixesOnlyAtWordBoundariesAndRanksTitleHeadingThenChunkText() {
        UUID titleMatch = createFixtureSource(
                "Synthetic rankingneedle title", "IN-MH", null, "distinct title match"
        );
        UUID headingMatch = createFixtureSource(
                "Synthetic heading rank fixture", "IN-MH", "rankingneedle heading", "distinct heading match"
        );
        UUID textMatch = createFixtureSource(
                "Synthetic body rank fixture", "IN-MH", null, "rankingneedle appears in chunk body"
        );
        UUID boundaryMatch = createFixtureSource(
                "Synthetic prefix boundary fixture", "IN-MH", null, "prefixlike token"
        );

        assertThat(searchService.search("rankingneedle", null, null, null, 5))
                .extracting(SourceChunkSearchResult::sourceId)
                .containsExactly(titleMatch, headingMatch, textMatch);
        assertThat(searchService.search("prefixl", null, null, boundaryMatch, 5))
                .extracting(SourceChunkSearchResult::sourceId)
                .containsExactly(boundaryMatch);
        assertThat(searchService.search("fixli", null, null, boundaryMatch, 5)).isEmpty();
    }

    @Test
    void preservesUnicodeCombiningMarksDuringKeywordRetrieval() {
        String decomposedWord = "क\u093cागदपत्र";
        UUID sourceId = createFixtureSource(
                "Synthetic Unicode fixture", "IN-MH", "Unicode combining-mark evidence",
                decomposedWord + " अर्जासाठी आवश्यक आहे."
        );

        assertThat(searchService.search(decomposedWord, "IN-MH", null, sourceId, 3))
                .extracting(SourceChunkSearchResult::sourceId)
                .containsExactly(sourceId);
    }

    private EvaluationDataset readDataset() throws IOException {
        return objectMapper.readValue(
                new ClassPathResource("retrieval/evaluation.json").getInputStream(),
                EvaluationDataset.class
        );
    }

    private UUID createPublishedSource(EvaluationDocument document) {
        UUID sourceId = sourceDocumentService.create(new CreateSourceRequest(
                document.title(),
                "Synthetic evaluation fixture; not official guidance",
                "Synthetic test fixture",
                "https://example.gov.in/retrieval/" + document.key() + "/" + UUID.randomUUID(),
                document.jurisdiction(),
                "test-fixture",
                null
        ), ACTOR).id();
        var version = sourceDocumentService.createVersion(sourceId,
                new com.example.assistant.source.api.CreateSourceVersionRequest(document.text(), null), ACTOR);
        sourceDocumentService.approveVersion(sourceId, version.id(), ACTOR);
        sourceDocumentService.publishVersion(sourceId, version.id(), ACTOR);
        sourceDocumentService.changeStatus(sourceId,
                new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "TEST_FIXTURE"), ACTOR);
        chunkRepository.saveAndFlush(new SourceChunkEntity(
                UUID.randomUUID(),
                sourceId,
                version.id(),
                0,
                document.heading(),
                null,
                document.text(),
                null
        ));
        return sourceId;
    }

    private UUID createSuspendedMatchingSource() {
        UUID sourceId = createSource("Synthetic suspended fixture");
        var version = sourceDocumentService.createVersion(sourceId,
                new com.example.assistant.source.api.CreateSourceVersionRequest(
                        "inactive fixture phrase", null), ACTOR);
        sourceDocumentService.approveVersion(sourceId, version.id(), ACTOR);
        sourceDocumentService.publishVersion(sourceId, version.id(), ACTOR);
        chunkRepository.saveAndFlush(new SourceChunkEntity(
                UUID.randomUUID(), sourceId, version.id(), 0, "inactive", null,
                "inactive fixture phrase", null
        ));
        return sourceId;
    }

    private UUID createSupersededMatchingSource() {
        UUID sourceId = createSource("Synthetic versioned fixture");
        var oldVersion = sourceDocumentService.createVersion(sourceId,
                new com.example.assistant.source.api.CreateSourceVersionRequest(
                        "historical withdrawn phrase", null), ACTOR);
        sourceDocumentService.approveVersion(sourceId, oldVersion.id(), ACTOR);
        sourceDocumentService.publishVersion(sourceId, oldVersion.id(), ACTOR);
        chunkRepository.saveAndFlush(new SourceChunkEntity(
                UUID.randomUUID(), sourceId, oldVersion.id(), 0, "old", null,
                "historical withdrawn phrase", null
        ));
        var currentVersion = sourceDocumentService.createVersion(sourceId,
                new com.example.assistant.source.api.CreateSourceVersionRequest(
                        "current synthetic fixture", null), ACTOR);
        sourceDocumentService.approveVersion(sourceId, currentVersion.id(), ACTOR);
        sourceDocumentService.publishVersion(sourceId, currentVersion.id(), ACTOR);
        sourceDocumentService.changeStatus(sourceId,
                new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "TEST_FIXTURE"), ACTOR);
        chunkRepository.saveAndFlush(new SourceChunkEntity(
                UUID.randomUUID(), sourceId, currentVersion.id(), 0, "current", null,
                "current synthetic fixture", null
        ));
        return oldVersion.id();
    }

    private UUID createSource(String title) {
        return sourceDocumentService.create(new CreateSourceRequest(
                title + " " + UUID.randomUUID(),
                "Synthetic evaluation fixture; not official guidance",
                "Synthetic test fixture",
                "https://example.gov.in/retrieval/" + UUID.randomUUID(),
                "IN",
                "test-fixture",
                null
        ), ACTOR).id();
    }

    private UUID createFixtureSource(String title, String jurisdiction, String text) {
        return createFixtureSource(title, jurisdiction, "Test heading", text);
    }

    private UUID createFixtureSource(String title, String jurisdiction, String heading, String text) {
        UUID sourceId = sourceDocumentService.create(new CreateSourceRequest(
                title + " " + UUID.randomUUID(),
                "Synthetic retrieval fixture; not official guidance",
                "Synthetic test fixture",
                "https://example.gov.in/retrieval/" + UUID.randomUUID(),
                jurisdiction,
                "test-fixture",
                null
        ), ACTOR).id();
        var version = sourceDocumentService.createVersion(sourceId,
                new com.example.assistant.source.api.CreateSourceVersionRequest(text, null), ACTOR);
        sourceDocumentService.approveVersion(sourceId, version.id(), ACTOR);
        sourceDocumentService.publishVersion(sourceId, version.id(), ACTOR);
        sourceDocumentService.changeStatus(sourceId,
                new ChangeSourceStatusRequest(SourceStatus.ACTIVE, "TEST_FIXTURE"), ACTOR);
        chunkRepository.saveAndFlush(new SourceChunkEntity(
                UUID.randomUUID(), sourceId, version.id(), 0, heading, null, text, null
        ));
        return sourceId;
    }

    private static <T> MetricTotals measure(
            EvaluationDataset dataset,
            QuerySearch<T> search,
            Map<String, T> documentIds
    ) {
        MetricTotals metrics = new MetricTotals();
        dataset.queries().forEach(search::search);
        long start = System.nanoTime();
        for (int pass = 0; pass < TIMED_PASSES; pass++) {
            for (EvaluationQuery query : dataset.queries()) {
                List<T> actual = search.search(query);
                if (pass == 0) {
                    Set<T> expected = query.relevantDocuments().stream()
                            .map(documentIds::get)
                            .collect(java.util.stream.Collectors.toSet());
                    if (actual.isEmpty()) {
                        metrics.noResults++;
                    }
                    if (query.answerable()) {
                        metrics.answerable++;
                        metrics.relevantTotal += expected.size();
                        long relevantFound = actual.stream().filter(expected::contains).count();
                        metrics.relevantRetrieved += relevantFound;
                        metrics.precisionNumerator += relevantFound;
                        for (int rank = 0; rank < actual.size(); rank++) {
                            if (expected.contains(actual.get(rank))) {
                                metrics.reciprocalRank += 1.0 / (rank + 1);
                                break;
                            }
                        }
                    }
                }
            }
        }
        long elapsed = System.nanoTime() - start;
        metrics.queries = dataset.queries().size();
        metrics.elapsedNanos = elapsed;
        return metrics;
    }

    @FunctionalInterface
    private interface QuerySearch<T> {
        List<T> search(EvaluationQuery query);
    }

    private static final class MetricTotals {
        private int answerable;
        private int queries;
        private int noResults;
        private int relevantTotal;
        private long relevantRetrieved;
        private long precisionNumerator;
        private double reciprocalRank;
        private long elapsedNanos;

        private double recallAtK() {
            return relevantRetrieved / (double) relevantTotal;
        }

        private double precisionAtK() {
            return precisionNumerator / (double) (answerable * EVALUATION_K);
        }

        private double mrr() {
            return reciprocalRank / answerable;
        }

        private double noResultRate() {
            return noResults / (double) queries;
        }

        private double averageLatencyMillis() {
            return elapsedNanos / 1_000_000.0 / (TIMED_PASSES * queries);
        }
    }

    private record EvaluationDataset(
            String notice,
            List<EvaluationDocument> documents,
            List<EvaluationQuery> queries,
            String datasetVersion,
            String datasetDescription
    ) {
    }

    private record EvaluationDocument(
            String key,
            String title,
            String jurisdiction,
            String heading,
            String text,
            String expectedSourceId,
            String expectedRelevantChunkId
    ) {
    }

    private record EvaluationQuery(
            String key,
            String language,
            String query,
            List<String> relevantDocuments,
            boolean answerable,
            boolean crossLanguage,
            boolean expectedAnswerable,
            List<String> expectedSourceIds,
            List<String> expectedRelevantChunks,
            String evaluationNotes
    ) {
    }
}
