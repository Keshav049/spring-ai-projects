package com.example.assistant.service;

import com.example.assistant.dto.CreateDocumentRequest;
import com.example.assistant.repository.InMemoryKnowledgeDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KnowledgeDocumentServiceTest {

    private KnowledgeDocumentService service;

    @BeforeEach
    void setUp() {
        service = new KnowledgeDocumentService(new InMemoryKnowledgeDocumentRepository());
    }

    @Test
    void addsAndListsDocuments() {
        service.add(new CreateDocumentRequest("Spring Boot", "Spring Boot makes Java services easier."));

        assertThat(service.list(0, 50)).hasSize(1);
        assertThat(service.list(0, 50).getFirst().title()).isEqualTo("Spring Boot");
    }

    @Test
    void searchReturnsDocumentsWithMatchingTerms() {
        service.add(new CreateDocumentRequest("Java validation", "Use Jakarta validation in REST APIs."));
        service.add(new CreateDocumentRequest("Cooking", "Use fresh vegetables."));

        assertThat(service.search("Jakarta validation", 5))
                .extracting("title")
                .containsExactly("Java validation");
    }

    @Test
    void searchReturnsEmptyWhenNothingMatches() {
        service.add(new CreateDocumentRequest("Java", "Spring Boot service"));

        assertThat(service.search("gardening", 5)).isEmpty();
    }

    @Test
    void deletesExistingDocument() {
        String id = service.add(new CreateDocumentRequest("Java", "Java basics")).id();

        service.delete(id);

        assertThat(service.list(0, 50)).isEmpty();
    }

    @Test
    void listReturnsOnlyRequestedPage() {
        service.add(new CreateDocumentRequest("First document", "First content"));
        service.add(new CreateDocumentRequest("Second document", "Second content"));

        assertThat(service.list(0, 1)).hasSize(1);
        assertThat(service.list(1, 1)).hasSize(1);
        assertThat(service.count()).isEqualTo(2);
    }

    @Test
    void throwsWhenDocumentDoesNotExist() {
        assertThatThrownBy(() -> service.get("missing-id"))
                .isInstanceOf(DocumentNotFoundException.class);
    }
}
