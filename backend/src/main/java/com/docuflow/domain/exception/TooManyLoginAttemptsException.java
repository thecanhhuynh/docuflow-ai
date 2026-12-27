package com.docuflow.domain.exception;

public class TooManyLoginAttemptsException extends DocuFlowException {
    public TooManyLoginAttemptsException(String message) {
        super("TOO_MANY_LOGIN_ATTEMPTS", message);
    }
}
