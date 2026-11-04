package com.krunity.HostelManagment.exception;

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
}
