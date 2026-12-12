package com.example.assistant;

import com.example.assistant.config.RagProperties;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class SpringAiAssistantApplicationTest {

    @Autowired
    private ChatClient chatClient;

    @Autowired
    private RagProperties ragProperties;

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void startsWithTestGeminiCredentialsWithoutCallingTheProvider() {
        assertThat(chatClient).isNotNull();
        assertThat(ragProperties.maxResults()).isEqualTo(4);
        assertThat(flyway.info().applied()).hasSize(3);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge_documents", Long.class
        )).isGreaterThanOrEqualTo(3L);
    }
}
