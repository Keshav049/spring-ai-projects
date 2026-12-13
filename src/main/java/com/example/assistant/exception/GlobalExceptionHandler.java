package com.example.assistant.exception;

import com.example.assistant.dto.ApiError;
import com.example.assistant.feedback.FeedbackAnswerNotFoundException;
import com.example.assistant.ai.AiCompletionTimeoutException;
import com.example.assistant.service.DocumentNotFoundException;
import com.example.assistant.source.domain.InvalidSourceTransitionException;
import com.example.assistant.source.domain.SourceNotFoundException;
import com.example.assistant.source.domain.SourceVersionNotFoundException;
import com.example.assistant.source.embedding.EmbeddingProviderException;
import com.example.assistant.source.embedding.SemanticRetrievalUnavailableException;
import com.example.assistant.source.ingestion.IngestionFailureException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleBodyValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        exception.getBindingResult().getGlobalErrors()
                .forEach(error -> errors.putIfAbsent("_global", error.getDefaultMessage()));

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                "Request validation failed",
                errors,
                request
        );
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(
            ConstraintViolationException exception,
            HttpServletRequest request
    ) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation ->
                errors.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                "One or more request parameters are invalid",
                errors,
                request
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "MALFORMED_REQUEST",
                "Request body is missing or contains invalid JSON",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "INVALID_PARAMETER",
                "One or more request parameters have an invalid value",
                Map.of(exception.getName(), "Invalid value"),
                request
        );
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingRequestParameter(
            MissingServletRequestParameterException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "MISSING_PARAMETER",
                "A required request parameter is missing",
                Map.of(exception.getParameterName(), "Required parameter is missing"),
                request
        );
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "UNSUPPORTED_MEDIA_TYPE",
                "The request content type is not supported",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.METHOD_NOT_ALLOWED,
                "METHOD_NOT_ALLOWED",
                "The HTTP method is not supported for this endpoint",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleResourceNotFound(
            NoResourceFoundException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.NOT_FOUND,
                "RESOURCE_NOT_FOUND",
                "The requested resource was not found",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(DocumentNotFoundException.class)
    public ResponseEntity<ApiError> handleDocumentNotFound(
            DocumentNotFoundException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.NOT_FOUND,
                "RESOURCE_NOT_FOUND",
                "The requested document was not found",
                Map.of(),
                request
        );
    }

    @ExceptionHandler({SourceNotFoundException.class, SourceVersionNotFoundException.class})
    public ResponseEntity<ApiError> handleSourceNotFound(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.NOT_FOUND,
                "RESOURCE_NOT_FOUND",
                "The requested source resource was not found",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(FeedbackAnswerNotFoundException.class)
    public ResponseEntity<ApiError> handleFeedbackAnswerNotFound(
            FeedbackAnswerNotFoundException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.NOT_FOUND,
                "FEEDBACK_TARGET_NOT_FOUND",
                "The referenced answer is not available for feedback",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(InvalidSourceTransitionException.class)
    public ResponseEntity<ApiError> handleInvalidSourceTransition(
            InvalidSourceTransitionException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.CONFLICT,
                "INVALID_STATE_TRANSITION",
                "The requested source lifecycle transition is not allowed",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(
            AccessDeniedException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.FORBIDDEN,
                "ACCESS_DENIED",
                "You are not authorized to perform this operation",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiError> handleDuplicateResource(
            DuplicateResourceException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.CONFLICT,
                "DUPLICATE_RESOURCE",
                "A resource with the same identifying information already exists",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(PersistenceUnavailableException.class)
    public ResponseEntity<ApiError> handlePersistenceUnavailable(
            PersistenceUnavailableException exception,
            HttpServletRequest request
    ) {
        logger.error("Persistence operation failed for {} ({})",
                request.getRequestURI(), exception.getClass().getSimpleName());
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "PERSISTENCE_UNAVAILABLE",
                "The requested operation is temporarily unavailable",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(SemanticRetrievalUnavailableException.class)
    public ResponseEntity<ApiError> handleSemanticRetrievalUnavailable(
            SemanticRetrievalUnavailableException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "SEMANTIC_RETRIEVAL_UNAVAILABLE",
                "Semantic retrieval is not configured for this service",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(EmbeddingProviderException.class)
    public ResponseEntity<ApiError> handleEmbeddingProviderFailure(
            EmbeddingProviderException exception,
            HttpServletRequest request
    ) {
        logger.warn("Embedding provider request failed ({})", exception.failureType());
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "EMBEDDING_PROVIDER_UNAVAILABLE",
                "Semantic retrieval is temporarily unavailable",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiError> handleDatabaseFailure(
            DataAccessException exception,
            HttpServletRequest request
    ) {
        logger.error("Database operation failed for {} ({})",
                request.getRequestURI(), exception.getClass().getSimpleName());
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "PERSISTENCE_UNAVAILABLE",
                "The requested operation is temporarily unavailable",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(
            IllegalArgumentException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "INVALID_REQUEST",
                "The request contains an invalid value",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(IngestionFailureException.class)
    public ResponseEntity<ApiError> handleIngestionFailure(
            IngestionFailureException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                exception.status(),
                exception.errorCode(),
                exception.getMessage(),
                Map.of(),
                request
        );
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleUploadTooLarge(
            MaxUploadSizeExceededException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "FILE_TOO_LARGE",
                "The uploaded file exceeds the configured size limit",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(TransientAiException.class)
    public ResponseEntity<ApiError> handleTransientAiFailure(
            TransientAiException exception,
            HttpServletRequest request
    ) {
        logger.warn("Gemini request failed temporarily ({})", exception.getClass().getSimpleName());
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI_PROVIDER_UNAVAILABLE",
                "Gemini is temporarily unavailable. Retry later; rate limits, quota limits, or connectivity may be the cause.",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(AiCompletionTimeoutException.class)
    public ResponseEntity<ApiError> handleAiCompletionTimeout(
            AiCompletionTimeoutException exception,
            HttpServletRequest request
    ) {
        return buildResponse(
                HttpStatus.GATEWAY_TIMEOUT,
                "AI_PROVIDER_TIMEOUT",
                "The AI provider did not respond within the configured time limit",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(NonTransientAiException.class)
    public ResponseEntity<ApiError> handleNonTransientAiFailure(
            NonTransientAiException exception,
            HttpServletRequest request
    ) {
        logger.warn("Gemini rejected a request ({})", exception.getClass().getSimpleName());
        return buildResponse(
                HttpStatus.BAD_GATEWAY,
                "AI_PROVIDER_REJECTED_REQUEST",
                "Gemini rejected the request. Verify the API key, model availability, and quota.",
                Map.of(),
                request
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
        logger.error("Unhandled request failure for {} ({})",
                request.getRequestURI(), exception.getClass().getSimpleName());
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR",
                "An unexpected error occurred while processing the request",
                Map.of(),
                request
        );
    }

    private ResponseEntity<ApiError> buildResponse(
            HttpStatus status,
            String errorCode,
            String message,
            Map<String, String> fieldErrors,
            HttpServletRequest request
    ) {
        ApiError body = new ApiError(
                Instant.now(),
                status.value(),
                errorCode,
                status.getReasonPhrase(),
                message,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(status).body(body);
    }
}
