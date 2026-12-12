package com.example.assistant.source.api;

import com.example.assistant.source.retrieval.SourceChunkSearchResult;
import com.example.assistant.source.retrieval.SourceChunkSearchService;
import com.example.assistant.source.retrieval.SemanticSourceChunkSearchService;
import com.example.assistant.source.retrieval.HybridSourceChunkSearchService;
import com.example.assistant.config.EmbeddingProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/source-search")
@Validated
public class SourceChunkSearchController {

    private final SourceChunkSearchService searchService;
    private final SemanticSourceChunkSearchService semanticSearchService;
    private final HybridSourceChunkSearchService hybridSearchService;
    private final EmbeddingProperties embeddingProperties;

    public SourceChunkSearchController(
            SourceChunkSearchService searchService,
            SemanticSourceChunkSearchService semanticSearchService,
            HybridSourceChunkSearchService hybridSearchService,
            EmbeddingProperties embeddingProperties
    ) {
        this.searchService = searchService;
        this.semanticSearchService = semanticSearchService;
        this.hybridSearchService = hybridSearchService;
        this.embeddingProperties = embeddingProperties;
    }

    @GetMapping
    public List<SourceChunkSearchResult> search(
            @RequestParam @NotBlank @Size(max = 300) String query,
            @RequestParam(required = false) @SupportedJurisdiction String jurisdiction,
            @RequestParam(required = false)
            @Size(max = 80)
            @Pattern(regexp = "[a-z0-9][a-z0-9_-]*") String category,
            @RequestParam(required = false) UUID sourceId,
            @RequestParam(required = false) @Min(1) @Max(20) Integer limit
    ) {
        return searchService.search(query, jurisdiction, category, sourceId, resultLimit(limit));
    }

    @GetMapping("/semantic")
    public List<SourceChunkSearchResult> semanticSearch(
            @RequestParam @NotBlank @Size(max = 300) String query,
            @RequestParam(required = false) @SupportedJurisdiction String jurisdiction,
            @RequestParam(required = false)
            @Size(max = 80)
            @Pattern(regexp = "[a-z0-9][a-z0-9_-]*") String category,
            @RequestParam(required = false) UUID sourceId,
            @RequestParam(required = false) @Min(1) @Max(20) Integer limit
    ) {
        return semanticSearchService.search(query, jurisdiction, category, sourceId, resultLimit(limit));
    }

    @GetMapping("/hybrid")
    public List<SourceChunkSearchResult> hybridSearch(
            @RequestParam @NotBlank @Size(max = 300) String query,
            @RequestParam(required = false) @SupportedJurisdiction String jurisdiction,
            @RequestParam(required = false)
            @Size(max = 80)
            @Pattern(regexp = "[a-z0-9][a-z0-9_-]*") String category,
            @RequestParam(required = false) UUID sourceId,
            @RequestParam(required = false) @Min(1) @Max(20) Integer limit
    ) {
        return hybridSearchService.search(query, jurisdiction, category, sourceId, resultLimit(limit));
    }

    private int resultLimit(Integer requestedLimit) {
        return requestedLimit == null ? embeddingProperties.defaultTopK() : requestedLimit;
    }
}
