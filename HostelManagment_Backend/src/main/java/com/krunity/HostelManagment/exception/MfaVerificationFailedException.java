package com.krunity.HostelManagment.exception;

public class MfaVerificationFailedException extends RuntimeException {
    public MfaVerificationFailedException(String message) {
        super(message);
    }
}
