package com.docuflow.domain.exception;

public class QuotaExceededException extends DocuFlowException {

    public QuotaExceededException(String message) {
        super("QUOTA_EXCEEDED", message);
    }
}
