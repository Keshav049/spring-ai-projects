package com.example.assistant.ai.gemini;

import com.example.assistant.ai.ChatCompletionService.ChatMessage;
import com.example.assistant.ai.ChatCompletionService.Role;
import com.example.assistant.ai.AiCompletionTimeoutException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GeminiChatCompletionServiceTest {

    @Test
    void mapsApplicationMessagesToSpringAiAndTrimsTheReply() {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        ChatResponse chatResponse = chatResponse("  A safe response.  ");
        when(chatClient.prompt()).thenReturn(request);
        when(request.messages(ArgumentMatchers.<List<Message>>any())).thenReturn(request);
        when(request.call()).thenReturn(response);
        when(response.chatResponse()).thenReturn(chatResponse);

        GeminiChatCompletionService service = new GeminiChatCompletionService(chatClient, new SimpleMeterRegistry());

        assertThat(service.complete(List.of(
                new ChatMessage(Role.SYSTEM, "Be concise."),
                new ChatMessage(Role.USER, "Hello")
        ))).isEqualTo("A safe response.");
        verify(request).messages(List.of(
                new SystemMessage("Be concise."),
                new UserMessage("Hello")
        ));
    }

    @Test
    void rejectsAnEmptyProviderResponse() {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        ChatResponse chatResponse = chatResponse(" ");
        when(chatClient.prompt()).thenReturn(request);
        when(request.messages(ArgumentMatchers.<List<Message>>any())).thenReturn(request);
        when(request.call()).thenReturn(response);
        when(response.chatResponse()).thenReturn(chatResponse);

        GeminiChatCompletionService service = new GeminiChatCompletionService(chatClient, new SimpleMeterRegistry());

        assertThatThrownBy(() -> service.complete(List.of(new ChatMessage(Role.USER, "Hello"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The model returned an empty response");
    }

    @Test
    void appliesTokenLimitAndCapturesProviderUsageAndLatency() {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        ChatResponse chatResponse = mock(ChatResponse.class);
        Generation generation = generation("Grounded answer.");
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .usage(new DefaultUsage(20, 7))
                .build();
        when(chatClient.prompt()).thenReturn(request);
        when(request.messages(ArgumentMatchers.<List<Message>>any())).thenReturn(request);
        when(request.options(ArgumentMatchers.<GoogleGenAiChatOptions>any())).thenReturn(request);
        when(request.call()).thenReturn(response);
        when(response.chatResponse()).thenReturn(chatResponse);
        when(chatResponse.getResult()).thenReturn(generation);
        when(chatResponse.getMetadata()).thenReturn(metadata);
        SimpleMeterRegistry metrics = new SimpleMeterRegistry();
        GeminiChatCompletionService service = new GeminiChatCompletionService(chatClient, metrics);

        var result = service.completeWithMetadata(
                List.of(new ChatMessage(Role.USER, "Question")), 123, Duration.ofSeconds(2)
        );

        assertThat(result.content()).isEqualTo("Grounded answer.");
        assertThat(result.promptTokens()).isEqualTo(20);
        assertThat(result.completionTokens()).isEqualTo(7);
        assertThat(result.providerLatencyMillis()).isNotNull();
        assertThat(metrics.get("civicdesk.ai.provider.latency")
                .tag("provider", "google-genai").timer().count()).isEqualTo(1);
        assertThat(metrics.get("civicdesk.ai.tokens").tag("type", "prompt").counter().count())
                .isEqualTo(20);
        assertThat(metrics.get("civicdesk.ai.tokens").tag("type", "completion").counter().count())
                .isEqualTo(7);
        ArgumentCaptor<GoogleGenAiChatOptions> options =
                ArgumentCaptor.forClass(GoogleGenAiChatOptions.class);
        verify(request).options(options.capture());
        assertThat(options.getValue().getMaxOutputTokens()).isEqualTo(123);
        service.stopProviderExecutor();
    }

    @Test
    void cancelsProviderWaitWhenConfiguredTimeoutExpires() throws Exception {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        CountDownLatch started = new CountDownLatch(1);
        when(chatClient.prompt()).thenReturn(request);
        when(request.messages(ArgumentMatchers.<List<Message>>any())).thenReturn(request);
        when(request.options(any())).thenReturn(request);
        when(request.call()).thenAnswer(invocation -> {
            started.countDown();
            new CountDownLatch(1).await();
            return response;
        });
        SimpleMeterRegistry metrics = new SimpleMeterRegistry();
        GeminiChatCompletionService service = new GeminiChatCompletionService(chatClient, metrics);

        try {
            assertThatThrownBy(() -> service.completeWithMetadata(
                    List.of(new ChatMessage(Role.USER, "Question")), 64, Duration.ofMillis(30)
            )).isInstanceOf(AiCompletionTimeoutException.class);
            assertThat(started.await(1, TimeUnit.SECONDS)).isTrue();
            assertThat(metrics.counter("civicdesk.ai.provider.failures", "provider", "google-genai")
                    .count()).isEqualTo(1);
        } finally {
            service.stopProviderExecutor();
        }
    }

    private static ChatResponse chatResponse(String text) {
        ChatResponse chatResponse = mock(ChatResponse.class);
        Generation result = generation(text);
        when(chatResponse.getResult()).thenReturn(result);
        return chatResponse;
    }

    private static Generation generation(String text) {
        Generation generation = mock(Generation.class);
        org.springframework.ai.chat.messages.AssistantMessage output =
                mock(org.springframework.ai.chat.messages.AssistantMessage.class);
        when(generation.getOutput()).thenReturn(output);
        when(output.getText()).thenReturn(text);
        return generation;
    }
}
