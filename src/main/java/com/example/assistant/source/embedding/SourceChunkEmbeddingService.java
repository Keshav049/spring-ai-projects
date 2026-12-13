package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.service.CivicDeskSensitiveInputRedactor;
import com.example.assistant.source.ingestion.SourceChunkEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Service
public class SourceChunkEmbeddingService {

    private final EmbeddingProperties properties;
    private final TextEmbeddingProvider provider;
    private final SourceChunkVectorRepository vectorRepository;
    private final CivicDeskSensitiveInputRedactor redactor;

    public SourceChunkEmbeddingService(
            EmbeddingProperties properties,
            TextEmbeddingProvider provider,
            SourceChunkVectorRepository vectorRepository,
            CivicDeskSensitiveInputRedactor redactor
    ) {
        this.properties = properties;
        this.provider = provider;
        this.vectorRepository = vectorRepository;
        this.redactor = redactor;
    }

    @Transactional
    public int embedNewChunks(List<SourceChunkEntity> chunks) {
        if (!properties.enabled() || chunks.isEmpty()) {
            return 0;
        }
        List<ChunkInput> missing = chunks.stream()
                .map(chunk -> new ChunkInput(chunk, embeddingText(chunk)))
                .filter(input -> !vectorRepository.hasCurrentEmbedding(
                        input.chunk().getId(), checksum(input.text())
                ))
                .toList();
        if (missing.isEmpty()) {
            return 0;
        }

        List<float[]> vectors = provider.embedDocuments(missing.stream().map(ChunkInput::text).toList());
        if (vectors.size() != missing.size()) {
            throw new IllegalStateException("The embedding provider returned an incomplete chunk batch");
        }
        vectors.forEach(vector -> {
            if (vector == null || vector.length != properties.dimensions()) {
                throw new IllegalStateException("The embedding provider returned an incompatible vector dimension");
            }
        });
        for (int index = 0; index < missing.size(); index++) {
            float[] vector = vectors.get(index);
            String checksum = checksum(missing.get(index).text());
            vectorRepository.save(missing.get(index).chunk().getId(), checksum, vector);
        }
        return missing.size();
    }

    public float[] embedQuery(String query) {
        if (!properties.enabled()) {
            throw new SemanticRetrievalUnavailableException("Semantic retrieval is disabled");
        }
        float[] vector = provider.embedQuery(redactor.redact(query));
        if (vector == null || vector.length != properties.dimensions()) {
            throw new IllegalStateException("The embedding provider returned an incompatible query dimension");
        }
        return vector;
    }

    private String embeddingText(SourceChunkEntity chunk) {
        String text = chunk.getHeading() == null || chunk.getHeading().isBlank()
                ? chunk.getTextContent()
                : chunk.getHeading() + "\n" + chunk.getTextContent();
        return redactor.redact(text);
    }

    private static String checksum(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
        }
    }

    private record ChunkInput(SourceChunkEntity chunk, String text) {
    }
}
