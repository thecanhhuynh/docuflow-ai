package com.docuflow.domain.exception;

public class ResourceNotFoundException extends DocuFlowException{
    public ResourceNotFoundException(String message){
        super("RESOURCE_NOT_FOUND", message);
    }
}
