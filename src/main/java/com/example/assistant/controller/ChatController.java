package com.example.assistant.controller;

import com.example.assistant.dto.ChatMessagesRequest;
import com.example.assistant.dto.ChatResponse;
import com.example.assistant.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatMessagesRequest request) {
        return new ChatResponse(chatService.chat(request.messages()));
    }
}
