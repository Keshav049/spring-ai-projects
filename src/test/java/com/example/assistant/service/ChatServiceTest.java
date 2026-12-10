package com.example.assistant.service;

import com.example.assistant.dto.ChatMessagesRequest.ChatMessage;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatServiceTest {

    @Test
    void mapsRequestMessagesToSpringAiInRequestOrder() {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        when(chatClient.prompt()).thenReturn(request);
        when(request.messages(org.mockito.ArgumentMatchers.<List<Message>>any())).thenReturn(request);
        when(request.call()).thenReturn(response);
        when(response.content()).thenReturn("Spring Boot simplifies Java application development.");
        ChatService service = new ChatService(chatClient);

        String answer = service.chat(List.of(
                new ChatMessage("system", "Explain simply."),
                new ChatMessage("user", "What is Spring Boot?")
        ));

        assertThat(answer).isEqualTo("Spring Boot simplifies Java application development.");
        verify(request).messages(List.of(
                new SystemMessage("Explain simply."),
                new UserMessage("What is Spring Boot?")
        ));
    }
}
