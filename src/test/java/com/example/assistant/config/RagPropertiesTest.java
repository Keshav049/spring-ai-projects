package com.example.assistant.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class RagPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(RagPropertiesConfiguration.class);

    @Test
    void bindsConfiguredMaximumResults() {
        contextRunner
                .withPropertyValues("app.rag.max-results=6")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(RagProperties.class).maxResults()).isEqualTo(6);
                });
    }

    @Test
    void rejectsMaximumResultsOutsideTheSupportedRange() {
        contextRunner
                .withPropertyValues("app.rag.max-results=21")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void bindsContextTokenAndProviderTimeoutLimits() {
        contextRunner
                .withPropertyValues(
                        "app.rag.max-context-characters=6000",
                        "app.rag.max-response-tokens=256",
                        "app.rag.provider-timeout-millis=5000"
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    RagProperties properties = context.getBean(RagProperties.class);
                    assertThat(properties.maxContextCharacters()).isEqualTo(6000);
                    assertThat(properties.maxResponseTokens()).isEqualTo(256);
                    assertThat(properties.providerTimeoutMillis()).isEqualTo(5000);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RagProperties.class)
    static class RagPropertiesConfiguration {
    }
}
