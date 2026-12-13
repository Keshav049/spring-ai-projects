package com.example.assistant.source.retrieval;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class HybridSourceChunkSearchService {

    private static final int RRF_CONSTANT = 60;

    private final SourceChunkSearchService keywordSearch;
    private final SemanticSourceChunkSearchService semanticSearch;

    public HybridSourceChunkSearchService(
            SourceChunkSearchService keywordSearch,
            SemanticSourceChunkSearchService semanticSearch
    ) {
        this.keywordSearch = keywordSearch;
        this.semanticSearch = semanticSearch;
    }

    public List<SourceChunkSearchResult> search(
            String query,
            String jurisdiction,
            String category,
            UUID sourceId,
            int limit
    ) {
        return search(query, query, jurisdiction, category, sourceId, limit);
    }

    public List<SourceChunkSearchResult> search(
            String keywordQuery,
            String semanticQuery,
            String jurisdiction,
            String category,
            UUID sourceId,
            int limit
    ) {
        if (limit < 1) {
            return List.of();
        }
        List<SourceChunkSearchResult> keywordResults = keywordSearch.search(
                keywordQuery, jurisdiction, category, sourceId, limit
        );
        List<SourceChunkSearchResult> semanticResults = semanticSearch.search(
                semanticQuery, jurisdiction, category, sourceId, limit
        );
        Map<UUID, FusedResult> fused = new HashMap<>();
        addRanks(fused, keywordResults);
        addRanks(fused, semanticResults);
        return fused.values().stream()
                .sorted(Comparator.comparingDouble(FusedResult::score).reversed()
                        .thenComparing(result -> result.chunk().title())
                        .thenComparing(result -> result.chunk().sourceId())
                        .thenComparingInt(result -> result.chunk().sequence()))
                .limit(limit)
                .map(result -> withRelevance(result.chunk(), result.score()))
                .toList();
    }

    private static void addRanks(
            Map<UUID, FusedResult> fused,
            List<SourceChunkSearchResult> results
    ) {
        for (int index = 0; index < results.size(); index++) {
            SourceChunkSearchResult result = results.get(index);
            double rankScore = 1.0 / (RRF_CONSTANT + index + 1);
            FusedResult prior = fused.get(result.chunkId());
            fused.put(result.chunkId(), prior == null
                    ? new FusedResult(result, rankScore)
                    : new FusedResult(prior.chunk(), prior.score() + rankScore));
        }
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

    private record FusedResult(SourceChunkSearchResult chunk, double score) {
    }
}
