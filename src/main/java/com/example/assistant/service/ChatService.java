package com.example.assistant.service;

import com.example.assistant.dto.ChatMessagesRequest.ChatMessage;
import com.example.assistant.ai.ChatCompletionService;
import com.example.assistant.ai.ChatCompletionService.Role;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatService {

    private final ChatCompletionService chatCompletionService;

    public ChatService(ChatCompletionService chatCompletionService) {
        this.chatCompletionService = chatCompletionService;
    }

    public String chat(List<ChatMessage> messages) {
        List<ChatCompletionService.ChatMessage> promptMessages = messages.stream()
                .map(message -> switch (message.role()) {
                    case "system" -> new ChatCompletionService.ChatMessage(Role.SYSTEM, message.message());
                    case "user" -> new ChatCompletionService.ChatMessage(Role.USER, message.message());
                    default -> throw new IllegalArgumentException("Unsupported chat role");
                })
                .toList();

        return chatCompletionService.complete(promptMessages);
    }
}
