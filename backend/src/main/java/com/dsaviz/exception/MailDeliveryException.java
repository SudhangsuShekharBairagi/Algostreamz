package com.dsaviz.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an email provider cannot accept an email. Surfaces as 502 so clients can distinguish
 * provider failures from invalid codes.
 */
public class MailDeliveryException extends ApiException {
    public MailDeliveryException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, message, cause);
    }
}
