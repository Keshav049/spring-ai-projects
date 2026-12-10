package com.example.assistant.controller;

import com.example.assistant.dto.ChatRequest;
import com.example.assistant.dto.CreateDocumentRequest;
import com.example.assistant.dto.DocumentResponse;
import com.example.assistant.dto.KnowledgeChatResponse;
import com.example.assistant.dto.SearchResponse;
import com.example.assistant.service.KnowledgeChatService;
import com.example.assistant.service.KnowledgeDocumentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge")
@Validated
public class KnowledgeController {

    private final KnowledgeDocumentService documentService;
    private final KnowledgeChatService knowledgeChatService;

    public KnowledgeController(
            KnowledgeDocumentService documentService,
            KnowledgeChatService knowledgeChatService
    ) {
        this.documentService = documentService;
        this.knowledgeChatService = knowledgeChatService;
    }

    @PostMapping("/documents")
    public DocumentResponse addDocument(@Valid @RequestBody CreateDocumentRequest request) {
        return documentService.add(request);
    }

    @GetMapping("/documents")
    public List<DocumentResponse> listDocuments() {
        return documentService.list();
    }

    @GetMapping("/documents/{id}")
    public DocumentResponse getDocument(@PathVariable String id) {
        return documentService.get(id);
    }

    @DeleteMapping("/documents/{id}")
    public void deleteDocument(@PathVariable String id) {
        documentService.delete(id);
    }

    @GetMapping("/search")
    public SearchResponse search(
            @RequestParam @NotBlank @Size(max = 300) String query,
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit
    ) {
        return new SearchResponse(documentService.search(query, limit));
    }

    @PostMapping("/chat")
    public KnowledgeChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return knowledgeChatService.ask(request.message());
    }
}
