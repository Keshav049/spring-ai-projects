package com.example.assistant.controller;

import com.example.assistant.dto.CivicDeskAnswerStatus;
import com.example.assistant.dto.CivicDeskChatResponse;
import com.example.assistant.security.ApiSecurityErrorHandler;
import com.example.assistant.security.SourceSecurityConfiguration;
import com.example.assistant.service.CivicDeskChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CivicDeskChatController.class)
@Import({SourceSecurityConfiguration.class, ApiSecurityErrorHandler.class})
@TestPropertySource(properties = "app.security.jwt.issuer-uri=https://issuer.example.test")
class CivicDeskChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CivicDeskChatService chatService;

    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void acceptsValidatedChatRequestAndReturnsStructuredAnswer() throws Exception {
        when(chatService.answer(any())).thenReturn(new CivicDeskChatResponse(
                "The source describes this process. [E1]", "en", CivicDeskAnswerStatus.ANSWERED,
                List.of(), null, "request-id", null, 12L, "Claims are not independently verified.",
                "en", "en", "en"
        ));

        mockMvc.perform(post("/api/v1/civicdesk/chat")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How can I apply?\",\"language\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("The source describes this process. [E1]"))
                .andExpect(jsonPath("$.language").value("en"))
                .andExpect(jsonPath("$.detectedLanguage").value("en"))
                .andExpect(jsonPath("$.requestedLanguage").value("en"))
                .andExpect(jsonPath("$.answerLanguage").value("en"))
                .andExpect(jsonPath("$.status").value("ANSWERED"))
                .andExpect(jsonPath("$.requestId").value("request-id"));

        verify(chatService).answer(any());
    }

    @Test
    void rejectsBlankQuestionAndUnsupportedLanguage() throws Exception {
        mockMvc.perform(post("/api/v1/civicdesk/chat")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\" \",\"language\":\"fr\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.question").exists())
                .andExpect(jsonPath("$.fieldErrors.language").exists());
    }

    @Test
    void requiresAuthenticationWhenProductionIssuerIsConfigured() throws Exception {
        mockMvc.perform(post("/api/v1/civicdesk/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How can I apply?\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_REQUIRED"));
    }
}
