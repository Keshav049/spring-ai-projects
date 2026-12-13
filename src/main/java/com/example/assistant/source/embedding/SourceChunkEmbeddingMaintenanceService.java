package com.example.assistant.source.embedding;

import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.source.domain.SourceVersionNotFoundException;
import com.example.assistant.source.ingestion.SourceChunkJpaRepository;
import com.example.assistant.source.persistence.SourceVersionJpaRepository;
import com.example.assistant.source.service.SourceDocumentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class SourceChunkEmbeddingMaintenanceService {

    private final EmbeddingProperties properties;
    private final SourceVersionJpaRepository versionRepository;
    private final SourceChunkJpaRepository chunkRepository;
    private final SourceChunkEmbeddingService embeddingService;
    private final SourceDocumentService sourceDocumentService;

    public SourceChunkEmbeddingMaintenanceService(
            EmbeddingProperties properties,
            SourceVersionJpaRepository versionRepository,
            SourceChunkJpaRepository chunkRepository,
            SourceChunkEmbeddingService embeddingService,
            SourceDocumentService sourceDocumentService
    ) {
        this.properties = properties;
        this.versionRepository = versionRepository;
        this.chunkRepository = chunkRepository;
        this.embeddingService = embeddingService;
        this.sourceDocumentService = sourceDocumentService;
    }

    @Transactional
    public int retryMissingOrOutdated(UUID sourceId, UUID versionId, String actorSubject) {
        if (!properties.enabled()) {
            throw new SemanticRetrievalUnavailableException("Semantic retrieval is disabled");
        }
        if (versionRepository.findByIdAndSourceDocument_Id(versionId, sourceId).isEmpty()) {
            throw new SourceVersionNotFoundException();
        }
        int regenerated = embeddingService.embedNewChunks(
                chunkRepository.findBySourceDocumentIdAndSourceVersionIdOrderByChunkSequence(
                        sourceId, versionId
                )
        );
        sourceDocumentService.recordAdministrativeOperation(
                sourceId, versionId, "EMBEDDING_RETRY", Integer.toString(regenerated), actorSubject
        );
        return regenerated;
    }
}
