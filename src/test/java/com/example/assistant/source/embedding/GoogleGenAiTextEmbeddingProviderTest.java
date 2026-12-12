package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import org.junit.jupiter.api.Test;
import com.google.genai.types.ContentEmbedding;
import com.google.genai.types.EmbedContentResponse;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GoogleGenAiTextEmbeddingProviderTest {

    @Test
    void usesMultilingualModelAndRetrievalDocumentTask() {
        GoogleGenAiEmbeddingClient embeddingClient = mock(GoogleGenAiEmbeddingClient.class);
        GoogleGenAiTextEmbeddingProvider provider = provider(embeddingClient);
        when(embeddingClient.embed(anyString(), anyList(), anyInt(), anyString()))
                .thenReturn(response(2));

        List<float[]> vectors = provider.embedDocuments(List.of("Marathi fixture", "Hindi fixture"));

        assertThat(vectors).hasSize(2);
        assertThat(vectors.get(0)).hasSize(768);
        verify(embeddingClient).embed(
                "text-multilingual-embedding-002",
                List.of("Marathi fixture", "Hindi fixture"),
                768,
                "RETRIEVAL_DOCUMENT"
        );
    }

    @Test
    void usesRetrievalQueryTaskForQueryEmbeddings() {
        GoogleGenAiEmbeddingClient embeddingClient = mock(GoogleGenAiEmbeddingClient.class);
        GoogleGenAiTextEmbeddingProvider provider = provider(embeddingClient);
        when(embeddingClient.embed(anyString(), anyList(), anyInt(), anyString()))
                .thenReturn(response(1));

        assertThat(provider.embedQuery("synthetic query")).hasSize(768);

        verify(embeddingClient).embed(
                "text-multilingual-embedding-002", List.of("synthetic query"), 768, "RETRIEVAL_QUERY"
        );
    }

    @Test
    void rejectsWrongDimensionsAndPreservesProviderFailures() {
        GoogleGenAiEmbeddingClient embeddingClient = mock(GoogleGenAiEmbeddingClient.class);
        GoogleGenAiTextEmbeddingProvider provider = provider(embeddingClient);
        when(embeddingClient.embed(anyString(), anyList(), anyInt(), anyString()))
                .thenReturn(response(1, 12));
        assertThatThrownBy(() -> provider.embedQuery("dimension test"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unexpected vector dimension");

        when(embeddingClient.embed(anyString(), anyList(), anyInt(), anyString()))
                .thenThrow(new IllegalStateException("provider unavailable"));
        assertThatThrownBy(() -> provider.embedQuery("failure test"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("provider unavailable");
    }

    private static GoogleGenAiTextEmbeddingProvider provider(GoogleGenAiEmbeddingClient embeddingClient) {
        return new GoogleGenAiTextEmbeddingProvider(
                embeddingClient,
                new EmbeddingProperties(true, "text-multilingual-embedding-002", 768, 5, 0.35)
        );
    }

    private static EmbedContentResponse response(int count) {
        return response(count, 768);
    }

    private static EmbedContentResponse response(int count, int dimensions) {
        List<ContentEmbedding> embeddings = new java.util.ArrayList<>();
        for (int index = 0; index < count; index++) {
            List<Float> vector = new java.util.ArrayList<>();
            for (int dimension = 0; dimension < dimensions; dimension++) {
                vector.add(dimension == 0 ? 1.0f : 0.0f);
            }
            embeddings.add(ContentEmbedding.builder().values(vector).build());
        }
        return EmbedContentResponse.builder().embeddings(embeddings).build();
    }
}
