package com.example.assistant.repository;

import com.example.assistant.model.KnowledgeDocument;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Stream;

public class InMemoryKnowledgeDocumentRepository implements KnowledgeDocumentRepository {

    private final ConcurrentMap<String, KnowledgeDocument> documents = new ConcurrentHashMap<>();

    @Override
    public KnowledgeDocument save(KnowledgeDocument document) {
        documents.put(document.id(), document);
        return document;
    }

    @Override
    public List<KnowledgeDocument> findAll(int page, int size) {
        return sortedDocuments()
                .skip((long) page * size)
                .limit(size)
                .toList();
    }

    @Override
    public List<KnowledgeDocument> findMatchingTerms(List<String> terms) {
        if (terms.isEmpty()) {
            return List.of();
        }
        return sortedDocuments()
                .filter(document -> terms.stream().anyMatch(term ->
                        (document.title() + " " + document.content())
                                .toLowerCase(Locale.ROOT)
                                .contains(term)))
                .toList();
    }

    @Override
    public long count() {
        return documents.size();
    }

    private Stream<KnowledgeDocument> sortedDocuments() {
        return documents.values().stream()
                .sorted(Comparator.comparing(KnowledgeDocument::createdAt).reversed());
    }

    @Override
    public Optional<KnowledgeDocument> findById(String id) {
        return Optional.ofNullable(documents.get(id));
    }

    @Override
    public boolean deleteById(String id) {
        return documents.remove(id) != null;
    }
}
