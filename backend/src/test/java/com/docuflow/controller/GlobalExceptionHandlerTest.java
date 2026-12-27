package com.docuflow.controller;

import com.docuflow.domain.exception.AccountLockedException;
import com.docuflow.domain.exception.AiInferenceTimeoutException;
import com.docuflow.domain.exception.AiPermanentException;
import com.docuflow.domain.exception.AiTransientException;
import com.docuflow.domain.exception.FileTooLargeException;
import com.docuflow.domain.exception.JobStateConflictException;
import com.docuflow.domain.exception.ManualRetryLimitExceededException;
import com.docuflow.domain.exception.ShareLinkNotFoundException;
import com.docuflow.domain.exception.TooManyConcurrentJobsException;
import com.docuflow.domain.exception.TooManyLoginAttemptsException;
import com.docuflow.dto.ApiErrorResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest("POST", "/api/test");
    }

    @Test
    void aiInferenceTimeoutException_ShouldBeSubclassOfAiTransientException() {
        AiInferenceTimeoutException ex = new AiInferenceTimeoutException("Timed out");
        assertInstanceOf(AiTransientException.class, ex);
        assertEquals("AI_INFERENCE_TIMEOUT", ex.getErrorCode());

        ResponseEntity<ApiErrorResponse> res = handler.handleAiInferenceTimeout(ex, request);
        assertEquals(504, res.getStatusCode().value());
        assertEquals("AI_INFERENCE_TIMEOUT", res.getBody().error());
    }

    @Test
    void handleNewCoreV2Exceptions_ShouldReturnExpectedStatusesAndCodes() {
        ResponseEntity<ApiErrorResponse> locked = handler.handleAccountLocked(
                new AccountLockedException("Account locked by admin"), request);
        assertEquals(403, locked.getStatusCode().value());
        assertEquals("ACCOUNT_LOCKED", locked.getBody().error());

        ResponseEntity<ApiErrorResponse> bruteForce = handler.handleTooManyLoginAttempts(
                new TooManyLoginAttemptsException("Too many attempts"), request);
        assertEquals(423, bruteForce.getStatusCode().value());
        assertEquals("TOO_MANY_LOGIN_ATTEMPTS", bruteForce.getBody().error());

        ResponseEntity<ApiErrorResponse> concurrent = handler.handleTooManyConcurrentJobs(
                new TooManyConcurrentJobsException("Too many active jobs"), request);
        assertEquals(429, concurrent.getStatusCode().value());
        assertEquals("TOO_MANY_CONCURRENT_JOBS", concurrent.getBody().error());

        ResponseEntity<ApiErrorResponse> fileLarge = handler.handleFileTooLarge(
                new FileTooLargeException("Exceeds 2MB"), request);
        assertEquals(413, fileLarge.getStatusCode().value());
        assertEquals("FILE_TOO_LARGE", fileLarge.getBody().error());

        ResponseEntity<ApiErrorResponse> maxUpload = handler.handleMaxUploadSizeExceeded(
                new MaxUploadSizeExceededException(2_000_000L), request);
        assertEquals(413, maxUpload.getStatusCode().value());
        assertEquals("FILE_TOO_LARGE", maxUpload.getBody().error());

        ResponseEntity<ApiErrorResponse> conflict = handler.handleJobStateConflict(
                new JobStateConflictException("Job already running"), request);
        assertEquals(409, conflict.getStatusCode().value());
        assertEquals("JOB_STATE_CONFLICT", conflict.getBody().error());

        ResponseEntity<ApiErrorResponse> manualRetry = handler.handleManualRetryLimitExceeded(
                new ManualRetryLimitExceededException("Max 2 manual retries"), request);
        assertEquals(400, manualRetry.getStatusCode().value());
        assertEquals("MANUAL_RETRY_LIMIT_EXCEEDED", manualRetry.getBody().error());

        ResponseEntity<ApiErrorResponse> shareNotFound = handler.handleShareLinkNotFound(
                new ShareLinkNotFoundException("Invalid share token"), request);
        assertEquals(404, shareNotFound.getStatusCode().value());
        assertEquals("SHARE_LINK_NOT_FOUND", shareNotFound.getBody().error());

        ResponseEntity<ApiErrorResponse> aiTransient = handler.handleAiTransient(
                new AiTransientException("Gemini 429"), request);
        assertEquals(503, aiTransient.getStatusCode().value());
        assertEquals("AI_TRANSIENT_ERROR", aiTransient.getBody().error());

        ResponseEntity<ApiErrorResponse> aiPermanent = handler.handleAiPermanent(
                new AiPermanentException("Content blocked by safety filter"), request);
        assertEquals(422, aiPermanent.getStatusCode().value());
        assertEquals("AI_PERMANENT_ERROR", aiPermanent.getBody().error());
    }
}
