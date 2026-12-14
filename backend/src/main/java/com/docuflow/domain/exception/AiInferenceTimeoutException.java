package com.docuflow.domain.exception;

public class AiInferenceTimeoutException extends DocuFlowException {
    public AiInferenceTimeoutException(String message) {
        super("AI_INFERENCE_TIMEOUT", message);
    }

    public AiInferenceTimeoutException(String message, Throwable cause) {
        super("AI_INFERENCE_TIMEOUT", message, cause);
    }
}
