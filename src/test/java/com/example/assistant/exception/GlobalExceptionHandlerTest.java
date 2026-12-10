package com.example.assistant.exception;

import com.example.assistant.dto.ApiError;
import org.junit.jupiter.api.Test;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void returnsSanitizedServiceUnavailableForTransientAiFailures() {
        ResponseEntity<ApiError> response = handler.handleTransientAiFailure(
                new TransientAiException("provider details containing secret credentials")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().message())
                .contains("rate limits", "quota limits", "connectivity")
                .doesNotContain("secret credentials");
    }

    @Test
    void returnsSanitizedBadGatewayForNonTransientAiFailures() {
        ResponseEntity<ApiError> response = handler.handleNonTransientAiFailure(
                new NonTransientAiException("provider details containing secret credentials")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody().message())
                .contains("API key", "model availability", "quota")
                .doesNotContain("secret credentials");
    }

    @Test
    void returnsSanitizedServerErrorForDuplicateSystemMessageConfiguration() {
        ResponseEntity<ApiError> response = handler.handleIllegalArgument(
                new IllegalArgumentException("Only one system message is allowed in the prompt")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().message())
                .isEqualTo("The chat service could not prepare the request. Please try again later.");
    }

    @Test
    void doesNotReturnIllegalArgumentDetailsToClients() {
        ResponseEntity<ApiError> response = handler.handleIllegalArgument(
                new IllegalArgumentException("sensitive provider details")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().message()).doesNotContain("sensitive provider details");
    }
}
