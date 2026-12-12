package com.example.assistant.controller;

import com.example.assistant.dto.DocumentResponse;
import com.example.assistant.security.ApiSecurityErrorHandler;
import com.example.assistant.security.SourceSecurityConfiguration;
import com.example.assistant.service.KnowledgeChatService;
import com.example.assistant.service.KnowledgeDocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(KnowledgeController.class)
@Import({SourceSecurityConfiguration.class, ApiSecurityErrorHandler.class})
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
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/knowledge/documents/doc-1"))
                .andExpect(jsonPath("$.id").value("doc-1"))
                .andExpect(jsonPath("$.title").value("Spring AI"));
    }

    @Test
    void listsDocuments() throws Exception {
        when(documentService.list(0, 50)).thenReturn(List.of(new DocumentResponse(
                "doc-1", "Spring AI", "Spring AI content", Instant.parse("2026-01-01T00:00:00Z")
        )));

        mockMvc.perform(get("/api/knowledge/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Spring AI"));
    }

    @Test
    void listsDocumentsUsingRequestedPageAndSize() throws Exception {
        when(documentService.list(2, 10)).thenReturn(List.of());

        mockMvc.perform(get("/api/knowledge/documents").param("page", "2").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void rejectsDocumentListPageSizeAboveMaximum() throws Exception {
        mockMvc.perform(get("/api/knowledge/documents").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
    }

    @Test
    void rejectsDocumentWithBlankTitle() throws Exception {
        mockMvc.perform(post("/api/knowledge/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"content\":\"Some content\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.path").value("/api/knowledge/documents"))
                .andExpect(jsonPath("$.fieldErrors.title").exists());
    }

    @Test
    void deletesDocumentWithNoContentResponse() throws Exception {
        mockMvc.perform(delete("/api/knowledge/documents/doc-1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @Test
    void returnsStructuredErrorsForInvalidSearchParameters() throws Exception {
        mockMvc.perform(get("/api/knowledge/search")
                        .param("query", "public service")
                        .param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.path").value("/api/knowledge/search"))
                .andExpect(jsonPath("$.fieldErrors").isMap());
    }
}
