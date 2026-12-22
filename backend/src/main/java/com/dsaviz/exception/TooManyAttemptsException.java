package com.dsaviz.exception;

public class TooManyAttemptsException extends InvalidOtpException {
    public TooManyAttemptsException() {
        super("That code is not valid. Too many attempts - request a new code.");
    }
}
