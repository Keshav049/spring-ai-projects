package com.example.assistant.controller;

import com.example.assistant.security.ApiSecurityErrorHandler;
import com.example.assistant.security.SourceSecurityConfiguration;
import com.example.assistant.service.ChatService;
import com.example.assistant.dto.ChatMessagesRequest.ChatMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyList;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
@Import({SourceSecurityConfiguration.class, ApiSecurityErrorHandler.class})
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ChatService chatService;

    @Test
    void returnsAssistantReply() throws Exception {
        when(chatService.chat(anyList())).thenReturn("Hello. How can I help?");

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"messages":[
                                  {"role":"system","message":"Be concise."},
                                  {"role":"user","message":"Hello"}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Hello. How can I help?"));
    }

    @Test
    void rejectsBlankMessage() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"messages":[
                                  {"role":"system","message":"Be concise."},
                                  {"role":"user","message":" "}
                                ]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.path").value("/api/chat"))
                .andExpect(jsonPath("$.fieldErrors['messages[1].message']").exists());
    }

    @Test
    void rejectsMissingSystemMessage() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"messages":[{"role":"user","message":"Hello"}]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsUnsupportedRole() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"messages":[
                                  {"role":"system","message":"Be concise."},
                                  {"role":"assistant","message":"Hello"}
                                ]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['messages[1].role']").exists());
    }

    @Test
    void rejectsMissingMessages() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsMethodNotAllowedForUnsupportedHttpMethod() throws Exception {
        mockMvc.perform(get("/api/chat"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }

    @Test
    void returnsUnsupportedMediaTypeForNonJsonRequest() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("not json"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));
    }

    @Test
    void returnsConsistentErrorForUnknownEndpoint() throws Exception {
        mockMvc.perform(get("/api/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/unknown"))
                .andExpect(jsonPath("$.message").value("The requested resource was not found"));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.path").value("/api/chat"))
                .andExpect(jsonPath("$.message").value(
                        "Request body is missing or contains invalid JSON"
                ));
    }

    @Test
    void rejectsTooManyChatMessages() throws Exception {
        String messages = java.util.stream.IntStream.range(0, 21)
                .mapToObj(index -> "{\"role\":\"user\",\"message\":\"message-" + index + "\"}")
                .collect(java.util.stream.Collectors.joining(","));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[" + messages + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.messages").exists());
    }
}
