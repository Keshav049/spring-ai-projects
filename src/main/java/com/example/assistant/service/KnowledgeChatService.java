package com.example.assistant.service;

import com.example.assistant.dto.DocumentResponse;
import com.example.assistant.dto.KnowledgeChatResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class KnowledgeChatService {

    private static final String NO_CONTEXT_ANSWER =
            "I could not find relevant information in the available knowledge documents.";

    private final ChatClient chatClient;
    private final KnowledgeDocumentService documentService;
    private final int maxResults;

    public KnowledgeChatService(
            ChatClient chatClient,
            KnowledgeDocumentService documentService,
            @Value("${app.rag.max-results:4}") int maxResults
    ) {
        this.chatClient = chatClient;
        this.documentService = documentService;
        this.maxResults = maxResults;
    }

    public KnowledgeChatResponse ask(String question) {
        List<DocumentResponse> matches = documentService.search(question, maxResults);
        if (matches.isEmpty()) {
            return new KnowledgeChatResponse(NO_CONTEXT_ANSWER, List.of());
        }

        String context = matches.stream()
                .map(document -> "Document ID: " + document.id()
                        + "\nTitle: " + document.title()
                        + "\nContent: " + document.content())
                .collect(Collectors.joining("\n\n---\n\n"));

        String answer = chatClient.prompt()
                .system("Answer the question using only the supplied knowledge documents. "
                        + "Do not use outside knowledge or make assumptions. "
                        + "If the documents do not contain the answer, say that there is not "
                        + "enough information in the provided documents.")
                .user("Knowledge documents:\n" + context + "\n\nQuestion:\n" + question)
                .call()
                .content();

        if (answer == null || answer.isBlank()) {
            throw new IllegalStateException("The model returned an empty response");
        }

        return new KnowledgeChatResponse(
                answer.trim(),
                matches.stream().map(DocumentResponse::id).toList()
        );
    }
}
