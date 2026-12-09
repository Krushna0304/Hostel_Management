package com.krunity.HostelManagment.model;

import jakarta.persistence.Column;
import jakarta.persistence.Lob;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NotificationTextMappingTest {
    @Test
    void mapsNotificationTextColumnsAsPostgresTextInsteadOfLargeObjects() throws NoSuchFieldException {
        List<Field> textFields = List.of(
                NotificationTemplate.class.getDeclaredField("body"),
                NotificationTemplate.class.getDeclaredField("allowedVariables"),
                NotificationOutbox.class.getDeclaredField("variablesJson"));

        for (Field field : textFields) {
            assertFalse(field.isAnnotationPresent(Lob.class), field.getName());
            assertEquals("TEXT", field.getAnnotation(Column.class).columnDefinition(), field.getName());
        }
    }
}
