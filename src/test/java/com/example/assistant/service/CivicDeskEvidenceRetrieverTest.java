package com.example.assistant.service;

import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.source.retrieval.HybridSourceChunkSearchService;
import com.example.assistant.source.retrieval.SourceChunkSearchResult;
import com.example.assistant.source.retrieval.SourceChunkSearchService;
import com.example.assistant.source.embedding.EmbeddingProviderException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CivicDeskEvidenceRetrieverTest {

    @Test
    void preservesOriginalQuestionAndUsesKeywordBaselineWhenEmbeddingsAreDisabled() {
        SourceChunkSearchService keyword = mock(SourceChunkSearchService.class);
        HybridSourceChunkSearchService hybrid = mock(HybridSourceChunkSearchService.class);
        SourceChunkSearchResult result = result();
        when(keyword.search("महाराष्ट्र योजना eligibility", null, null, null, 4))
                .thenReturn(List.of(result));
        CivicDeskEvidenceRetriever retriever = retriever(false, keyword, hybrid);

        assertThat(retriever.search("महाराष्ट्र योजना eligibility", 4)).containsExactly(result);

        verify(keyword).search("महाराष्ट्र योजना eligibility", null, null, null, 4);
        verifyNoInteractions(hybrid);
    }

    @Test
    void usesExistingMultilingualHybridSearchWithoutTranslatingQuestionWhenEnabled() {
        SourceChunkSearchService keyword = mock(SourceChunkSearchService.class);
        HybridSourceChunkSearchService hybrid = mock(HybridSourceChunkSearchService.class);
        SourceChunkSearchResult result = result();
        when(hybrid.search("निवास प्रमाण क्या है?", "निवास प्रमाण क्या है?", null, null, null, 4))
                .thenReturn(List.of(result));
        CivicDeskEvidenceRetriever retriever = retriever(true, keyword, hybrid);

        assertThat(retriever.search("निवास प्रमाण क्या है?", 4)).containsExactly(result);

        verify(hybrid).search("निवास प्रमाण क्या है?", "निवास प्रमाण क्या है?", null, null, null, 4);
        verifyNoInteractions(keyword);
    }

    @Test
    void redactsKnownPersonalDataOnlyForEmbeddingQueryAndKeepsOriginalKeywordQuestion() {
        SourceChunkSearchService keyword = mock(SourceChunkSearchService.class);
        HybridSourceChunkSearchService hybrid = mock(HybridSourceChunkSearchService.class);
        CivicDeskEvidenceRetriever retriever = retriever(true, keyword, hybrid);
        String original = "माझा ईमेल citizen@example.com अर्जासाठी";
        String redacted = "माझा ईमेल [REDACTED EMAIL] अर्जासाठी";
        when(hybrid.search(original, redacted, null, null, null, 4)).thenReturn(List.of());

        assertThat(retriever.search(original, 4)).isEmpty();

        verify(hybrid).search(original, redacted, null, null, null, 4);
        verifyNoInteractions(keyword);
    }

    @Test
    void fallsBackToLocalKeywordRetrievalOnClassifiedEmbeddingProviderFailure() {
        SourceChunkSearchService keyword = mock(SourceChunkSearchService.class);
        HybridSourceChunkSearchService hybrid = mock(HybridSourceChunkSearchService.class);
        SourceChunkSearchResult result = result();
        when(hybrid.search("my email citizen@example.com", "my email [REDACTED EMAIL]",
                null, null, null, 4))
                .thenThrow(new EmbeddingProviderException(
                        EmbeddingProviderException.FailureType.RATE_LIMITED
                ));
        when(keyword.search("my email citizen@example.com", null, null, null, 4))
                .thenReturn(List.of(result));
        CivicDeskEvidenceRetriever retriever = retriever(true, keyword, hybrid);

        assertThat(retriever.search("my email citizen@example.com", 4)).containsExactly(result);

        verify(keyword).search("my email citizen@example.com", null, null, null, 4);
    }

    private static CivicDeskEvidenceRetriever retriever(
            boolean embeddingEnabled,
            SourceChunkSearchService keyword,
            HybridSourceChunkSearchService hybrid
    ) {
        return new CivicDeskEvidenceRetriever(
                keyword,
                hybrid,
                new EmbeddingProperties(embeddingEnabled, "text-multilingual-embedding-002", 768, 5, 0.35, 10000),
                new CivicDeskSensitiveInputRedactor()
        );
    }

    private static SourceChunkSearchResult result() {
        UUID sourceId = UUID.randomUUID();
        return new SourceChunkSearchResult(
                UUID.randomUUID(), sourceId, UUID.randomUUID(), 1, "Synthetic evidence",
                "https://example.gov.in/synthetic", "IN", "test", 0,
                null, null, "Synthetic retrieval result", 26, 0.8
        );
    }
}
