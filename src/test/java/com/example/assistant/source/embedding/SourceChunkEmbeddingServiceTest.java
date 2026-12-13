package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.service.CivicDeskSensitiveInputRedactor;
import com.example.assistant.source.ingestion.SourceChunkEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SourceChunkEmbeddingServiceTest {

    private TextEmbeddingProvider provider;
    private SourceChunkVectorRepository repository;
    private SourceChunkEmbeddingService service;
    private SourceChunkEntity chunk;

    @BeforeEach
    void setUp() {
        provider = mock(TextEmbeddingProvider.class);
        repository = mock(SourceChunkVectorRepository.class);
        service = new SourceChunkEmbeddingService(
                new EmbeddingProperties(true, "text-multilingual-embedding-002", 768, 5, 0.35, 10000),
                provider,
                repository,
                new CivicDeskSensitiveInputRedactor()
        );
        chunk = new SourceChunkEntity(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                0, "Eligibility", null, "Synthetic eligibility details.", null
        );
    }

    @Test
    void skipsUnchangedChunkContentForSameModel() {
        when(repository.hasCurrentEmbedding(chunk.getId(), checksum("Eligibility\nSynthetic eligibility details.")))
                .thenReturn(true);

        service.embedNewChunks(List.of(chunk));

        verify(provider, never()).embedDocuments(anyList());
        verify(repository, never()).save(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void persistsNewEmbeddingMetadataAndReembedsWhenModelHasChanged() {
        when(repository.hasCurrentEmbedding(chunk.getId(), checksum("Eligibility\nSynthetic eligibility details.")))
                .thenReturn(false);
        when(provider.embedDocuments(List.of("Eligibility\nSynthetic eligibility details.")))
                .thenReturn(List.of(vector()));

        service.embedNewChunks(List.of(chunk));

        verify(repository).save(
                eq(chunk.getId()),
                eq(checksum("Eligibility\nSynthetic eligibility details.")),
                org.mockito.ArgumentMatchers.argThat(value -> value.length == 768)
        );
    }

    @Test
    void providerFailureCanBeRetriedWithoutPersistingPartialVectors() {
        when(repository.hasCurrentEmbedding(chunk.getId(), checksum("Eligibility\nSynthetic eligibility details.")))
                .thenReturn(false);
        when(provider.embedDocuments(List.of("Eligibility\nSynthetic eligibility details.")))
                .thenThrow(new IllegalStateException("provider temporarily unavailable"))
                .thenReturn(List.of(vector()));

        assertThatThrownBy(() -> service.embedNewChunks(List.of(chunk)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("provider temporarily unavailable");
        verify(repository, never()).save(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        );

        service.embedNewChunks(List.of(chunk));

        verify(repository).save(
                eq(chunk.getId()),
                eq(checksum("Eligibility\nSynthetic eligibility details.")),
                org.mockito.ArgumentMatchers.argThat(value -> value.length == 768)
        );
    }

    @Test
    void rejectsUnexpectedBatchCountAndWrongVectorDimensions() {
        when(repository.hasCurrentEmbedding(chunk.getId(), checksum("Eligibility\nSynthetic eligibility details.")))
                .thenReturn(false);
        when(provider.embedDocuments(List.of("Eligibility\nSynthetic eligibility details.")))
                .thenReturn(List.of());
        assertThatThrownBy(() -> service.embedNewChunks(List.of(chunk)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("incomplete chunk batch");

        when(provider.embedDocuments(List.of("Eligibility\nSynthetic eligibility details.")))
                .thenReturn(List.of(new float[3]));
        assertThatThrownBy(() -> service.embedNewChunks(List.of(chunk)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("incompatible vector dimension");
        verify(repository, never()).save(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()
        );
    }

    @Test
    void redactsPiiBeforeDocumentAndQueryEmbedding() {
        chunk = new SourceChunkEntity(
                chunk.getId(), chunk.getSourceDocumentId(), chunk.getSourceVersionId(), 0, "Eligibility",
                null, "Synthetic public details for citizen@example.com, 9876543210 and ABCDE1234F.", null
        );
        String redacted = "Eligibility\nSynthetic public details for [REDACTED EMAIL], "
                + "[REDACTED PHONE] and [REDACTED ID].";
        when(repository.hasCurrentEmbedding(chunk.getId(), checksum(redacted))).thenReturn(false);
        when(provider.embedDocuments(List.of(redacted))).thenReturn(List.of(vector()));
        when(provider.embedQuery("Contact [REDACTED EMAIL] at [REDACTED PHONE], PAN [REDACTED ID]"))
                .thenReturn(vector());

        service.embedNewChunks(List.of(chunk));
        service.embedQuery("Contact citizen@example.com at 9876543210, PAN ABCDE1234F");

        verify(provider).embedDocuments(List.of(redacted));
        verify(provider).embedQuery("Contact [REDACTED EMAIL] at [REDACTED PHONE], PAN [REDACTED ID]");
    }

    private static float[] vector() {
        float[] vector = new float[768];
        vector[0] = 0.8f;
        return vector;
    }

    private static String checksum(String value) {
        try {
            return java.util.HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8))
            );
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
