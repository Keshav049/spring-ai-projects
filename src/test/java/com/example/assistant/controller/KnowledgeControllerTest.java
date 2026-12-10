package com.example.assistant.controller;

import com.example.assistant.dto.DocumentResponse;
import com.example.assistant.service.KnowledgeChatService;
import com.example.assistant.service.KnowledgeDocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(KnowledgeController.class)
class KnowledgeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private KnowledgeDocumentService documentService;

    @MockBean
    private KnowledgeChatService knowledgeChatService;

    @Test
    void createsDocument() throws Exception {
        when(documentService.add(any())).thenReturn(new DocumentResponse(
                "doc-1", "Spring AI", "Spring AI content", Instant.parse("2026-01-01T00:00:00Z")
        ));

        mockMvc.perform(post("/api/knowledge/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Spring AI\",\"content\":\"Spring AI content\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("doc-1"))
                .andExpect(jsonPath("$.title").value("Spring AI"));
    }

    @Test
    void listsDocuments() throws Exception {
        when(documentService.list()).thenReturn(List.of(new DocumentResponse(
                "doc-1", "Spring AI", "Spring AI content", Instant.parse("2026-01-01T00:00:00Z")
        )));

        mockMvc.perform(get("/api/knowledge/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Spring AI"));
    }

    @Test
    void rejectsDocumentWithBlankTitle() throws Exception {
        mockMvc.perform(post("/api/knowledge/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"content\":\"Some content\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());
    }
}
