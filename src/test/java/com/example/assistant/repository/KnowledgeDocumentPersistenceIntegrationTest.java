package com.example.assistant.repository;

import com.example.assistant.dto.CreateDocumentRequest;
import com.example.assistant.dto.DocumentResponse;
import com.example.assistant.exception.DuplicateResourceException;
import com.example.assistant.model.KnowledgeDocument;
import com.example.assistant.service.KnowledgeDocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class KnowledgeDocumentPersistenceIntegrationTest {

    @Autowired
    private KnowledgeDocumentService documentService;

    @Autowired
    private KnowledgeDocumentRepository documentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void persistsAndRetrievesDocumentsAndSearchesByTerms() {
        DocumentResponse document = createUniqueDocument();

        assertThat(documentService.get(document.id())).isEqualTo(document);
        assertThat(documentService.search(document.title().substring("Public notice ".length()), 10))
                .extracting("id")
                .contains(document.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT updated_at IS NOT NULL FROM knowledge_documents WHERE id = ?",
                Boolean.class,
                UUID.fromString(document.id())
        )).isTrue();
    }

    @Test
    void rejectsDuplicateDocumentIdentifiers() {
        String id = UUID.randomUUID().toString();
        KnowledgeDocument document = new KnowledgeDocument(
                id, "Duplicate identifier", "Test content", Instant.now()
        );
        documentRepository.save(document);

        assertThatThrownBy(() -> documentRepository.save(document))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void rollsBackDocumentWritesWithTheEnclosingTransaction() {
        long countBefore = documentService.count();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> transaction.execute(status -> {
            documentService.add(new CreateDocumentRequest(
                    "Rollback marker " + UUID.randomUUID(), "Rollback content"
            ));
            throw new IllegalStateException("trigger rollback");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(documentService.count()).isEqualTo(countBefore);
    }

    @Test
    void databaseEnforcesPrimaryKeyConstraint() {
        String id = UUID.randomUUID().toString();
        documentRepository.save(new KnowledgeDocument(id, "Constraint", "Content", Instant.now()));

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO knowledge_documents (id, title, content, created_at, updated_at)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, UUID.fromString(id), "Duplicate", "Duplicate content"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    private DocumentResponse createUniqueDocument() {
        String marker = "CivicEvidence" + UUID.randomUUID().toString().replace("-", "");
        return documentService.add(new CreateDocumentRequest(
                "Public notice " + marker,
                "Verified public-service details for " + marker
        ));
    }
}
