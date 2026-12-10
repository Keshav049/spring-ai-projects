package com.example.assistant.service;

import com.example.assistant.dto.ChatMessagesRequest.ChatMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatService {

    private final ChatClient chatClient;

    public ChatService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public String chat(List<ChatMessage> messages) {
        List<Message> promptMessages = messages.stream()
                .map(message -> switch (message.role()) {
                    case "system" -> (Message) new SystemMessage(message.message());
                    case "user" -> new UserMessage(message.message());
                    default -> throw new IllegalArgumentException("Unsupported chat role: " + message.role());
                })
                .toList();

        String reply = chatClient.prompt()
                .messages(promptMessages)
                .call()
                .content();

        if (reply == null || reply.isBlank()) {
            throw new IllegalStateException("The model returned an empty response");
        }

        return reply.trim();
    }
}
