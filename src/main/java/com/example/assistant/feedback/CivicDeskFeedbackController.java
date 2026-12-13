package com.example.assistant.feedback;

import com.example.assistant.dto.CivicDeskFeedbackRequest;
import com.example.assistant.dto.CivicDeskFeedbackResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/civicdesk/feedback")
public class CivicDeskFeedbackController {

    private final CivicDeskFeedbackService feedbackService;

    public CivicDeskFeedbackController(CivicDeskFeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public CivicDeskFeedbackResponse submit(@Valid @RequestBody CivicDeskFeedbackRequest request) {
        return feedbackService.submit(request);
    }
}
