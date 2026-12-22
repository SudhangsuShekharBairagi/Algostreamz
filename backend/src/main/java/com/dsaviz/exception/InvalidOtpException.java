package com.dsaviz.exception;

public class InvalidOtpException extends BadRequestException {
    public InvalidOtpException(String message) {
        super(message);
    }
}
