# Bugfix Requirements Document

## Introduction

The application fails to start due to a combination of Hibernate DDL validation errors and Spring Data JPA repository method naming issues. The primary issues are:
1. A repository method uses incorrect property names (`subscriptionId` instead of `ownerSubscriptionId`)
2. The `SubscriptionPlanVersion` entity is missing the `is_active` column that is referenced in index definitions
3. The `owner_subscriptions` table has existing null values in the `version_id` column, blocking the NOT NULL constraint addition during DDL execution

These errors prevent the application from initializing the Spring context and connecting to the database.

## Bug Analysis

### Current Behavior (Defect)

1.1 WHEN the application starts and Spring Data JPA attempts to create a repository proxy for `OwnerSubscriptionRepository` THEN the framework throws an error because the method `findBySubscriptionIdAndOwner_UserId()` references a property `subscriptionId` that does not exist in the `OwnerSubscription` entity

1.2 WHEN Hibernate attempts to execute DDL for the `subscription_plan_versions` table THEN it fails to create the index `idx_plan_versions_active` because the index definition references column `is_active` which is not defined as a field in the `SubscriptionPlanVersion` entity

1.3 WHEN Hibernate attempts to add a NOT NULL constraint to the `version_id` column in the `owner_subscriptions` table THEN the operation fails because existing rows contain null values in that column

1.4 WHEN Hibernate attempts to create the index `idx_owner_subscription_version` THEN it fails because the validation occurs after the constraint addition failure, leaving the schema in an inconsistent state

### Expected Behavior (Correct)

2.1 WHEN the application starts and Spring Data JPA creates a repository proxy for `OwnerSubscriptionRepository` THEN the framework successfully resolves all property names because the method uses the correct property `ownerSubscriptionId` that exists in the `OwnerSubscription` entity

2.2 WHEN Hibernate attempts to execute DDL for the `subscription_plan_versions` table THEN it successfully creates the index `idx_plan_versions_active` because the `SubscriptionPlanVersion` entity defines the `is_active` column as a persistent field

2.3 WHEN Hibernate attempts to add a NOT NULL constraint to the `version_id` column in the `owner_subscriptions` table THEN the operation succeeds because all existing rows have been cleaned up to contain valid values

2.4 WHEN Hibernate attempts to create the index `idx_owner_subscription_version` THEN the operation succeeds because the `version_id` column is now properly constrained

### Unchanged Behavior (Regression Prevention)

3.1 WHEN a developer calls the corrected repository method with a valid `ownerSubscriptionId` and `userId` THEN the system SHALL CONTINUE TO return the matching `OwnerSubscription` or empty optional with the same semantics as before

3.2 WHEN the application queries `SubscriptionPlanVersion` records for active plans THEN the system SHALL CONTINUE TO return correct results without affecting existing subscription data

3.3 WHEN existing `OwnerSubscription` records are retrieved that have the same `version_id` THEN the system SHALL CONTINUE TO function identically with the version relationship intact

3.4 WHEN other repository methods in `OwnerSubscriptionRepository` are called THEN the system SHALL CONTINUE TO function as designed without behavioral changes
