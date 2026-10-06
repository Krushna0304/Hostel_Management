package com.krunity.HostelManagment.exception;

import java.util.Collections;
import java.util.Map;

public class ValidationException extends RuntimeException {

    private final Map<String, String> errors;

    public ValidationException(Map<String, String> errors) {
        super("Validation failed");
        this.errors = errors;
    }

    public ValidationException(String message) {
        super(message);
        this.errors = Collections.emptyMap();
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}