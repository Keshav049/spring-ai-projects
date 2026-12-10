package com.example.assistant.repository;

import com.example.assistant.model.KnowledgeDocument;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class InMemoryKnowledgeDocumentRepository implements KnowledgeDocumentRepository {

    private final ConcurrentMap<String, KnowledgeDocument> documents = new ConcurrentHashMap<>();

    @Override
    public KnowledgeDocument save(KnowledgeDocument document) {
        documents.put(document.id(), document);
        return document;
    }

    @Override
    public List<KnowledgeDocument> findAll() {
        return documents.values().stream()
                .sorted(Comparator.comparing(KnowledgeDocument::createdAt).reversed())
                .toList();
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
