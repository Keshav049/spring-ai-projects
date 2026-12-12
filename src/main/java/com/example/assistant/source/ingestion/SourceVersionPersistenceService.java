package com.example.assistant.source.ingestion;

import com.example.assistant.source.api.CreateSourceVersionRequest;
import com.example.assistant.source.api.SourceVersionResponse;
import com.example.assistant.source.embedding.SourceChunkEmbeddingService;
import com.example.assistant.source.service.SourceDocumentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class SourceVersionPersistenceService {

    private final SourceDocumentService sourceDocumentService;
    private final SourceChunkJpaRepository chunkRepository;
    private final SourceIngestionAttemptJpaRepository attemptRepository;
    private final SourceChunkEmbeddingService embeddingService;

    public SourceVersionPersistenceService(
            SourceDocumentService sourceDocumentService,
            SourceChunkJpaRepository chunkRepository,
            SourceIngestionAttemptJpaRepository attemptRepository,
            SourceChunkEmbeddingService embeddingService
    ) {
        this.sourceDocumentService = sourceDocumentService;
        this.chunkRepository = chunkRepository;
        this.attemptRepository = attemptRepository;
        this.embeddingService = embeddingService;
    }

    @Transactional
    public SourceIngestionResponse persist(
            UUID sourceId,
            ParsedSourceDocument parsed,
            List<ChunkDraft> drafts,
            LocalDate publicationDate,
            String inputChecksum,
            String fileName,
            String mediaType,
            String actorSubject
    ) {
        SourceVersionResponse version = sourceDocumentService.createVersion(
                sourceId,
                new CreateSourceVersionRequest(parsed.content(), publicationDate),
                actorSubject
        );
        List<SourceChunkEntity> chunks = java.util.stream.IntStream.range(0, drafts.size())
                .mapToObj(index -> {
                    ChunkDraft draft = drafts.get(index);
                    return new SourceChunkEntity(
                        UUID.randomUUID(),
                        sourceId,
                        version.id(),
                        index,
                        draft.heading(),
                        draft.pageNumber(),
                        draft.content(),
                        null
                    );
                })
                .toList();
        chunkRepository.saveAllAndFlush(chunks);
        embeddingService.embedNewChunks(chunks);
        attemptRepository.saveAndFlush(new SourceIngestionAttemptEntity(
                UUID.randomUUID(),
                sourceId,
                version.id(),
                inputChecksum,
                fileName,
                mediaType,
                IngestionAttemptStatus.SUCCEEDED,
                null
        ));
        return new SourceIngestionResponse(sourceId, version, parsed.format(), inputChecksum, chunks.size());
    }
}
