package com.krunity.HostelManagment.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation to enforce subscription quota limits on methods
 * Used with QuotaEnforcementAspect to check limits before resource creation
 * 
 * Example usage:
 * @QuotaLimit("hostels")
 * public Hostel createHostel(CreateHostelRequest request) { ... }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface QuotaLimit {
    /**
     * Feature code to check quota for (e.g., "hostels", "users", "rooms")
     */
    String value();

    /**
     * Amount to consume from quota (default 1)
     */
    long amount() default 1L;
}
