package com.docuflow.domain.exception;

public class FileTooLargeException extends DocuFlowException {
    public FileTooLargeException(String message) {
        super("FILE_TOO_LARGE", message);
    }
}
