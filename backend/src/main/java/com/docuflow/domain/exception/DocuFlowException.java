package com.docuflow.domain.exception;

public abstract class DocuFlowException extends RuntimeException {
    private final String errorCode;

    protected DocuFlowException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    protected DocuFlowException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
