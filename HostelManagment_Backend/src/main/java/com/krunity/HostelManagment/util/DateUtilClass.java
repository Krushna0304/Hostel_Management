package com.krunity.HostelManagment.util;

import java.time.LocalDateTime;

public class DateUtilClass {
    public static void validateDateRange(LocalDateTime from, LocalDateTime to) {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new IllegalArgumentException("from must be earlier than to");
        }
    }
}
