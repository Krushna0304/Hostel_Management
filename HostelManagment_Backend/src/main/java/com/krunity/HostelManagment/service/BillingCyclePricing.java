package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.ValidationException;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** Central source of truth for supported subscription billing cycles and prices. */
public final class BillingCyclePricing {

    public static final String MONTHLY = "MONTHLY";
    public static final String QUARTERLY = "QUARTERLY";
    public static final String ANNUAL = "ANNUAL";

    private BillingCyclePricing() { }

    public static String normalize(String billingCycle) {
        if (billingCycle == null || billingCycle.isBlank()) {
            throw new ValidationException("Billing cycle is required");
        }
        String normalized = billingCycle.trim().toUpperCase(Locale.ROOT);
        if (!List.of(MONTHLY, QUARTERLY, ANNUAL).contains(normalized)) {
            throw new ValidationException("Billing cycle must be MONTHLY, QUARTERLY, or ANNUAL");
        }
        return normalized;
    }

    public static BigDecimal priceFor(SubscriptionPlanVersion version, String billingCycle) {
        String cycle = normalize(billingCycle);
        BigDecimal price = switch (cycle) {
            case MONTHLY -> version.getPriceMonthly();
            case QUARTERLY -> version.getPriceQuarterly();
            case ANNUAL -> version.getPriceAnnually();
            default -> null;
        };
        if (price == null) {
            throw new ValidationException("This plan is not available with " + cycle.toLowerCase(Locale.ROOT) + " billing");
        }
        return price;
    }

    public static boolean isAvailable(SubscriptionPlanVersion version, String billingCycle) {
        try {
            priceFor(version, billingCycle);
            return true;
        } catch (ValidationException exception) {
            return false;
        }
    }

    public static List<String> availableCycles(SubscriptionPlanVersion version) {
        return List.of(MONTHLY, QUARTERLY, ANNUAL).stream()
                .filter(cycle -> isAvailable(version, cycle))
                .toList();
    }

    public static LocalDate nextRenewalDate(LocalDate startDate, String billingCycle) {
        return switch (normalize(billingCycle)) {
            case MONTHLY -> startDate.plusMonths(1);
            case QUARTERLY -> startDate.plusMonths(3);
            case ANNUAL -> startDate.plusYears(1);
            default -> throw new IllegalStateException("Unsupported billing cycle");
        };
    }

    public static LocalDateTime endDate(LocalDateTime startDate, String billingCycle) {
        return nextRenewalDate(startDate.toLocalDate(), billingCycle).atStartOfDay();
    }
}
