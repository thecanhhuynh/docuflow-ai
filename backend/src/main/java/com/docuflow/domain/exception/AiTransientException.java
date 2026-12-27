package com.docuflow.domain.exception;

public class AiTransientException extends DocuFlowException {
    public AiTransientException(String message) {
        super("AI_TRANSIENT_ERROR", message);
    }

    public AiTransientException(String message, Throwable cause) {
        super("AI_TRANSIENT_ERROR", message, cause);
    }

    protected AiTransientException(String errorCode, String message) {
        super(errorCode, message);
    }

    protected AiTransientException(String errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
