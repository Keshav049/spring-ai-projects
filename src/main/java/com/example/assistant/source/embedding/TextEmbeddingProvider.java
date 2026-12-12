package com.example.assistant.source.embedding;

import java.util.List;

public interface TextEmbeddingProvider {

    List<float[]> embedDocuments(List<String> texts);

    float[] embedQuery(String text);
}
