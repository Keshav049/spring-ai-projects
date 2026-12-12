package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import org.springframework.ai.google.genai.text.GoogleGenAiTextEmbeddingOptions.TaskType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.ArrayList;

@Component
public class GoogleGenAiTextEmbeddingProvider implements TextEmbeddingProvider {

    private static final int MAX_INPUTS_PER_REQUEST = 100;

    private final GoogleGenAiEmbeddingClient embeddingClient;
    private final EmbeddingProperties properties;

    public GoogleGenAiTextEmbeddingProvider(
            GoogleGenAiEmbeddingClient embeddingClient,
            EmbeddingProperties properties
    ) {
        this.embeddingClient = embeddingClient;
        this.properties = properties;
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
        com.google.genai.types.EmbedContentResponse response = embeddingClient.embed(
                properties.modelIdentifier(), texts, properties.dimensions(), taskType.name()
        );
        List<com.google.genai.types.ContentEmbedding> embeddings =
                response == null ? List.of() : response.embeddings().orElseGet(List::of);
        if (embeddings.size() != texts.size()) {
            throw new IllegalStateException("The embedding provider returned an incomplete response");
        }
        List<float[]> vectors = embeddings.stream()
                .map(embedding -> toVector(embedding.values()))
                .toList();
        vectors.forEach(this::validateVector);
        return vectors;
    }

    private static float[] toVector(Optional<List<Float>> values) {
        if (values.isEmpty()) {
            throw new IllegalStateException("The embedding provider returned an empty vector");
        }
        float[] vector = new float[values.get().size()];
        for (int index = 0; index < vector.length; index++) {
            vector[index] = values.get().get(index);
        }
        return vector;
    }

    private void validateVector(float[] vector) {
        if (vector.length != properties.dimensions()) {
            throw new IllegalStateException("The embedding provider returned an unexpected vector dimension");
        }
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new IllegalStateException("The embedding provider returned a non-finite vector value");
            }
        }
    }
}
