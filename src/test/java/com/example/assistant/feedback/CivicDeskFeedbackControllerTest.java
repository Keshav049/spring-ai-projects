package com.example.assistant.feedback;

import com.example.assistant.dto.CivicDeskFeedbackResponse;
import com.example.assistant.dto.CivicDeskFeedbackType;
import com.example.assistant.security.ApiSecurityErrorHandler;
import com.example.assistant.security.SourceSecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CivicDeskFeedbackController.class)
@Import({SourceSecurityConfiguration.class, ApiSecurityErrorHandler.class})
@TestPropertySource(properties = "app.security.jwt.issuer-uri=https://issuer.example.test")
class CivicDeskFeedbackControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CivicDeskFeedbackService feedbackService;

    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void acceptsAuthenticatedValidatedFeedback() throws Exception {
        UUID requestId = UUID.randomUUID();
        when(feedbackService.submit(any())).thenReturn(new com.example.assistant.dto.CivicDeskFeedbackResponse(
                UUID.randomUUID(), requestId, CivicDeskFeedbackType.HELPFUL, Instant.now()
        ));

        mockMvc.perform(post("/api/v1/civicdesk/feedback")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Request-Id", "untrusted-client-value")
                        .content("{\"requestId\":\"" + requestId + "\",\"type\":\"HELPFUL\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Request-Id",
                        matchesPattern("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")))
                .andExpect(jsonPath("$.requestId").value(requestId.toString()))
                .andExpect(jsonPath("$.type").value("HELPFUL"));
    }

    @Test
    void rejectsInvalidFeedbackAndRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/civicdesk/feedback")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\":\"invalid\",\"type\":\"SOMETHING_ELSE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));

        mockMvc.perform(post("/api/v1/civicdesk/feedback")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\":\"00000000-0000-0000-0000-000000000001\","
                                + "\"type\":\"HELPFUL\",\"explanation\":\"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));

        mockMvc.perform(post("/api/v1/civicdesk/feedback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\":\"00000000-0000-0000-0000-000000000001\","
                                + "\"type\":\"HELPFUL\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deniesActuatorMetricsWithoutTheAdminRole() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/actuator/metrics")
                        .with(jwt()))
                .andExpect(status().isForbidden());
    }
}
