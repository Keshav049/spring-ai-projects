package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import org.junit.jupiter.api.Test;
import com.google.genai.types.ContentEmbedding;
import com.google.genai.types.EmbedContentResponse;
import com.google.genai.errors.ApiException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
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
    void rejectsMalformedResponsesAndDoesNotExposeProviderMessages() {
        GoogleGenAiEmbeddingClient embeddingClient = mock(GoogleGenAiEmbeddingClient.class);
        GoogleGenAiTextEmbeddingProvider provider = provider(embeddingClient);
        when(embeddingClient.embed(anyString(), anyList(), anyInt(), anyString()))
                .thenReturn(response(1, 12));
        assertThatThrownBy(() -> provider.embedQuery("dimension test"))
                .isInstanceOf(EmbeddingProviderException.class)
                .hasMessageContaining("INVALID_RESPONSE");

        when(embeddingClient.embed(anyString(), anyList(), anyInt(), anyString()))
                .thenThrow(new IllegalStateException("sensitive provider detail"));
        assertThatThrownBy(() -> provider.embedQuery("failure test"))
                .isInstanceOf(EmbeddingProviderException.class)
                .hasMessageNotContaining("sensitive provider detail");
    }

    @Test
    void classifiesRateLimitServerAuthenticationTimeoutAndEmptyResponses() {
        GoogleGenAiEmbeddingClient embeddingClient = mock(GoogleGenAiEmbeddingClient.class);
        GoogleGenAiTextEmbeddingProvider provider = provider(embeddingClient);
        ApiException rateLimit = new ApiException(429, "RESOURCE_EXHAUSTED", "sensitive provider detail");
        doThrow(rateLimit).when(embeddingClient).embed(anyString(), anyList(), anyInt(), anyString());
        assertFailureType(provider, EmbeddingProviderException.FailureType.RATE_LIMITED);

        ApiException serverError = new ApiException(503, "UNAVAILABLE", "sensitive provider detail");
        doThrow(serverError).when(embeddingClient).embed(anyString(), anyList(), anyInt(), anyString());
        assertFailureType(provider, EmbeddingProviderException.FailureType.SERVER_ERROR);

        ApiException unauthorized = new ApiException(401, "UNAUTHENTICATED", "sensitive provider detail");
        doThrow(unauthorized).when(embeddingClient).embed(anyString(), anyList(), anyInt(), anyString());
        assertFailureType(provider, EmbeddingProviderException.FailureType.AUTHENTICATION);

        doThrow(new java.util.concurrent.CompletionException(
                        new java.net.SocketTimeoutException("sensitive provider detail")
                )).when(embeddingClient).embed(anyString(), anyList(), anyInt(), anyString());
        assertFailureType(provider, EmbeddingProviderException.FailureType.TIMEOUT);

        org.mockito.Mockito.doReturn(EmbedContentResponse.builder().embeddings(List.of()).build())
                .when(embeddingClient).embed(anyString(), anyList(), anyInt(), anyString());
        assertFailureType(provider, EmbeddingProviderException.FailureType.INVALID_RESPONSE);
    }

    @Test
    void recordsProviderLatencyWithoutQueryLabels() {
        GoogleGenAiEmbeddingClient embeddingClient = mock(GoogleGenAiEmbeddingClient.class);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        GoogleGenAiTextEmbeddingProvider provider = new GoogleGenAiTextEmbeddingProvider(
                embeddingClient,
                new EmbeddingProperties(true, "text-multilingual-embedding-002", 768, 5, 0.35, 10000),
                registry
        );
        when(embeddingClient.embed(anyString(), anyList(), anyInt(), anyString())).thenReturn(response(1));

        provider.embedQuery("private query text");

        assertThat(registry.get("app.embedding.provider.latency").tag("operation", "retrieval_query")
                .timer().count()).isEqualTo(1);
        assertThat(registry.getMeters()).allSatisfy(meter ->
                assertThat(meter.getId().getTags()).extracting("value")
                        .doesNotContain("private query text"));
    }

    private static GoogleGenAiTextEmbeddingProvider provider(GoogleGenAiEmbeddingClient embeddingClient) {
        return new GoogleGenAiTextEmbeddingProvider(
                embeddingClient,
                new EmbeddingProperties(true, "text-multilingual-embedding-002", 768, 5, 0.35, 10000),
                new SimpleMeterRegistry()
        );
    }

    private static void assertFailureType(
            GoogleGenAiTextEmbeddingProvider provider,
            EmbeddingProviderException.FailureType expected
    ) {
        assertThatThrownBy(() -> provider.embedQuery("synthetic query"))
                .isInstanceOfSatisfying(EmbeddingProviderException.class,
                        exception -> assertThat(exception.failureType()).isEqualTo(expected));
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
