package com.example.assistant.source.embedding;

import com.google.genai.types.EmbedContentConfig;
import com.google.genai.types.EmbedContentResponse;

import java.util.List;

public interface GoogleGenAiEmbeddingClient {

    EmbedContentResponse embed(
            String model,
            List<String> texts,
            int dimensions,
            String taskType
    );
}
