package com.example.assistant.repository;

import com.example.assistant.exception.DuplicateResourceException;
import com.example.assistant.model.KnowledgeDocument;
import com.example.assistant.model.KnowledgeDocumentEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Repository
@Transactional
public class JpaKnowledgeDocumentPersistenceAdapter implements KnowledgeDocumentRepository {

    private static final Sort DOCUMENT_ORDER = Sort.by(
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id")
    );

    private final JpaKnowledgeDocumentRepository repository;

    public JpaKnowledgeDocumentPersistenceAdapter(JpaKnowledgeDocumentRepository repository) {
        this.repository = repository;
    }

    @Override
    public KnowledgeDocument save(KnowledgeDocument document) {
        UUID id = UUID.fromString(document.id());
        if (repository.existsById(id)) {
            throw new DuplicateResourceException("A document with this identifier already exists");
        }
        KnowledgeDocumentEntity entity = new KnowledgeDocumentEntity(
                id,
                document.title(),
                document.content(),
                document.createdAt()
        );
        try {
            return toDomain(repository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("A document with this identifier already exists");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<KnowledgeDocument> findAll(int page, int size) {
        return repository.findAll(PageRequest.of(page, size, DOCUMENT_ORDER))
                .map(JpaKnowledgeDocumentPersistenceAdapter::toDomain)
                .getContent();
    }

    @Override
    @Transactional(readOnly = true)
    public List<KnowledgeDocument> findMatchingTerms(List<String> terms) {
        if (terms.isEmpty()) {
            return List.of();
        }
        Specification<KnowledgeDocumentEntity> matchingAnyTerm = (root, query, criteriaBuilder) ->
                criteriaBuilder.or(terms.stream()
                        .map(term -> {
                            String pattern = "%" + escapeLike(term.toLowerCase(Locale.ROOT)) + "%";
                            return criteriaBuilder.or(
                                    criteriaBuilder.like(
                                            criteriaBuilder.lower(root.get("title")), pattern, '\\'),
                                    criteriaBuilder.like(
                                            criteriaBuilder.lower(root.get("content")), pattern, '\\')
                            );
                        })
                        .toArray(jakarta.persistence.criteria.Predicate[]::new));
        return repository.findAll(matchingAnyTerm, DOCUMENT_ORDER).stream()
                .map(JpaKnowledgeDocumentPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long count() {
        return repository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<KnowledgeDocument> findById(String id) {
        return parseId(id).flatMap(repository::findById)
                .map(JpaKnowledgeDocumentPersistenceAdapter::toDomain);
    }

    @Override
    public boolean deleteById(String id) {
        Optional<UUID> parsedId = parseId(id);
        if (parsedId.isEmpty() || !repository.existsById(parsedId.get())) {
            return false;
        }
        repository.deleteById(parsedId.get());
        return true;
    }

    private static Optional<UUID> parseId(String id) {
        try {
            return Optional.of(UUID.fromString(id));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private static KnowledgeDocument toDomain(KnowledgeDocumentEntity entity) {
        return new KnowledgeDocument(
                entity.getId().toString(),
                entity.getTitle(),
                entity.getContent(),
                entity.getCreatedAt()
        );
    }
}
