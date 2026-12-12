package com.example.assistant.service;

import com.example.assistant.dto.CreateDocumentRequest;
import com.example.assistant.dto.DocumentResponse;
import com.example.assistant.model.KnowledgeDocument;
import com.example.assistant.repository.KnowledgeDocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

    @Transactional
    public DocumentResponse add(CreateDocumentRequest request) {
        KnowledgeDocument document = new KnowledgeDocument(
                UUID.randomUUID().toString(),
                request.title().trim(),
                request.content().trim(),
                Instant.now().truncatedTo(ChronoUnit.MICROS)
        );
        return toResponse(repository.save(document));
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(int page, int size) {
        return repository.findAll(page, size).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public long count() {
        return repository.count();
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(String id) {
        return repository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    @Transactional
    public void delete(String id) {
        if (!repository.deleteById(id)) {
            throw new DocumentNotFoundException(id);
        }
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> search(String query, int limit) {
        List<String> terms = searchTerms(query);
        return repository.findMatchingTerms(terms).stream()
                .map(document -> new ScoredDocument(document, score(document, terms)))
                .filter(result -> result.score() > 0)
                .sorted((left, right) -> Integer.compare(right.score(), left.score()))
                .limit(limit)
                .map(result -> toResponse(result.document()))
                .toList();
    }

    private int score(KnowledgeDocument document, List<String> terms) {
        String searchableText = (document.title() + " " + document.content()).toLowerCase(Locale.ROOT);

        int score = 0;
        for (String term : terms) {
            if (searchableText.contains(term)) {
                score++;
            }
        }
        return score;
    }

    private List<String> searchTerms(String query) {
        return Arrays.stream(WORD_SEPARATOR.split(query.toLowerCase(Locale.ROOT)))
                .filter(term -> term.length() > 2)
                .distinct()
                .toList();
    }

    private DocumentResponse toResponse(KnowledgeDocument document) {
        return new DocumentResponse(document.id(), document.title(), document.content(), document.createdAt());
    }

    private record ScoredDocument(KnowledgeDocument document, int score) {
    }
}
