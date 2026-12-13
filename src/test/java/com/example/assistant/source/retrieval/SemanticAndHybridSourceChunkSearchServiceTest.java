package com.example.assistant.source.retrieval;

import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.source.embedding.SemanticRetrievalUnavailableException;
import com.example.assistant.source.embedding.SourceChunkEmbeddingService;
import com.example.assistant.source.embedding.SourceChunkVectorRepository;
import com.example.assistant.source.embedding.TextEmbeddingProvider;
import com.example.assistant.service.CivicDeskSensitiveInputRedactor;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SemanticAndHybridSourceChunkSearchServiceTest {

    @Test
    void semanticSearchAppliesFiltersAndMinimumSimilarity() {
        SourceChunkEmbeddingService embeddings = mock(SourceChunkEmbeddingService.class);
        SourceChunkVectorRepository vectors = mock(SourceChunkVectorRepository.class);
        UUID sourceId = UUID.randomUUID();
        SourceChunkSearchResult included = result(UUID.randomUUID(), sourceId, 0.81);
        SourceChunkSearchResult belowThreshold = result(UUID.randomUUID(), sourceId, 0.2);
        float[] queryVector = new float[768];
        when(embeddings.embedQuery("synthetic question")).thenReturn(queryVector);
        when(vectors.search(queryVector, "IN-MH", "benefits", sourceId, 3))
                .thenReturn(List.of(included, belowThreshold));

        SemanticSourceChunkSearchService service = new SemanticSourceChunkSearchService(
                embeddings, vectors,
                new EmbeddingProperties(true, "text-multilingual-embedding-002", 768, 5, 0.35, 10000)
        );

        assertThat(service.search("synthetic question", "IN-MH", "benefits", sourceId, 3))
                .containsExactly(included);
        verify(vectors).search(queryVector, "IN-MH", "benefits", sourceId, 3);
    }

    @Test
    void semanticSearchReturnsNoResultsForEmptyInputAndFailsClearlyWhenDisabled() {
        SourceChunkEmbeddingService embeddings = mock(SourceChunkEmbeddingService.class);
        SourceChunkVectorRepository vectors = mock(SourceChunkVectorRepository.class);
        SemanticSourceChunkSearchService service = new SemanticSourceChunkSearchService(
                embeddings, vectors,
                new EmbeddingProperties(false, "text-multilingual-embedding-002", 768, 5, 0.35, 10000)
        );
        assertThat(service.search("  ", null, null, null, 5)).isEmpty();
        when(embeddings.embedQuery("query")).thenThrow(
                new SemanticRetrievalUnavailableException("disabled")
        );
        assertThatThrownBy(() -> service.search("query", null, null, null, 5))
                .isInstanceOf(SemanticRetrievalUnavailableException.class);
    }

    @Test
    void standaloneSemanticSearchRedactsBeforeCallingTheEmbeddingProvider() {
        EmbeddingProperties properties = new EmbeddingProperties(
                true, "text-multilingual-embedding-002", 768, 5, 0.35, 10000
        );
        TextEmbeddingProvider provider = mock(TextEmbeddingProvider.class);
        SourceChunkVectorRepository vectors = mock(SourceChunkVectorRepository.class);
        SourceChunkSearchResult result = result(UUID.randomUUID(), UUID.randomUUID(), 0.91);
        float[] queryVector = new float[768];
        when(provider.embedQuery("Contact [REDACTED EMAIL] at [REDACTED PHONE]"))
                .thenReturn(queryVector);
        when(vectors.search(queryVector, null, null, null, 3)).thenReturn(List.of(result));
        SourceChunkEmbeddingService embeddings = new SourceChunkEmbeddingService(
                properties,
                provider,
                vectors,
                new CivicDeskSensitiveInputRedactor()
        );
        SemanticSourceChunkSearchService service = new SemanticSourceChunkSearchService(
                embeddings, vectors, properties
        );

        assertThat(service.search("Contact citizen@example.com at 9876543210", null, null, null, 3))
                .containsExactly(result);

        verify(provider).embedQuery("Contact [REDACTED EMAIL] at [REDACTED PHONE]");
    }

    @Test
    void hybridSearchFusesKeywordAndSemanticRanksUsingReciprocalRankFusion() {
        SourceChunkSearchService keyword = mock(SourceChunkSearchService.class);
        SemanticSourceChunkSearchService semantic = mock(SemanticSourceChunkSearchService.class);
        UUID sharedId = UUID.randomUUID();
        SourceChunkSearchResult keywordFirst = result(sharedId, UUID.randomUUID(), 0.7);
        SourceChunkSearchResult keywordOnly = result(
                UUID.randomUUID(), new UUID(0, 1), 0.6
        );
        SourceChunkSearchResult semanticFirst = result(sharedId, keywordFirst.sourceId(), 0.95);
        SourceChunkSearchResult semanticOnly = result(
                UUID.randomUUID(), new UUID(0, 2), 0.91
        );
        when(keyword.search("question", null, null, null, 3))
                .thenReturn(List.of(keywordFirst, keywordOnly));
        when(semantic.search("question", null, null, null, 3))
                .thenReturn(List.of(semanticFirst, semanticOnly));

        HybridSourceChunkSearchService service = new HybridSourceChunkSearchService(keyword, semantic);

        List<SourceChunkSearchResult> results = service.search("question", null, null, null, 3);
        assertThat(results).extracting(SourceChunkSearchResult::chunkId)
                .containsExactly(sharedId, keywordOnly.chunkId(), semanticOnly.chunkId());
        assertThat(results.get(0).relevance()).isEqualTo(2.0 / 61.0);
        assertThat(results.get(1).relevance()).isEqualTo(1.0 / 62.0);
    }

    @Test
    void hybridSearchCanKeepOriginalKeywordQuestionAndUseRedactedEmbeddingQuestion() {
        SourceChunkSearchService keyword = mock(SourceChunkSearchService.class);
        SemanticSourceChunkSearchService semantic = mock(SemanticSourceChunkSearchService.class);
        String original = "citizen@example.com benefit";
        String redacted = "[REDACTED EMAIL] benefit";
        SourceChunkSearchResult keywordResult = result(UUID.randomUUID(), UUID.randomUUID(), 0.8);
        SourceChunkSearchResult semanticResult = result(UUID.randomUUID(), UUID.randomUUID(), 0.7);
        when(keyword.search(original, null, null, null, 3)).thenReturn(List.of(keywordResult));
        when(semantic.search(redacted, null, null, null, 3)).thenReturn(List.of(semanticResult));

        HybridSourceChunkSearchService service = new HybridSourceChunkSearchService(keyword, semantic);

        assertThat(service.search(original, redacted, null, null, null, 3))
                .extracting(SourceChunkSearchResult::chunkId)
                .containsExactlyInAnyOrder(keywordResult.chunkId(), semanticResult.chunkId());
        verify(keyword).search(original, null, null, null, 3);
        verify(semantic).search(redacted, null, null, null, 3);
    }

    private static SourceChunkSearchResult result(UUID chunkId, UUID sourceId, double score) {
        return new SourceChunkSearchResult(
                chunkId, sourceId, UUID.randomUUID(), 1, "Synthetic fixture",
                "https://example.gov.in/fixture", "IN-MH", "benefits", 0,
                null, null, "Synthetic content " + chunkId, 20, score
        );
    }
}
