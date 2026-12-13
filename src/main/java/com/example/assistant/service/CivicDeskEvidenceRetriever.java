package com.example.assistant.service;

import com.example.assistant.config.EmbeddingProperties;
import com.example.assistant.source.embedding.EmbeddingProviderException;
import com.example.assistant.source.retrieval.HybridSourceChunkSearchService;
import com.example.assistant.source.retrieval.SourceChunkSearchResult;
import com.example.assistant.source.retrieval.SourceChunkSearchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CivicDeskEvidenceRetriever {

    private static final Logger logger = LoggerFactory.getLogger(CivicDeskEvidenceRetriever.class);

    private final SourceChunkSearchService keywordSearch;
    private final HybridSourceChunkSearchService hybridSearch;
    private final EmbeddingProperties embeddingProperties;
    private final CivicDeskSensitiveInputRedactor redactor;

    public CivicDeskEvidenceRetriever(
            SourceChunkSearchService keywordSearch,
            HybridSourceChunkSearchService hybridSearch,
            EmbeddingProperties embeddingProperties,
            CivicDeskSensitiveInputRedactor redactor
    ) {
        this.keywordSearch = keywordSearch;
        this.hybridSearch = hybridSearch;
        this.embeddingProperties = embeddingProperties;
        this.redactor = redactor;
    }

    public List<SourceChunkSearchResult> search(String originalQuestion, int limit) {
        if (embeddingProperties.enabled()) {
            try {
                return hybridSearch.search(
                        originalQuestion, redactor.redact(originalQuestion), null, null, null, limit
                );
            } catch (EmbeddingProviderException exception) {
                logger.warn("Semantic CivicDesk retrieval failed ({}); using keyword retrieval",
                        exception.failureType());
            }
        }
        return keywordSearch.search(originalQuestion, null, null, null, limit);
    }

    public boolean semanticRetrievalEnabled() {
        return embeddingProperties.enabled();
    }
}
