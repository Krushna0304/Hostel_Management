package com.krunity.HostelManagment.exception;

public class MfaVerificationFailedException extends RuntimeException {
    private final Long retryAfterSeconds;

    public MfaVerificationFailedException(String message) {
        this(message, null);
    }

    public MfaVerificationFailedException(String message, Long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
