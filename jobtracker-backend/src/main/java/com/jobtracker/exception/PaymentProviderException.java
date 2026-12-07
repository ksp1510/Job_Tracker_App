package com.jobtracker.exception;

/** The payment provider failed or rejected our request (not the customer's fault). */
public class PaymentProviderException extends RuntimeException {
    public PaymentProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
