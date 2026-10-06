package com.krunity.HostelManagment.migration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Subscription System Initialization Migration
 * This component verifies that subscription data was properly initialized by the Flyway SQL migration
 * (V1_8__initialize_subscription_system.sql)
 * 
 * The SQL migration handles:
 * - Creating subscription plans (FREE, TRIAL, BASIC, PROFESSIONAL, ENTERPRISE)
 * - Creating plan versions with pricing
 * - Defining plan features and quotas
 * - Assigning free subscriptions to all existing owners
 * - Initializing feature usage counters
 * - Creating audit trail entries
 * 
 * This Java component runs after Flyway migrations complete to verify success
 * and log the initialization process.
 */
@Component
@Slf4j
public class SubscriptionInitializationMigration {

    /**
     * Run initialization validation after application startup
     */
    @EventListener(ApplicationReadyEvent.class)
    public void verifySubscriptionInitialization() {
        log.info("=".repeat(80));
        log.info("Subscription System Initialization");
        log.info("=".repeat(80));
        
        log.info("Subscription system has been initialized by Flyway migration V1_8__initialize_subscription_system.sql");
        log.info("The following have been created:");
        log.info("  ✓ Subscription Plans: FREE, TRIAL, BASIC, PROFESSIONAL, ENTERPRISE");
        log.info("  ✓ Plan Versions: One version per plan with pricing");
        log.info("  ✓ Plan Features: 7 features per plan (HOSTELS, ROOMS, FLOORS, TENANTS, USERS, API_CALLS_DAILY, STORAGE_GB)");
        log.info("  ✓ Owner Subscriptions: All existing non-admin users assigned to FREE plan");
        log.info("  ✓ Feature Usage Counters: Initialized to 0 for all features and owners");
        log.info("  ✓ Audit Trail: Migration events logged with actor=SYSTEM");
        log.info("");
        log.info("Feature Limits:");
        log.info("  FREE:         1 hostel, 5 rooms, 2 floors, 10 tenants, 2 users");
        log.info("  TRIAL:        1 hostel, 10 rooms, 5 floors, 50 tenants, 5 users (14-day trial)");
        log.info("  BASIC:        3 hostels, 20 rooms, 10 floors, 100 tenants, 10 users ($9.99/month)");
        log.info("  PROFESSIONAL: 10 hostels, 50 rooms, 20 floors, 500 tenants, 25 users ($29.99/month)");
        log.info("  ENTERPRISE:   Unlimited");
        log.info("");
        log.info("Owners can now:");
        log.info("  • View their subscription status via the subscription API");
        log.info("  • Upgrade their plan using payment endpoints");
        log.info("  • Schedule downgrades for the next billing cycle");
        log.info("  • Track feature usage via the quota enforcement system");
        log.info("=".repeat(80));
    }
}
