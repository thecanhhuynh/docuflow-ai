package com.docuflow.domain.exception;

public class AiPermanentException extends DocuFlowException {
    public AiPermanentException(String message) {
        super("AI_PERMANENT_ERROR", message);
    }

    public AiPermanentException(String message, Throwable cause) {
        super("AI_PERMANENT_ERROR", message, cause);
    }
}
