package com.example.assistant.bootstrap;

import com.example.assistant.dto.CreateDocumentRequest;
import com.example.assistant.service.KnowledgeDocumentService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class SampleDataLoader implements CommandLineRunner {

    private final KnowledgeDocumentService documentService;

    public SampleDataLoader(KnowledgeDocumentService documentService) {
        this.documentService = documentService;
    }

    @Override
    public void run(String... args) {
        if (documentService.count() > 0) {
            return;
        }
        documentService.add(new CreateDocumentRequest(
                "Spring Boot service health",
                "Spring Boot Actuator provides production-ready monitoring endpoints. " +
                        "The health endpoint is available at /actuator/health. " +
                        "Applications should expose only the actuator endpoints they need."
        ));
        documentService.add(new CreateDocumentRequest(
                "RAG application design",
                "Retrieval augmented generation first retrieves relevant knowledge, then adds that " +
                        "knowledge to the model prompt. The model should be instructed to answer from " +
                        "the retrieved context and admit when the context is insufficient."
        ));
        documentService.add(new CreateDocumentRequest(
                "Java API validation",
                "Jakarta Bean Validation supports constraints such as NotBlank, Size, Min and Max. " +
                        "Spring MVC validates request DTOs when controller parameters use @Valid."
        ));
    }
}
