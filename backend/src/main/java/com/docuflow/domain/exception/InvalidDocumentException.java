package com.docuflow.domain.exception;

public class InvalidDocumentException extends DocuFlowException {

    public InvalidDocumentException(String message) {
        super("INVALID_DOCUMENT", message);
    }
}
