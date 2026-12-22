package com.dsaviz.exception;

public class OtpExpiredException extends InvalidOtpException {
    public OtpExpiredException() {
        super("That code has expired. Request a new one.");
    }
}
