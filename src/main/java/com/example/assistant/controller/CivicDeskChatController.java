package com.example.assistant.controller;

import com.example.assistant.dto.CivicDeskChatRequest;
import com.example.assistant.dto.CivicDeskChatResponse;
import com.example.assistant.service.CivicDeskChatService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/civicdesk")
public class CivicDeskChatController {

    private final CivicDeskChatService chatService;

    public CivicDeskChatController(CivicDeskChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/chat")
    public CivicDeskChatResponse chat(@Valid @RequestBody CivicDeskChatRequest request) {
        return chatService.answer(request);
    }
}
