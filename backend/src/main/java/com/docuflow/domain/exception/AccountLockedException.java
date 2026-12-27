package com.docuflow.domain.exception;

public class AccountLockedException extends DocuFlowException {
    public AccountLockedException(String message) {
        super("ACCOUNT_LOCKED", message);
    }
}
