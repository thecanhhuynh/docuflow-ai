package com.docuflow.domain.exception;

public class JobStateConflictException extends DocuFlowException {
    public JobStateConflictException(String message) {
        super("JOB_STATE_CONFLICT", message);
    }
}
