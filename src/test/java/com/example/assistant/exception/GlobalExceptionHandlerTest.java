package com.example.assistant.exception;

import com.example.assistant.dto.ApiError;
import com.example.assistant.ai.AiCompletionTimeoutException;
import com.example.assistant.service.DocumentNotFoundException;
import com.example.assistant.source.embedding.SemanticRetrievalUnavailableException;
import com.example.assistant.source.embedding.EmbeddingProviderException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/chat");

    @Test
    void returnsSanitizedServiceUnavailableForTransientAiFailures() {
        ResponseEntity<ApiError> response = handler.handleTransientAiFailure(
                new TransientAiException("provider details containing secret credentials"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().errorCode()).isEqualTo("AI_PROVIDER_UNAVAILABLE");
        assertThat(response.getBody().path()).isEqualTo("/api/chat");
        assertThat(response.getBody().message())
                .contains("rate limits", "quota limits", "connectivity")
                .doesNotContain("secret credentials");
    }

    @Test
    void returnsSanitizedBadGatewayForNonTransientAiFailures() {
        ResponseEntity<ApiError> response = handler.handleNonTransientAiFailure(
                new NonTransientAiException("provider details containing secret credentials"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody().errorCode()).isEqualTo("AI_PROVIDER_REJECTED_REQUEST");
        assertThat(response.getBody().message())
                .contains("API key", "model availability", "quota")
                .doesNotContain("secret credentials");
    }

    @Test
    void mapsInvalidArgumentsToSafeBadRequest() {
        ResponseEntity<ApiError> response = handler.handleIllegalArgument(
                new IllegalArgumentException("sensitive provider details"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().errorCode()).isEqualTo("INVALID_REQUEST");
        assertThat(response.getBody().message()).doesNotContain("sensitive provider details");
    }

    @Test
    void mapsDuplicateResourcesToConflictWithoutExposingExceptionText() {
        ResponseEntity<ApiError> response = handler.handleDuplicateResource(
                new DuplicateResourceException("private duplicate details"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().errorCode()).isEqualTo("DUPLICATE_RESOURCE");
        assertThat(response.getBody().message()).doesNotContain("private duplicate details");
        assertThat(response.getBody().path()).isEqualTo("/api/chat");
    }

    @Test
    void mapsPersistenceFailuresToSanitizedServiceUnavailable() {
        ResponseEntity<ApiError> response = handler.handlePersistenceUnavailable(
                new PersistenceUnavailableException("database failure with SQL details",
                        new IllegalStateException("private database detail")), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().errorCode()).isEqualTo("PERSISTENCE_UNAVAILABLE");
        assertThat(response.getBody().message()).doesNotContain("database", "SQL", "private");
    }

    @Test
    void mapsDisabledSemanticRetrievalToSanitizedServiceUnavailable() {
        ResponseEntity<ApiError> response = handler.handleSemanticRetrievalUnavailable(
                new SemanticRetrievalUnavailableException("private provider details"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().errorCode()).isEqualTo("SEMANTIC_RETRIEVAL_UNAVAILABLE");
        assertThat(response.getBody().message()).doesNotContain("private provider details");
    }

    @Test
    void mapsEmbeddingProviderFailuresToGenericServiceUnavailable() {
        ResponseEntity<ApiError> response = handler.handleEmbeddingProviderFailure(
                new EmbeddingProviderException(
                        EmbeddingProviderException.FailureType.AUTHENTICATION,
                        new IllegalStateException("private credential and provider response")
                ),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().errorCode()).isEqualTo("EMBEDDING_PROVIDER_UNAVAILABLE");
        assertThat(response.getBody().message())
                .doesNotContain("private", "credential", "provider response");
    }

    @Test
    void mapsNotFoundWithoutEchoingTheResourceIdentifier() {
        ResponseEntity<ApiError> response = handler.handleDocumentNotFound(
                new DocumentNotFoundException("private-id"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().errorCode()).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(response.getBody().message()).doesNotContain("private-id");
    }

    @Test
    void mapsUnexpectedErrorsWithoutReturningInternalDetails() {
        ResponseEntity<ApiError> response = handler.handleUnexpected(
                new IllegalStateException("private SQL and credential details"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().errorCode()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().message())
                .doesNotContain("private", "SQL", "credential");
    }

    @Test
    void mapsAiTimeoutToGatewayTimeout() {
        ResponseEntity<ApiError> response = handler.handleAiCompletionTimeout(
                new AiCompletionTimeoutException(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
        assertThat(response.getBody().errorCode()).isEqualTo("AI_PROVIDER_TIMEOUT");
        assertThat(response.getBody().message()).contains("time limit");
    }
}
