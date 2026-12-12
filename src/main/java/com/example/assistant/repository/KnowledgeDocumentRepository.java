package com.example.assistant.repository;

import com.example.assistant.model.KnowledgeDocument;

import java.util.List;
import java.util.Optional;

public interface KnowledgeDocumentRepository {

    KnowledgeDocument save(KnowledgeDocument document);

    List<KnowledgeDocument> findAll(int page, int size);

    List<KnowledgeDocument> findMatchingTerms(List<String> terms);

    long count();

    Optional<KnowledgeDocument> findById(String id);

    boolean deleteById(String id);
}
