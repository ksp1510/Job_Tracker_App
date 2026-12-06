package com.jobtracker.exception;

/** The user has used their AI allowance for now (HTTP 429). */
public class AiLimitExceededException extends RuntimeException {
    public AiLimitExceededException(String message) {
        super(message);
    }
}
