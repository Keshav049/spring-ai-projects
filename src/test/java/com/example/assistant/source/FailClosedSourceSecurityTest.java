package com.example.assistant.source;

import com.example.assistant.security.ApiSecurityErrorHandler;
import com.example.assistant.security.SourceSecurityConfiguration;
import com.example.assistant.controller.CivicDeskChatController;
import com.example.assistant.feedback.CivicDeskFeedbackController;
import com.example.assistant.feedback.CivicDeskFeedbackService;
import com.example.assistant.service.CivicDeskChatService;
import com.example.assistant.source.api.AdminSourceController;
import com.example.assistant.source.service.SourceDocumentService;
import com.example.assistant.source.ingestion.SourceIngestionService;
import com.example.assistant.source.ingestion.SourceIngestionAttemptJpaRepository;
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

@WebMvcTest({AdminSourceController.class, CivicDeskChatController.class, CivicDeskFeedbackController.class})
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

    @MockBean
    private SourceIngestionAttemptJpaRepository ingestionAttemptRepository;

    @MockBean
    private CivicDeskChatService civicDeskChatService;

    @MockBean
    private CivicDeskFeedbackService civicDeskFeedbackService;

    @Test
    void deniesAdminWritesWithStructuredErrorWhenIssuerIsNotConfigured() throws Exception {
        mockMvc.perform(post("/api/v1/admin/sources")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.path").value("/api/v1/admin/sources"));
    }

    @Test
    void deniesCivicDeskChatWhenIssuerIsNotConfigured() throws Exception {
        mockMvc.perform(post("/api/v1/civicdesk/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How can I apply?\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.path").value("/api/v1/civicdesk/chat"));
    }

    @Test
    void deniesFeedbackWhenIssuerIsNotConfigured() throws Exception {
        mockMvc.perform(post("/api/v1/civicdesk/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\":\"00000000-0000-0000-0000-000000000001\","
                                + "\"type\":\"HELPFUL\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void deniesActuatorMetricsWhenIssuerIsNotConfigured() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());
    }
}
