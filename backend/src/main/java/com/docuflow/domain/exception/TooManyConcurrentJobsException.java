package com.docuflow.domain.exception;

public class TooManyConcurrentJobsException extends DocuFlowException {
    public TooManyConcurrentJobsException(String message) {
        super("TOO_MANY_CONCURRENT_JOBS", message);
    }
}
