package com.dsaviz.exception;

public class EmailAlreadyExistsException extends ConflictException {
    public EmailAlreadyExistsException() {
        super("Registration could not be completed.");
    }
}
