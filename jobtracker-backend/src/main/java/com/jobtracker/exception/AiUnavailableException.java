package com.jobtracker.exception;

/** The AI provider isn't configured or didn't answer usefully (HTTP 503). */
public class AiUnavailableException extends RuntimeException {
    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
