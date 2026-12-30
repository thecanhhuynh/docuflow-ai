package com.docuflow.controller;

import com.docuflow.domain.exception.AccountLockedException;
import com.docuflow.domain.exception.AiInferenceTimeoutException;
import com.docuflow.domain.exception.AiPermanentException;
import com.docuflow.domain.exception.AiTransientException;
import com.docuflow.domain.exception.FileTooLargeException;
import com.docuflow.domain.exception.InvalidDocumentException;
import com.docuflow.domain.exception.JobStateConflictException;
import com.docuflow.domain.exception.ManualRetryLimitExceededException;
import com.docuflow.domain.exception.QuotaExceededException;
import com.docuflow.domain.exception.ResourceNotFoundException;
import com.docuflow.domain.exception.ShareLinkNotFoundException;
import com.docuflow.domain.exception.TooManyConcurrentJobsException;
import com.docuflow.domain.exception.TooManyLoginAttemptsException;
import com.docuflow.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidDocumentException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidDocument(
            InvalidDocumentException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(ManualRetryLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleManualRetryLimitExceeded(
            ManualRetryLimitExceededException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(QuotaExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleQuotaExceed(
            QuotaExceededException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.TOO_MANY_REQUESTS, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(TooManyConcurrentJobsException.class)
    public ResponseEntity<ApiErrorResponse> handleTooManyConcurrentJobs(
            TooManyConcurrentJobsException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.TOO_MANY_REQUESTS, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(TooManyLoginAttemptsException.class)
    public ResponseEntity<ApiErrorResponse> handleTooManyLoginAttempts(
            TooManyLoginAttemptsException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.LOCKED, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccountLocked(
            AccountLockedException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.FORBIDDEN, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(FileTooLargeException.class)
    public ResponseEntity<ApiErrorResponse> handleFileTooLarge(
            FileTooLargeException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.CONTENT_TOO_LARGE, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleMaxUploadSizeExceeded(
            MaxUploadSizeExceededException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE",
                "Uploaded file exceeds the maximum allowed size", request);
    }

    @ExceptionHandler(JobStateConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleJobStateConflict(
            JobStateConflictException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.CONFLICT, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleResourceNotFound(
            ResourceNotFoundException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.NOT_FOUND, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(ShareLinkNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleShareLinkNotFound(
            ShareLinkNotFoundException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.NOT_FOUND, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(AiInferenceTimeoutException.class)
    public ResponseEntity<ApiErrorResponse> handleAiInferenceTimeout(
            AiInferenceTimeoutException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.GATEWAY_TIMEOUT, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(AiTransientException.class)
    public ResponseEntity<ApiErrorResponse> handleAiTransient(
            AiTransientException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.SERVICE_UNAVAILABLE, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(AiPermanentException.class)
    public ResponseEntity<ApiErrorResponse> handleAiPermanent(
            AiPermanentException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.UNPROCESSABLE_CONTENT, ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleBadCredentials(
            BadCredentialsException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", ex.getMessage(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.FORBIDDEN, "FORBIDDEN", ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request
    ) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return buildError(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, request);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegal(
            IllegalStateException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.CONFLICT, "INVALID_STATE", ex.getMessage(), request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(
            IllegalArgumentException ex, HttpServletRequest request
    ) {
        return buildError(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", ex.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGenericException(
            Exception ex, HttpServletRequest request
    ) {
        String message = ex.getMessage();
        return buildError(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", message, request);
    }

    private ResponseEntity<ApiErrorResponse> buildError(
            HttpStatus status, String errorCode, String message, HttpServletRequest request) {
        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(),
                status.value(),
                errorCode,
                message,
                request.getRequestURI()
        );
        return ResponseEntity.status(status).body(body);
    }
}
