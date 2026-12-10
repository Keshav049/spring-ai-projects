package com.example.assistant;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SpringAiAssistantApplicationTest {

    @Autowired
    private ChatClient chatClient;

    @Test
    void startsWithTestGeminiCredentialsWithoutCallingTheProvider() {
        assertThat(chatClient).isNotNull();
    }
}
