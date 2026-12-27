package com.docuflow.domain.exception;

public class ManualRetryLimitExceededException extends DocuFlowException {
    public ManualRetryLimitExceededException(String message) {
        super("MANUAL_RETRY_LIMIT_EXCEEDED", message);
    }
}
