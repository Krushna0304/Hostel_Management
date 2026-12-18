package com.krunity.HostelManagment.util;

import com.krunity.HostelManagment.exception.BadRequestException;

import java.util.UUID;

public class UtilClass {

    public static UUID parseUuid(String value, String fieldName) {

        if (value == null || value.isBlank()) {
            throw new BadRequestException(fieldName + " is required");
        }

        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(
                    "Invalid " + fieldName
            );
        }
    }
}
