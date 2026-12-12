package com.example.assistant.source.ingestion;

import com.example.assistant.source.domain.SourceVersionNotFoundException;
import com.example.assistant.source.service.SourceDocumentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class SourceChunkReadService {

    private final SourceDocumentService sourceDocumentService;
    private final SourceChunkJpaRepository chunkRepository;

    public SourceChunkReadService(
            SourceDocumentService sourceDocumentService,
            SourceChunkJpaRepository chunkRepository
    ) {
        this.sourceDocumentService = sourceDocumentService;
        this.chunkRepository = chunkRepository;
    }

    @Transactional(readOnly = true)
    public List<SourceChunkResponse> listPublicVersionChunks(UUID sourceId, UUID versionId) {
        boolean visibleVersion = sourceDocumentService.listPublicVersions(sourceId).stream()
                .anyMatch(version -> version.id().equals(versionId));
        if (!visibleVersion) {
            throw new SourceVersionNotFoundException();
        }
        return chunkRepository.findBySourceVersionIdOrderByChunkSequence(versionId)
                .stream()
                .map(SourceChunkResponse::from)
                .toList();
    }
}
