package com.example.assistant.source.api;

import com.example.assistant.source.service.SourceDocumentService;
import com.example.assistant.source.ingestion.SourceIngestionResponse;
import com.example.assistant.source.ingestion.SourceIngestionService;
import com.example.assistant.source.embedding.SourceChunkEmbeddingMaintenanceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/sources")
public class AdminSourceController {

    private final SourceDocumentService sourceService;
    private final SourceIngestionService ingestionService;
    private final SourceChunkEmbeddingMaintenanceService embeddingMaintenanceService;

    public AdminSourceController(
            SourceDocumentService sourceService,
            SourceIngestionService ingestionService,
            SourceChunkEmbeddingMaintenanceService embeddingMaintenanceService
    ) {
        this.sourceService = sourceService;
        this.ingestionService = ingestionService;
        this.embeddingMaintenanceService = embeddingMaintenanceService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CONTENT_EDITOR', 'ADMIN')")
    public ResponseEntity<SourceResponse> createSource(
            @Valid @RequestBody CreateSourceRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        SourceResponse source = sourceService.create(request, jwt.getSubject());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/sources/{sourceId}")
                .buildAndExpand(source.id())
                .toUri();
        return ResponseEntity.created(location).body(source);
    }

    @PostMapping("/{sourceId}/versions")
    @PreAuthorize("hasAnyRole('CONTENT_EDITOR', 'ADMIN')")
    public ResponseEntity<SourceVersionResponse> createVersion(
            @PathVariable UUID sourceId,
            @Valid @RequestBody CreateSourceVersionRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        SourceVersionResponse version = ingestionService.ingestText(sourceId, request, jwt.getSubject())
                .version();
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/sources/{sourceId}/versions")
                .buildAndExpand(sourceId)
                .toUri();
        return ResponseEntity.created(location).body(version);
    }

    @PostMapping(value = "/{sourceId}/versions/ingest", consumes = "multipart/form-data")
    @PreAuthorize("hasAnyRole('CONTENT_EDITOR', 'ADMIN')")
    public ResponseEntity<SourceIngestionResponse> ingestSourceVersion(
            @PathVariable UUID sourceId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) java.time.LocalDate publicationDate,
            @AuthenticationPrincipal Jwt jwt
    ) {
        SourceIngestionResponse result = ingestionService.ingest(
                sourceId, file, publicationDate, jwt.getSubject()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/sources/{sourceId}/versions")
                .buildAndExpand(sourceId)
                .toUri();
        return ResponseEntity.created(location).body(result);
    }

    @PostMapping("/{sourceId}/versions/{versionId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public SourceVersionResponse approveVersion(
            @PathVariable UUID sourceId,
            @PathVariable UUID versionId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return sourceService.approveVersion(sourceId, versionId, jwt.getSubject());
    }

    @PostMapping("/{sourceId}/versions/{versionId}/publish")
    @PreAuthorize("hasRole('ADMIN')")
    public SourceVersionResponse publishVersion(
            @PathVariable UUID sourceId,
            @PathVariable UUID versionId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return sourceService.publishVersion(sourceId, versionId, jwt.getSubject());
    }

    @PatchMapping("/{sourceId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public SourceResponse changeStatus(
            @PathVariable UUID sourceId,
            @Valid @RequestBody ChangeSourceStatusRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return sourceService.changeStatus(sourceId, request, jwt.getSubject());
    }

    @PostMapping("/{sourceId}/versions/{versionId}/embeddings/retry")
    @PreAuthorize("hasAnyRole('CONTENT_EDITOR', 'ADMIN')")
    public EmbeddingRetryResponse retryEmbeddings(
            @PathVariable UUID sourceId,
            @PathVariable UUID versionId
    ) {
        int regenerated = embeddingMaintenanceService.retryMissingOrOutdated(sourceId, versionId);
        return new EmbeddingRetryResponse(sourceId, versionId, regenerated);
    }
}
