package com.krunity.HostelManagment.exception;

import org.springframework.security.access.AccessDeniedException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    @Test
    void stringValidationExceptionIncludesMessageInResponse() {
        var response = new GlobalExceptionHandler()
                .handleCustomValidationException(new ValidationException("Transition type must be UPGRADE or DOWNGRADE"));

        assertEquals(400, response.getStatusCode().value());
        assertEquals("Transition type must be UPGRADE or DOWNGRADE", response.getBody().get("message"));
    }

    @Test
    void accessDeniedExceptionReturnsForbiddenResponse() {
        var response = new GlobalExceptionHandler()
                .handleAccessDenied(new AccessDeniedException("You are not authorized to pay this installment"));

        assertEquals(403, response.getStatusCode().value());
        assertEquals("You are not authorized to pay this installment", response.getBody().get("message"));
    }
}
