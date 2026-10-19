package com.krunity.HostelManagment.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Spring Data projection for revenue-trend native queries.
 * Each getter maps to a column alias in the SQL.
 */
public interface RevenueTrendProjection {

    /** The start of the time bucket (day / week-start / month-start) in Asia/Kolkata. */
    LocalDate getPeriodStart();

    /** Sum of amount for COMPLETED payments in this bucket. */
    BigDecimal getGross();

    /** Sum of amount for REFUNDED payments in this bucket. */
    BigDecimal getRefunds();

    /** Count of COMPLETED payments in this bucket. */
    Long getTxCount();
}
