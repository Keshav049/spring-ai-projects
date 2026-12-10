package com.example.assistant.service;

import com.example.assistant.dto.CreateDocumentRequest;
import com.example.assistant.dto.DocumentResponse;
import com.example.assistant.model.KnowledgeDocument;
import com.example.assistant.repository.KnowledgeDocumentRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class KnowledgeDocumentService {

    private static final Pattern WORD_SEPARATOR = Pattern.compile("[^\\p{L}\\p{N}]+");

    private final KnowledgeDocumentRepository repository;

    public KnowledgeDocumentService(KnowledgeDocumentRepository repository) {
        this.repository = repository;
    }

    public DocumentResponse add(CreateDocumentRequest request) {
        KnowledgeDocument document = new KnowledgeDocument(
                UUID.randomUUID().toString(),
                request.title().trim(),
                request.content().trim(),
                Instant.now()
        );
        return toResponse(repository.save(document));
    }

    public List<DocumentResponse> list() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    public DocumentResponse get(String id) {
        return repository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    public void delete(String id) {
        if (!repository.deleteById(id)) {
            throw new DocumentNotFoundException(id);
        }
    }

    public List<DocumentResponse> search(String query, int limit) {
        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        return repository.findAll().stream()
                .map(document -> new ScoredDocument(document, score(document, normalizedQuery)))
                .filter(result -> result.score() > 0)
                .sorted((left, right) -> Integer.compare(right.score(), left.score()))
                .limit(limit)
                .map(result -> toResponse(result.document()))
                .toList();
    }

    private int score(KnowledgeDocument document, String query) {
        String searchableText = (document.title() + " " + document.content()).toLowerCase(Locale.ROOT);
        List<String> terms = Arrays.stream(WORD_SEPARATOR.split(query))
                .filter(term -> term.length() > 2)
                .distinct()
                .toList();

        int score = 0;
        for (String term : terms) {
            if (searchableText.contains(term)) {
                score++;
            }
        }
        return score;
    }

    private DocumentResponse toResponse(KnowledgeDocument document) {
        return new DocumentResponse(document.id(), document.title(), document.content(), document.createdAt());
    }

    private record ScoredDocument(KnowledgeDocument document, int score) {
    }
}
