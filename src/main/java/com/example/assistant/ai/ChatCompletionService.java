package com.example.assistant.ai;

import java.time.Duration;
import java.util.List;

public interface ChatCompletionService {

    String complete(List<ChatMessage> messages);

    default CompletionResult completeWithMetadata(
            List<ChatMessage> messages,
            int maxResponseTokens,
            Duration timeout
    ) {
        return new CompletionResult(complete(messages), null, null, null);
    }

    record CompletionResult(
            String content,
            Integer promptTokens,
            Integer completionTokens,
            Long providerLatencyMillis
    ) {
    }

    record ChatMessage(Role role, String content) {
    }

    enum Role {
        SYSTEM,
        USER
    }
}
