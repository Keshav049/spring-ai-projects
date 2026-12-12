package com.example.assistant.service;

import com.example.assistant.ai.ChatCompletionService;
import com.example.assistant.ai.ChatCompletionService.ChatMessage;
import com.example.assistant.ai.ChatCompletionService.Role;
import com.example.assistant.dto.ChatMessagesRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatServiceTest {

    @Test
    void mapsRequestMessagesToProviderPortInRequestOrder() {
        ChatCompletionService completionService = mock(ChatCompletionService.class);
        when(completionService.complete(List.of(
                new ChatMessage(Role.SYSTEM, "Explain simply."),
                new ChatMessage(Role.USER, "What is Spring Boot?")
        ))).thenReturn("Spring Boot simplifies Java application development.");
        ChatService service = new ChatService(completionService);

        String answer = service.chat(List.of(
                new ChatMessagesRequest.ChatMessage("system", "Explain simply."),
                new ChatMessagesRequest.ChatMessage("user", "What is Spring Boot?")
        ));

        assertThat(answer).isEqualTo("Spring Boot simplifies Java application development.");
        verify(completionService).complete(argThat(messages -> messages.equals(List.of(
                new ChatMessage(Role.SYSTEM, "Explain simply."),
                new ChatMessage(Role.USER, "What is Spring Boot?")
        ))));
    }
}
