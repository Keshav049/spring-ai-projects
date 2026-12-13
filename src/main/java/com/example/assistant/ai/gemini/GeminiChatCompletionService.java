package com.example.assistant.ai.gemini;

import com.example.assistant.ai.ChatCompletionService;
import com.example.assistant.ai.AiCompletionTimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.chat.metadata.Usage;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Counter;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class GeminiChatCompletionService implements ChatCompletionService {

    private static final Logger logger = LoggerFactory.getLogger(GeminiChatCompletionService.class);

    private final ChatClient chatClient;
    private final MeterRegistry meterRegistry;
    private final ExecutorService providerExecutor = Executors.newVirtualThreadPerTaskExecutor();

    public GeminiChatCompletionService(ChatClient chatClient, MeterRegistry meterRegistry) {
        this.chatClient = chatClient;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public String complete(List<ChatMessage> messages) {
        return execute(messages, null);
    }

    @Override
    public CompletionResult completeWithMetadata(
            List<ChatMessage> messages,
            int maxResponseTokens,
            Duration timeout
    ) {
        long startNanos = System.nanoTime();
        Future<ChatResponse> call = providerExecutor.submit(
                () -> executeProviderCall(messages, maxResponseTokens)
        );
        try {
            ChatResponse response = call.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            long latencyMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            Usage usage = response.getMetadata() == null ? null : response.getMetadata().getUsage();
            recordTokenUsage(usage);
            String content = response.getResult() == null ? null : response.getResult().getOutput().getText();
            if (content == null || content.isBlank()) {
                throw new IllegalStateException("The model returned an empty response");
            }
            return new CompletionResult(
                    content.trim(),
                    usage == null ? null : usage.getPromptTokens(),
                    usage == null ? null : usage.getCompletionTokens(),
                    latencyMillis
            );
        } catch (TimeoutException exception) {
            call.cancel(true);
            recordProviderFailure();
            throw new AiCompletionTimeoutException();
        } catch (InterruptedException exception) {
            call.cancel(true);
            Thread.currentThread().interrupt();
            recordProviderFailure();
            throw new IllegalStateException("The AI completion was interrupted", exception);
        } catch (ExecutionException exception) {
            recordProviderFailure();
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("The AI provider call failed", cause);
        } catch (RuntimeException exception) {
            recordProviderFailure();
            throw exception;
        } finally {
            providerLatencyTimer().record(Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }

    private void recordProviderFailure() {
        meterRegistry.counter("civicdesk.ai.provider.failures", "provider", "google-genai")
                .increment();
    }

    private void recordTokenUsage(Usage usage) {
        if (usage == null) {
            return;
        }
        if (usage.getPromptTokens() != null && usage.getPromptTokens() > 0) {
            meterRegistry.counter("civicdesk.ai.tokens", "type", "prompt")
                    .increment(usage.getPromptTokens());
        }
        if (usage.getCompletionTokens() != null && usage.getCompletionTokens() > 0) {
            meterRegistry.counter("civicdesk.ai.tokens", "type", "completion")
                    .increment(usage.getCompletionTokens());
        }
    }

    private Timer providerLatencyTimer() {
        return Timer.builder("civicdesk.ai.provider.latency")
                .description("Gemini response latency for evidence-grounded CivicDesk answers")
                .tag("provider", "google-genai")
                .register(meterRegistry);
    }

    private String execute(List<ChatMessage> messages, Integer maxResponseTokens) {
        ChatResponse response = executeProviderCall(messages, maxResponseTokens);
        String reply = response.getResult().getOutput().getText();
        if (reply == null || reply.isBlank()) {
            throw new IllegalStateException("The model returned an empty response");
        }
        return reply.trim();
    }

    private ChatResponse executeProviderCall(List<ChatMessage> messages, Integer maxResponseTokens) {
        List<Message> providerMessages = messages.stream()
                .map(message -> switch (message.role()) {
                    case SYSTEM -> (Message) new SystemMessage(message.content());
                    case USER -> new UserMessage(message.content());
                })
                .toList();

        try {
            ChatClient.ChatClientRequestSpec request = chatClient.prompt().messages(providerMessages);
            if (maxResponseTokens != null) {
                request.options(GoogleGenAiChatOptions.builder()
                        .maxOutputTokens(maxResponseTokens)
                        .build());
            }
            return request.call().chatResponse();
        } catch (RuntimeException exception) {
            logger.warn("Gemini completion failed (messageCount={}, exceptionType={})",
                    messages.size(), exception.getClass().getSimpleName());
            throw exception;
        }
    }

    @PreDestroy
    void stopProviderExecutor() {
        providerExecutor.shutdownNow();
    }
}
