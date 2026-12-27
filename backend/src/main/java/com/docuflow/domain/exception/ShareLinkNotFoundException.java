package com.docuflow.domain.exception;

public class ShareLinkNotFoundException extends DocuFlowException {
    public ShareLinkNotFoundException(String message) {
        super("SHARE_LINK_NOT_FOUND", message);
    }
}
