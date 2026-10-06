# Subscription System Bugfix Design

## Overview

The application fails to start due to three interconnected issues in the subscription system:

1. **Repository method naming mismatch** - The method `findBySubscriptionIdAndOwner_UserId()` references a non-existent property
2. **Missing database column** - `SubscriptionPlanVersion` entity declares an index on `is_active` column that doesn't exist
3. **Data integrity violation** - Existing null values in `owner_subscriptions.version_id` prevent adding NOT NULL constraints

This design formalizes the systematic fixes required to restore application stability and ensure data consistency.

## Glossary

- **Bug_Condition (C)**: The set of scenarios triggering the startup failure:
  - Method references wrong property name
  - Entity index references non-existent column
  - Database has orphaned records with null version references

- **Property (P)**: The desired state after fixes:
  - All repository methods use correct entity property names
  - Entity definitions match database schema exactly
  - Database records are valid and constraint-compliant

- **Preservation**: All existing functionality for managing subscriptions continues to work:
  - Query methods return correct results
  - Version assignments remain valid
  - Owner subscription relationships intact

- **OwnerSubscription Entity**: Model in `OwnerSubscription.java` representing owner's subscription assignment to a specific plan version
- **SubscriptionPlanVersion Entity**: Model in `SubscriptionPlanVersion.java` representing a specific version of a subscription plan with pricing and features
- **ownerSubscriptionId**: UUID primary key field in `OwnerSubscription` (column: `owner_subscription_id`)
- **versionId**: UUID primary key field in `SubscriptionPlanVersion` (column: `version_id`)
- **version_id (column)**: Foreign key column in `owner_subscriptions` table referencing `subscription_plan_versions.version_id`

## Bug Details

### Bug Condition

The application startup fails during Spring Data JPA proxy generation for `OwnerSubscriptionRepository` and database schema initialization. Three distinct issues trigger cascading failures:

**Issue 1: Repository Method Property Mismatch**
- Method name: `findBySubscriptionIdAndOwner_UserId(UUID subscriptionId, UUID userId)`
- Problem: Spring Data JPA parses method name to find matching entity properties. It searches for properties named `subscriptionId` and `owner.userId` on the `OwnerSubscription` entity.
- Actual entity property: `ownerSubscriptionId` (not `subscriptionId`)
- Result: Spring Data JPA cannot generate the query proxy, throwing property resolution error

**Issue 2: Missing is_active Column in SubscriptionPlanVersion**
- Entity declares index: `idx_plan_versions_active` on columns `["plan_id", "is_active"]`
- Problem: The `SubscriptionPlanVersion` entity does NOT define an `is_active` field/column
- Database schema migration attempts to create index on non-existent column
- Result: Database initialization fails with schema mismatch error

**Issue 3: Orphaned NULL Records in version_id**
- Database currently has `owner_subscriptions` records with `version_id = NULL`
- Problem: Cannot add NOT NULL constraint to column while NULL values exist
- Result: Migration fails when attempting to enforce data integrity
- Root cause: Migration V1_8 assigned subscriptions to owners, but some assignment logic may have failed or skipped certain records

**Formal Specification:**
```
FUNCTION isBugCondition()
  RETURN (repositoryMethodReferencesNonExistentProperty OR
          entityIndexReferencesNonExistentColumn OR
          nullValuesExistInNonNullableColumn)
END FUNCTION
```

### Examples

**Example 1: Repository Method Lookup Failure**
```
Expected call: repository.findByOwnerSubscriptionIdAndOwner_UserId(subscriptionId, userId)
Current code: repository.findBySubscriptionIdAndOwner_UserId(subscriptionId, userId)
Error: Property 'subscriptionId' not found on OwnerSubscription entity
        Expected property name: 'ownerSubscriptionId'
Result: ApplicationContext fails to initialize
```

**Example 2: Database Schema Mismatch**
```
Entity declared index: @Index(name = "idx_plan_versions_active", columnList = "plan_id,is_active")
Entity fields defined: versionId, plan, versionNumber, priceMonthly, priceAnnually, 
                      billingCycle, trialDays, gracePeriodDays, isCurrent, isLocked
Missing field: isActive (no @Column annotation for is_active)
Result: Flyway fails to initialize schema, application startup blocked
```

**Example 3: Data Integrity Violation**
```
Query: SELECT COUNT(*) FROM owner_subscriptions WHERE version_id IS NULL
Result: Returns > 0 (orphaned records exist)
Attempted constraint: ALTER TABLE owner_subscriptions 
                      ADD CONSTRAINT check_version_not_null CHECK (version_id IS NOT NULL)
Error: Cannot add constraint - NULL values already present in column
Result: Migration execution fails, database left in inconsistent state
```

## Expected Behavior

### Preservation Requirements

**Unchanged Behaviors:**
- All existing subscriptions remain valid and assigned correctly
- Query methods return expected results for all owner types (free, trial, paid)
- Version assignment history and audit trails are preserved
- Subscription status transitions continue to work normally
- Feature limits and pricing remain correctly associated with versions
- Active subscription lookups return correct results for authorization checks

**Scope:**
The fixes target only the three identified issues. All other repository queries, service logic, and business functionality should remain completely unaffected. This includes:
- Owner authentication flows using subscription data
- Payment and renewal processing logic
- Feature usage tracking and limits enforcement
- Subscription downgrade/upgrade workflows
- Admin subscription assignment and management

**Data Preservation:**
- All existing `owner_subscriptions` records must be migrated to valid states
- No legitimate subscription records should be deleted
- Audit trails and creation timestamps must be preserved
- Version references must be updated to point to valid versions, not orphaned

## Hypothesized Root Cause

Based on the bug description and code analysis, the most likely causes are:

1. **Repository Method Refactoring Incomplete**: 
   - The `OwnerSubscription` entity was refactored to use `ownerSubscriptionId` as the primary key
   - Repository method name was not updated to match the new property name
   - Spring Data JPA cannot resolve the method signature against current entity structure

2. **Entity Mapping Mismatch**:
   - Index definition in `@Table` annotation references `is_active` column
   - The field `isActive` exists in `OwnerSubscription` but NOT in `SubscriptionPlanVersion`
   - Entity was partially updated to support version status tracking, but implementation incomplete
   - Index configuration was added prematurely before field definition

3. **Migration Execution Gaps**:
   - Migration V1_8 attempted to assign subscriptions to all owners
   - Some edge cases or conditional logic resulted in incomplete assignments
   - Records were created with default/null values instead of valid version references
   - No validation or constraint enforcement during initial data load

4. **Schema vs Entity Synchronization Failure**:
   - Entity annotations don't match actual database requirements
   - Constraint definitions added before field definitions
   - No validation during entity-to-schema mapping generation

## Correctness Properties

Property 1: Repository Method Resolution

_For any_ owner subscription lookup using the repository method with owner subscription ID and user ID as parameters, the fixed repository method SHALL resolve correctly during Spring Data JPA proxy generation AND execute the query without property resolution errors.

**Validates: Requirements 2.1, 2.2**

Property 2: Entity-Schema Consistency

_For any_ application startup where entities are scanned and schema is initialized, the fixed `SubscriptionPlanVersion` entity definition SHALL match the actual database schema exactly, with all declared indexes referencing existing columns ONLY.

**Validates: Requirements 2.3**

Property 3: Data Integrity

_For any_ existing record in the `owner_subscriptions` table, after executing the fix, every record SHALL have a valid, non-null reference to an existing subscription plan version. No orphaned records with null version references SHALL remain.

**Validates: Requirements 2.4, 2.5**

Property 4: Preservation - Subscription Functionality

_For any_ subscription query or operation performed after applying fixes (excluding the data migration step), the behavior SHALL be identical to pre-fix behavior. All subscription lookups, status checks, and version associations SHALL return the same results as before for valid data.

**Validates: Requirements 3.1, 3.2, 3.3**

## Fix Implementation

### Fix 1: Repository Method Naming

**File**: `src/main/java/com/krunity/HostelManagment/repository/OwnerSubscriptionRepository.java`

**Current State**:
```java
Optional<OwnerSubscription> findBySubscriptionIdAndOwner_UserId(UUID subscriptionId, UUID userId);
```

**Root Cause**: Method name references `subscriptionId` parameter, but the actual entity property is `ownerSubscriptionId`.

**Specific Changes**:
1. Rename method from `findBySubscriptionIdAndOwner_UserId` to `findByOwnerSubscriptionIdAndOwner_UserId`
2. Keep method signature identical: `(UUID subscriptionId, UUID userId)` → Spring Data JPA will map `subscriptionId` parameter to `ownerSubscriptionId` property
3. Update all callers throughout the codebase to use the new method name
4. Verify no other methods reference the old incorrect property name

**Expected Result**: 
- Spring Data JPA can successfully resolve method against entity properties
- Query will use `owner_subscription_id` and `owner_id` columns in WHERE clause
- Application startup completes without property resolution errors

---

### Fix 2: Add is_active Field to SubscriptionPlanVersion

**File**: `src/main/java/com/krunity/HostelManagment/model/SubscriptionPlanVersion.java`

**Current State**: Entity has index definition for `is_active` but no corresponding field

**Root Cause**: Incomplete entity update - index was added to support soft-delete functionality, but the field definition was not added.

**Specific Changes**:
1. Add new field to `SubscriptionPlanVersion` entity:
   ```java
   @Column(name = "is_active", nullable = false)
   @Builder.Default
   private Boolean isActive = true;
   ```
2. Place field in logical order (after `isLocked`, before `createdAt`)
3. Add getter/setter (auto-generated by Lombok `@Getter` and `@Setter`)
4. Add to `@Builder` (auto-handled by Lombok `@Builder`)
5. Set default value to `true` for new versions
6. Update Javadoc to document the field purpose

**Expected Result**:
- Entity now matches index definition
- Database schema initialization succeeds
- All existing versions are marked as active by default
- Flyway creates `is_active` column and applies NOT NULL constraint

---

### Fix 3: Data Cleanup Migration

**File**: `src/main/resources/db/migration/V1_9__fix_orphaned_subscriptions.sql` (NEW)

**Root Cause**: Existing null values in `version_id` column block constraint enforcement

**Specific Changes**:

Create new Flyway migration to execute before any constraint changes:

1. **Identify orphaned records**:
   ```sql
   SELECT owner_subscription_id, owner_id FROM owner_subscriptions 
   WHERE version_id IS NULL
   ```

2. **Assign default version to orphaned subscriptions**:
   - For each orphaned record, assign the free plan default version
   - Query identifies the current free plan version
   - Update records to reference that version
   - Log affected records for audit trail

3. **Delete completely invalid subscriptions** (if any):
   - Records where owner_id also doesn't exist
   - Records created malformed from migration V1_8
   - Only delete if absolutely necessary - prefer update

4. **Add constraint enforcement**:
   - After data cleanup, add NOT NULL constraint to `version_id` column
   - Add foreign key constraint validation
   - Create index on version_id if not exists

5. **Create audit trail entries**:
   - Log all data corrections for compliance
   - Record migration action as 'SYSTEM' actor
   - Mark reason as 'Data cleanup - V1_9 migration'

**Migration SQL Approach**:
```sql
-- Step 1: Create default version assignment for orphaned records
WITH free_plan_version AS (
    SELECT pv.version_id
    FROM subscription_plan_versions pv
    JOIN subscription_plans p ON pv.plan_id = p.plan_id
    WHERE p.plan_slug = 'free' AND pv.is_current = true
    LIMIT 1
)
UPDATE owner_subscriptions os
SET version_id = fpv.version_id,
    updated_at = CURRENT_TIMESTAMP
FROM free_plan_version fpv
WHERE os.version_id IS NULL;

-- Step 2: Verify all records now have valid versions
-- Step 3: Log corrections to audit trail
-- Step 4: Add/enforce constraints
```

**Expected Result**:
- All orphaned subscriptions assigned valid version references
- No NULL values remain in `version_id` column
- Database constraint enforcement succeeds
- Data integrity maintained with audit trail

## Testing Strategy

### Validation Approach

The testing strategy employs a three-phase approach:

1. **Exploratory Testing**: Verify the exact nature of each failure on unfixed code
2. **Fix Verification**: Confirm each fix addresses its specific issue
3. **Preservation Testing**: Ensure fixes don't break existing subscription functionality

### Phase 1: Exploratory Bug Condition Checking

**Goal**: Surface exact error messages and confirm root causes before implementing fixes.

**Test Cases**:
1. **Repository Method Resolution Test** (Spring startup)
   - Attempt to start application context
   - Verify Spring Data JPA repository proxy generation
   - Expected failure: Property resolution exception for `subscriptionId`
   - Expected error message contains: "Property 'subscriptionId' not found on OwnerSubscription"

2. **Entity Schema Mismatch Test** (Flyway migration)
   - Run database migrations
   - Expected failure: SQL error creating index on non-existent column
   - Expected error message contains: "column 'is_active' does not exist"

3. **Data Integrity Test** (Constraint enforcement)
   - Query for null version_id values
   - Attempt to add NOT NULL constraint
   - Expected failure: Constraint violation - rows with NULL values exist
   - Expected result: `SELECT COUNT(*) FROM owner_subscriptions WHERE version_id IS NULL` > 0

4. **Cascading Failure Test** (Full startup)
   - Attempt complete application startup
   - All three issues combine to prevent initialization
   - Verify failure order and dependencies

### Phase 2: Fix Verification

**Goal**: Verify each fix resolves its specific issue without side effects.

**Fix 1 Verification**:
- Rename method in repository
- Rebuild project
- Verify Spring Data JPA proxy generation succeeds
- Test: `Optional<OwnerSubscription> result = repository.findByOwnerSubscriptionIdAndOwner_UserId(uuid1, uuid2);`
- Assert: Result is Optional, no proxy generation errors

**Fix 2 Verification**:
- Add `isActive` field to entity
- Rebuild project
- Verify entity annotation processing succeeds
- Test: Application startup proceeds past entity scanning phase
- Assert: Entity class successfully loads with new field

**Fix 3 Verification**:
- Create and run V1_9 migration
- Verify no orphaned records remain: `SELECT COUNT(*) FROM owner_subscriptions WHERE version_id IS NULL` returns 0
- Test: Attempt to add NOT NULL constraint succeeds
- Assert: Constraint added successfully

**Integration Verification**:
- Apply all three fixes
- Start application with fresh database
- Verify complete startup succeeds
- Assert: No errors in startup logs, application fully initialized

### Phase 3: Preservation Testing

**Goal**: Verify all existing subscription functionality continues working correctly.

**Test Cases**:

1. **Owner Subscription Queries Preserved**:
   - Test: `repository.findByOwner_UserId(userId)` returns correct subscription
   - Assert: Query returns non-empty result for owners with subscriptions
   - Preservation: Behavior unchanged vs. original code

2. **Active Subscription Checks Preserved**:
   - Test: `repository.hasActiveSubscription(userId)` returns true/false correctly
   - Assert: Returns true for owners with `isActive=true`, false otherwise
   - Preservation: All status checks function identically

3. **Version Association Preserved**:
   - Test: All migrated subscriptions have valid `version_id` values
   - Assert: Each subscription correctly associated with a plan version
   - Preservation: Version relationships intact

4. **Subscription Status Transitions Preserved**:
   - Test: Update subscription status through service layer
   - Assert: Status changes reflected in queries immediately
   - Preservation: Service logic unaffected by fixes

5. **Feature Usage Tracking Preserved**:
   - Test: Feature usage for owned subscriptions tracked correctly
   - Assert: Usage counts increment properly
   - Preservation: Feature limit enforcement unchanged

6. **Audit Trail Preservation**:
   - Test: Historical subscription changes logged correctly
   - Assert: Audit entries created for migration and subsequent changes
   - Preservation: Compliance and tracking unchanged

### Unit Tests Required

- **RepositoryMethodTest**: Verify method name resolution and query execution
- **EntityMappingTest**: Verify `isActive` field is properly mapped
- **SubscriptionQueryTest**: Verify all repository queries return correct results
- **DataIntegrityTest**: Verify no null version_id values exist after migration
- **VersionAssociationTest**: Verify subscriptions correctly associated with versions

### Property-Based Tests

- **Subscription State Invariant**: For any valid subscription record, `version_id` must be non-null and must reference existing version
- **Query Consistency**: For any owner with subscriptions, repository queries must return consistent results
- **Migration Idempotency**: V1_9 migration should be safe to run multiple times

### Integration Tests

- **Full Application Startup**: Complete startup sequence without errors
- **Subscription Lifecycle**: Create, retrieve, update, and deactivate subscriptions
- **Multi-Plan Scenario**: Test functionality across different plan types (free, trial, paid)
- **Owner Authorization**: Verify subscription data correctly controls access in authentication flow
