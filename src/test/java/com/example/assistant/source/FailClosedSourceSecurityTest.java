package com.example.assistant.source;

import com.example.assistant.security.ApiSecurityErrorHandler;
import com.example.assistant.security.SourceSecurityConfiguration;
import com.example.assistant.source.api.AdminSourceController;
import com.example.assistant.source.service.SourceDocumentService;
import com.example.assistant.source.ingestion.SourceIngestionService;
import com.example.assistant.source.embedding.SourceChunkEmbeddingMaintenanceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminSourceController.class)
@Import({SourceSecurityConfiguration.class, ApiSecurityErrorHandler.class})
class FailClosedSourceSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SourceDocumentService sourceService;

    @MockBean
    private SourceIngestionService ingestionService;

    @MockBean
    private SourceChunkEmbeddingMaintenanceService embeddingMaintenanceService;

    @Test
    void deniesAdminWritesWithStructuredErrorWhenIssuerIsNotConfigured() throws Exception {
        mockMvc.perform(post("/api/v1/admin/sources")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.path").value("/api/v1/admin/sources"));
    }
}
