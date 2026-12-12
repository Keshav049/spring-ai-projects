package com.example.assistant.source.api;

import com.example.assistant.source.service.SourceDocumentService;
import com.example.assistant.source.ingestion.SourceChunkReadService;
import com.example.assistant.source.ingestion.SourceChunkResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sources")
@Validated
public class SourceController {

    private final SourceDocumentService sourceService;
    private final SourceChunkReadService chunkReadService;

    public SourceController(SourceDocumentService sourceService, SourceChunkReadService chunkReadService) {
        this.sourceService = sourceService;
        this.chunkReadService = chunkReadService;
    }

    @GetMapping
    public PageResponse<SourceResponse> listSources(
            @RequestParam(required = false) @SupportedJurisdiction String jurisdiction,
            @RequestParam(required = false)
            @Size(max = 80)
            @Pattern(regexp = "[a-z0-9][a-z0-9_-]*") String category,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size
    ) {
        return sourceService.listPublic(jurisdiction, category, page, size);
    }

    @GetMapping("/{sourceId}")
    public SourceResponse getSource(@PathVariable UUID sourceId) {
        return sourceService.getPublic(sourceId);
    }

    @GetMapping("/{sourceId}/versions")
    public List<SourceVersionResponse> listVersions(@PathVariable UUID sourceId) {
        return sourceService.listPublicVersions(sourceId);
    }

    @GetMapping("/{sourceId}/versions/{versionId}/chunks")
    public List<SourceChunkResponse> listVersionChunks(
            @PathVariable UUID sourceId,
            @PathVariable UUID versionId
    ) {
        return chunkReadService.listPublicVersionChunks(sourceId, versionId);
    }
}
