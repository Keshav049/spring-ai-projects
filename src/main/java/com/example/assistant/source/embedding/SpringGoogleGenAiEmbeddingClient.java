package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import com.google.genai.Client;
import com.google.genai.types.EmbedContentConfig;
import com.google.genai.types.EmbedContentResponse;
import com.google.genai.types.HttpOptions;
import org.springframework.ai.google.genai.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SpringGoogleGenAiEmbeddingClient implements GoogleGenAiEmbeddingClient, AutoCloseable {

    private final GoogleGenAiEmbeddingConnectionDetails connectionDetails;
    private final Client client;

    public SpringGoogleGenAiEmbeddingClient(
            GoogleGenAiEmbeddingConnectionDetails connectionDetails,
            EmbeddingProperties properties
    ) {
        this.connectionDetails = connectionDetails;
        HttpOptions httpOptions = HttpOptions.builder()
                .timeout(properties.providerTimeoutMillis())
                .build();
        Client.Builder builder = Client.builder().httpOptions(httpOptions);
        if (connectionDetails.getApiKey() != null && !connectionDetails.getApiKey().isBlank()) {
            builder.apiKey(connectionDetails.getApiKey());
        } else {
            String projectId = connectionDetails.getProjectId();
            String location = connectionDetails.getLocation();
            if (projectId == null || projectId.isBlank() || location == null || location.isBlank()) {
                throw new SemanticRetrievalUnavailableException(
                        "Embedding provider credentials are not configured"
                );
            }
            builder.project(projectId).location(location).vertexAI(true);
        }
        this.client = builder.build();
    }

    @Override
    public EmbedContentResponse embed(
            String model,
            List<String> texts,
            int dimensions,
            String taskType
    ) {
        EmbedContentConfig config = EmbedContentConfig.builder()
                .outputDimensionality(dimensions)
                .taskType(taskType)
                .build();
        return client.models.embedContent(
                connectionDetails.getModelEndpointName(model),
                texts,
                config
        );
    }

    @Override
    public void close() {
        client.close();
    }
}
