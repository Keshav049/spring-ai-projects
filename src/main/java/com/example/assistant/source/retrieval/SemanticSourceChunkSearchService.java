package com.example.assistant.source.retrieval;

import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.source.embedding.SourceChunkEmbeddingService;
import com.example.assistant.source.embedding.SourceChunkVectorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class SemanticSourceChunkSearchService {

    private final SourceChunkEmbeddingService embeddingService;
    private final SourceChunkVectorRepository vectorRepository;
    private final EmbeddingProperties properties;

    public SemanticSourceChunkSearchService(
            SourceChunkEmbeddingService embeddingService,
            SourceChunkVectorRepository vectorRepository,
            EmbeddingProperties properties
    ) {
        this.embeddingService = embeddingService;
        this.vectorRepository = vectorRepository;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public List<SourceChunkSearchResult> search(
            String query,
            String jurisdiction,
            String category,
            UUID sourceId,
            int limit
    ) {
        if (query == null || query.isBlank() || limit < 1) {
            return List.of();
        }
        float[] queryVector = embeddingService.embedQuery(query);
        return vectorRepository.search(queryVector, jurisdiction, category, sourceId, limit).stream()
                .filter(result -> result.relevance() >= properties.minimumSimilarity())
                .toList();
    }
}
