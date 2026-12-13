package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import com.google.genai.errors.ApiException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.ai.google.genai.text.GoogleGenAiTextEmbeddingOptions.TaskType;
import org.springframework.stereotype.Component;

import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeoutException;

@Component
public class GoogleGenAiTextEmbeddingProvider implements TextEmbeddingProvider {

    private static final int MAX_INPUTS_PER_REQUEST = 100;
    private static final String LATENCY_METRIC = "app.embedding.provider.latency";

    private final GoogleGenAiEmbeddingClient embeddingClient;
    private final EmbeddingProperties properties;
    private final MeterRegistry meterRegistry;

    public GoogleGenAiTextEmbeddingProvider(
            GoogleGenAiEmbeddingClient embeddingClient,
            EmbeddingProperties properties,
            MeterRegistry meterRegistry
    ) {
        this.embeddingClient = embeddingClient;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public List<float[]> embedDocuments(List<String> texts) {
        if (texts.isEmpty()) {
            return List.of();
        }
        ArrayList<float[]> vectors = new ArrayList<>(texts.size());
        for (int start = 0; start < texts.size(); start += MAX_INPUTS_PER_REQUEST) {
            List<String> batch = texts.subList(start, Math.min(start + MAX_INPUTS_PER_REQUEST, texts.size()));
            vectors.addAll(embed(batch, TaskType.RETRIEVAL_DOCUMENT));
        }
        return List.copyOf(vectors);
    }

    @Override
    public float[] embedQuery(String text) {
        return embed(List.of(text), TaskType.RETRIEVAL_QUERY).get(0);
    }

    private List<float[]> embed(List<String> texts, TaskType taskType) {
        Timer.Sample sample = Timer.start(meterRegistry);
        String outcome = "success";
        try {
            com.google.genai.types.EmbedContentResponse response = embeddingClient.embed(
                    properties.modelIdentifier(), texts, properties.dimensions(), taskType.name()
            );
            List<com.google.genai.types.ContentEmbedding> embeddings =
                    response == null ? List.of() : response.embeddings().orElseGet(List::of);
            if (embeddings.size() != texts.size()) {
                throw new EmbeddingProviderException(EmbeddingProviderException.FailureType.INVALID_RESPONSE);
            }
            List<float[]> vectors = embeddings.stream()
                    .map(embedding -> toVector(embedding.values()))
                    .toList();
            vectors.forEach(this::validateVector);
            return vectors;
        } catch (EmbeddingProviderException exception) {
            outcome = "failure";
            recordProviderFailure();
            throw exception;
        } catch (RuntimeException exception) {
            outcome = "failure";
            recordProviderFailure();
            throw classify(exception);
        } finally {
            sample.stop(Timer.builder(LATENCY_METRIC)
                    .tag("operation", taskType.name().toLowerCase(java.util.Locale.ROOT))
                    .tag("outcome", outcome)
                    .register(meterRegistry));
        }
    }

    private void recordProviderFailure() {
        meterRegistry.counter("civicdesk.ai.provider.failures",
                "provider", "google-genai", "operation", "embedding").increment();
    }

    private static float[] toVector(Optional<List<Float>> values) {
        if (values.isEmpty()) {
            throw new EmbeddingProviderException(EmbeddingProviderException.FailureType.INVALID_RESPONSE);
        }
        float[] vector = new float[values.get().size()];
        for (int index = 0; index < vector.length; index++) {
            vector[index] = values.get().get(index);
        }
        return vector;
    }

    private void validateVector(float[] vector) {
        if (vector.length != properties.dimensions()) {
            throw new EmbeddingProviderException(EmbeddingProviderException.FailureType.INVALID_RESPONSE);
        }
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new EmbeddingProviderException(EmbeddingProviderException.FailureType.INVALID_RESPONSE);
            }
        }
    }

    private static EmbeddingProviderException classify(RuntimeException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApiException apiException) {
                int status = apiException.code();
                if (status == 429) {
                    return new EmbeddingProviderException(EmbeddingProviderException.FailureType.RATE_LIMITED);
                }
                if (status >= 500) {
                    return new EmbeddingProviderException(EmbeddingProviderException.FailureType.SERVER_ERROR);
                }
                if (status == 401 || status == 403) {
                    return new EmbeddingProviderException(EmbeddingProviderException.FailureType.AUTHENTICATION);
                }
                if (status >= 400) {
                    return new EmbeddingProviderException(EmbeddingProviderException.FailureType.CLIENT_ERROR);
                }
            }
            if (cause instanceof TimeoutException
                    || cause instanceof SocketTimeoutException
                    || cause instanceof InterruptedIOException) {
                return new EmbeddingProviderException(EmbeddingProviderException.FailureType.TIMEOUT);
            }
        }
        return new EmbeddingProviderException(EmbeddingProviderException.FailureType.UNKNOWN);
    }
}
