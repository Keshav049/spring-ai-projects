package com.example.assistant.source.embedding;

import com.google.genai.types.EmbedContentConfig;
import com.google.genai.types.EmbedContentResponse;
import org.springframework.ai.google.genai.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SpringGoogleGenAiEmbeddingClient implements GoogleGenAiEmbeddingClient {

    private final GoogleGenAiEmbeddingConnectionDetails connectionDetails;

    public SpringGoogleGenAiEmbeddingClient(GoogleGenAiEmbeddingConnectionDetails connectionDetails) {
        this.connectionDetails = connectionDetails;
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
        return connectionDetails.getGenAiClient().models.embedContent(
                connectionDetails.getModelEndpointName(model),
                texts,
                config
        );
    }
}
