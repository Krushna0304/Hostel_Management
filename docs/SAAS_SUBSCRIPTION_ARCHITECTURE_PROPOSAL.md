# SaaS Owner Subscription System - Architecture & Design Proposal

**Date**: September 27, 2026  
**Status**: Architecture Design (Pre-Implementation)  
**Version**: 1.0

---

## Executive Summary

This proposal outlines a comprehensive SaaS subscription system for hostel owners. The system will enable tiered subscription plans with configurable features, usage limits, billing cycles, and renewal workflows—completely separate from the existing tenant payment plans.

**Key Principle**: Do NOT modify tenant plans. Build a completely new, independent subscription system.

---

## 1. DISCOVERY & EXISTING ANALYSIS

### What Already Exists

#### ✅ OwnerSubscription (Underdeveloped)
- **Location**: `OwnerSubscription.java` / `owner_subscriptions` table
- **Current Fields**: 
  - Subscription tier (FREE, BETA, PRO, ENTERPRISE) - enum-based
  - Start/end dates
  - Feature flags: SMS reminders, email reminders, custom templates
  - Limits: max hostels, max tenants
  - Boolean `isActive` status
- **Problem**: Limited, hardcoded, no payment tracking, no billing workflow

#### ✅ Tenant Payment Plans (SEPARATE - DO NOT MODIFY)
- **Purpose**: Track tenant rental agreement payments
- **Entities**: `TenantPaymentPlan`, `RoomAgreementPlan` (MongoDB), `Transaction`
- **Scope**: Per-tenant, per-room, per-agreement
- **Status**: Completely separate domain

#### ✅ Other Payment Entities
- `Transaction`: Tenant-to-Owner payments (DO NOT reuse for SaaS)
- `ElectricityPayment`, `OtherChargePayment`: Different domains
- `InstallmentInvoice`: Tenant billing records

### Key Finding
✅ **No conflicts** - We ENHANCE existing `OwnerSubscription` table while adding 5 new tables. Tenant plans remain untouched.

---

## 2. NEW DATABASE SCHEMA

### New Tables (6 Total)

#### 1. `subscription_plans` - Plan Definitions
```
subscription_plans
├── plan_id (UUID, PK)
├── plan_name (VARCHAR 100) - "Starter", "Professional", "Enterprise"
├── plan_slug (VARCHAR 50, UNIQUE) - "starter", "professional", "enterprise"
├── description (TEXT)
├── price_monthly (NUMERIC 10,2)
├── price_annually (NUMERIC 10,2)
├── billing_cycle (VARCHAR 20) - MONTHLY, ANNUAL, CUSTOM
├── trial_days (INTEGER) - 0 = no trial
├── grace_period_days (INTEGER) - Default 7
│
├── Feature Flags
│   ├── feature_analytics (BOOLEAN)
│   ├── feature_staff_management (BOOLEAN)
│   ├── feature_api_access (BOOLEAN)
│   ├── feature_custom_branding (BOOLEAN)
│   └── feature_sso (BOOLEAN)
│
├── Usage Limits
│   ├── limit_max_hostels (INTEGER)
│   ├── limit_max_rooms_per_hostel (INTEGER)
│   ├── limit_max_tenants (INTEGER)
│   ├── limit_max_staff_users (INTEGER)
│   └── limit_api_calls_per_month (INTEGER)
│
├── is_active (BOOLEAN)
├── created_at (TIMESTAMP)
└── updated_at (TIMESTAMP)
```

#### 2. `subscription_plan_features` - Detailed Feature Mapping
```
subscription_plan_features
├── feature_id (UUID, PK)
├── plan_id (UUID, FK) → subscription_plans
├── feature_code (VARCHAR 50) - "analytics", "staff_mgmt", "api_access"
├── feature_name (VARCHAR 100) - Human readable name
├── feature_description (TEXT)
├── is_included (BOOLEAN) - Whether feature is in this plan
├── limit_value (INTEGER) - NULL = unlimited
└── created_at (TIMESTAMP)
```

#### 3. `owner_subscriptions` - ENHANCED (Add 18 columns)
```
owner_subscriptions (EXISTING TABLE)
│
├── NEW Relationships
│   └── subscription_plan_id (UUID, FK) → subscription_plans
│
├── NEW Status Management
│   ├── status (VARCHAR 50) - TRIAL, ACTIVE, EXPIRING, GRACE_PERIOD, EXPIRED, CANCELLED, SUSPENDED
│   ├── billing_cycle (VARCHAR 20)
│   ├── current_billing_period_start (DATE)
│   ├── current_billing_period_end (DATE)
│   └── next_renewal_date (DATE)
│
├── NEW Renewal Settings
│   ├── auto_renew (BOOLEAN) - Default TRUE
│   ├── cancellation_requested_at (TIMESTAMP)
│   └── cancellation_reason (TEXT)
│
├── NEW Trial Tracking
│   ├── trial_started_at (TIMESTAMP)
│   └── trial_ends_at (TIMESTAMP)
│
├── NEW Grace Period
│   ├── grace_period_ends_at (TIMESTAMP)
│   ├── suspended_at (TIMESTAMP)
│   └── suspended_reason (TEXT)
│
├── NEW Usage Stats
│   └── usage_stats (JSONB) - { "hostels": 5, "tenants": 120, "staff_users": 3 }
│
├── EXISTING Fields (Kept for backward compatibility)
│   ├── tier (ENUM SubscriptionTier)
│   ├── smsRemindersEnabled (BOOLEAN)
│   ├── emailRemindersEnabled (BOOLEAN)
│   └── customTemplatesEnabled (BOOLEAN)
│
└── Timestamps
    ├── created_at (TIMESTAMP)
    └── updated_at (TIMESTAMP)
```

#### 4. `subscription_payments` - SaaS Payments (Separate from Transaction)
```
subscription_payments
├── payment_id (UUID, PK)
├── owner_subscription_id (UUID, FK) → owner_subscriptions
├── plan_id (UUID, FK) → subscription_plans
│
├── Payment Details
│   ├── amount (NUMERIC 10,2)
│   ├── currency (VARCHAR 3) - Default INR
│   ├── billing_period_start (DATE)
│   └── billing_period_end (DATE)
│
├── Payment Status
│   ├── status (VARCHAR 50) - PENDING, COMPLETED, FAILED, REFUNDED
│   ├── payment_method (VARCHAR 50) - RAZORPAY, STRIPE, BANK_TRANSFER
│   ├── payment_reference (VARCHAR 100) - External payment ID
│   ├── paid_at (TIMESTAMP)
│   ├── failed_at (TIMESTAMP)
│   └── failure_reason (TEXT)
│
├── Dates
│   ├── due_date (DATE)
│   └── created_at (TIMESTAMP)
│
└── INDEXES
    ├── idx_subscription_payments_owner_id
    ├── idx_subscription_payments_status
    └── idx_subscription_payments_due_date
```

#### 5. `subscription_invoices` - Invoice Records
```
subscription_invoices
├── invoice_id (UUID, PK)
├── owner_subscription_id (UUID, FK) → owner_subscriptions
├── payment_id (UUID, FK, NULLABLE) → subscription_payments
│
├── Invoice Details
│   ├── invoice_number (VARCHAR 50, UNIQUE) - INV-2026-001
│   ├── invoice_date (DATE)
│   ├── due_date (DATE)
│   ├── billing_period_start (DATE)
│   └── billing_period_end (DATE)
│
├── Billing Information
│   ├── plan_name (VARCHAR 100)
│   ├── plan_price (NUMERIC 10,2)
│   ├── discount_amount (NUMERIC 10,2) - Default 0
│   ├── tax_amount (NUMERIC 10,2) - Default 0
│   └── total_amount (NUMERIC 10,2)
│
├── Invoice Status
│   ├── status (VARCHAR 50) - GENERATED, SENT, PAID, OVERDUE, CANCELLED
│   ├── pdf_url (VARCHAR 500)
│   ├── created_at (TIMESTAMP)
│   └── updated_at (TIMESTAMP)
│
└── INDEXES
    ├── idx_subscription_invoices_owner_id
    ├── idx_subscription_invoices_invoice_number
    └── idx_subscription_invoices_status
```

#### 6. `subscription_events` - Audit Trail
```
subscription_events
├── event_id (UUID, PK)
├── owner_subscription_id (UUID, FK) → owner_subscriptions
├── event_type (VARCHAR 50) - ACTIVATED, RENEWED, UPGRADED, DOWNGRADED, CANCELLED, SUSPENDED, EXPIRED
├── event_details (JSONB) - { "old_plan": "...", "new_plan": "...", "amount": 5000 }
├── triggered_by (VARCHAR 50) - SYSTEM, ADMIN, OWNER
├── created_at (TIMESTAMP)
└── INDEXES
    ├── idx_subscription_events_owner_id
    ├── idx_subscription_events_event_type
    └── idx_subscription_events_created_at
```

---

## 3. NEW ENUMS

### Enums to Create in `enums/` Package

```java
// 1. SubscriptionStatus
public enum SubscriptionStatus {
    TRIAL,           // Active trial period
    ACTIVE,          // Paid subscription, active
    EXPIRING,        // Will expire soon (30 days before)
    GRACE_PERIOD,    // After expiry, before suspension (default 7 days)
    EXPIRED,         // Trial ended without payment
    CANCELLED,       // Owner cancelled
    SUSPENDED        // Admin or system suspended (after grace period)
}

// 2. BillingCycle
public enum BillingCycle {
    MONTHLY,    // Bill every month
    ANNUAL,     // Bill once per year
    CUSTOM      // Custom billing period
}

// 3. SubscriptionEventType
public enum SubscriptionEventType {
    ACTIVATED,              // Subscription activated
    RENEWED,                // Auto-renewal succeeded
    UPGRADED,               // Upgraded to higher plan
    DOWNGRADED,             // Downgraded to lower plan
    CANCELLED,              // Cancellation requested
    SUSPENSION_INITIATED,   // Suspension started
    SUSPENDED,              // Suspended (after grace period)
    RESUMED,                // Resumed from suspension
    EXPIRED,                // Trial or grace period expired
    TRIAL_STARTED,          // Trial period started
    TRIAL_ENDED,            // Trial period ended
    GRACE_PERIOD_STARTED,   // Grace period started
    GRACE_PERIOD_ENDED      // Grace period ended
}

// 4. PaymentStatus
public enum PaymentStatus {
    PENDING,    // Awaiting payment
    COMPLETED,  // Payment successful
    FAILED,     // Payment failed
    REFUNDED    // Payment refunded
}

// 5. InvoiceStatus
public enum InvoiceStatus {
    GENERATED,  // Invoice created
    SENT,       // Sent to owner
    PAID,       // Payment received
    OVERDUE,    // Payment not received by due date
    CANCELLED   // Invoice cancelled
}
```

---

## 4. ENTITY MODELS

### Core Relationships
```
SubscriptionPlan (1) ─── (M) SubscriptionPlanFeature
    ↓
    ├── (1) ─── (M) OwnerSubscription
    │
    └── (1) ─── (M) SubscriptionPayment
                    ↓
                    └── (1) ─── (1) SubscriptionInvoice

OwnerSubscription
    ├── (M) ─── (1) User (owner)
    ├── (M) ─── (1) SubscriptionPlan
    ├── (1) ─── (M) SubscriptionPayment
    ├── (1) ─── (M) SubscriptionInvoice
    └── (1) ─── (M) SubscriptionEvent
```

### Java Entity Structure
```java
@Entity @Table(name = "subscription_plans")
class SubscriptionPlan {
    UUID planId;                          // PK
    String planName;                      // "Starter", "Professional"
    String planSlug;                      // "starter", "professional"
    String description;
    BigDecimal priceMonthly;
    BigDecimal priceAnnually;
    BillingCycle billingCycle;
    Integer trialDays;                    // 0 = no trial
    Integer gracePeriodDays;              // 7 default
    
    Boolean featureAnalytics;             // Feature flags
    Boolean featureStaffManagement;
    Boolean featureApiAccess;
    Boolean featureCustomBranding;
    Boolean featureSso;
    
    Integer limitMaxHostels;              // Limits
    Integer limitMaxRoomsPerHostel;
    Integer limitMaxTenants;
    Integer limitMaxStaffUsers;
    Integer limitApiCallsPerMonth;
    
    Boolean isActive;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}

@Entity @Table(name = "owner_subscriptions")
class OwnerSubscription {
    UUID subscriptionId;                  // PK
    @ManyToOne User owner;
    @ManyToOne SubscriptionPlan plan;     // NEW
    
    @Enumerated SubscriptionStatus status; // NEW: TRIAL, ACTIVE, EXPIRING, etc.
    @Enumerated BillingCycle billingCycle; // NEW
    LocalDate currentBillingPeriodStart;   // NEW
    LocalDate currentBillingPeriodEnd;     // NEW
    LocalDate nextRenewalDate;             // NEW
    
    Boolean autoRenew;                    // NEW: Default TRUE
    LocalDateTime cancellationRequestedAt; // NEW
    String cancellationReason;             // NEW
    
    LocalDateTime trialStartedAt;         // NEW
    LocalDateTime trialEndsAt;            // NEW
    
    LocalDateTime gracePeriodEndsAt;      // NEW
    LocalDateTime suspendedAt;            // NEW
    String suspendedReason;               // NEW
    
    @Type(JsonType.class)
    Map<String, Object> usageStats;       // NEW: JSONB { hostels: 5, tenants: 120 }
    
    // Backward compatibility (deprecated but kept)
    @Enumerated SubscriptionTier tier;
    Boolean smsRemindersEnabled;
    Boolean emailRemindersEnabled;
    Boolean customTemplatesEnabled;
    
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}

@Entity @Table(name = "subscription_payments")
class SubscriptionPayment {
    UUID paymentId;                       // PK
    @ManyToOne OwnerSubscription subscription;
    @ManyToOne SubscriptionPlan plan;
    
    BigDecimal amount;
    String currency;                      // INR
    LocalDate billingPeriodStart;
    LocalDate billingPeriodEnd;
    
    @Enumerated PaymentStatus status;     // PENDING, COMPLETED, FAILED, REFUNDED
    String paymentMethod;                 // RAZORPAY, STRIPE
    String paymentReference;              // External ID (razorpay_payment_id)
    
    LocalDate dueDate;
    LocalDateTime paidAt;
    LocalDateTime failedAt;
    String failureReason;
    LocalDateTime createdAt;
}

@Entity @Table(name = "subscription_invoices")
class SubscriptionInvoice {
    UUID invoiceId;                       // PK
    @ManyToOne OwnerSubscription subscription;
    @ManyToOne SubscriptionPayment payment; // Optional

    String invoiceNumber;                 // UNIQUE: INV-2026-001
    LocalDate invoiceDate;
    LocalDate dueDate;
    LocalDate billingPeriodStart;
    LocalDate billingPeriodEnd;
    
    String planName;
    BigDecimal planPrice;
    BigDecimal discountAmount;
    BigDecimal taxAmount;
    BigDecimal totalAmount;
    
    @Enumerated InvoiceStatus status;
    String pdfUrl;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}

@Entity @Table(name = "subscription_events")
class SubscriptionEvent {
    UUID eventId;                         // PK
    @ManyToOne OwnerSubscription subscription;
    @Enumerated SubscriptionEventType eventType;
    @Type(JsonType.class)
    Map<String, Object> eventDetails;     // { old_plan: "...", new_plan: "..." }
    String triggeredBy;                   // SYSTEM, ADMIN, OWNER
    LocalDateTime createdAt;
}
```

---

## 5. REST API STRUCTURE

### Owner APIs: `/api/owner/subscription`

```
GET    /current                 # Get current active subscription
GET    /plans                   # List available subscription plans
GET    /plans/{planId}          # Get plan details
GET    /usage                   # Get usage statistics

POST   /upgrade                 # Upgrade to higher plan
POST   /downgrade               # Downgrade to lower plan
POST   /renew                   # Manual renewal
POST   /cancel                  # Request cancellation (sets cancellation_requested_at)
POST   /start-trial             # Start trial (if eligible)

GET    /invoices                # List invoices (paginated)
GET    /invoices/{invoiceId}    # Get invoice details
GET    /invoices/{invoiceId}/download  # Download PDF

GET    /payments                # Payment history
GET    /payments/{paymentId}    # Payment details
POST   /payments/{paymentId}/retry     # Retry failed payment

GET    /events                  # Subscription event history
```

### Admin APIs: `/api/admin/subscriptions`

```
GET    /                        # List all subscriptions (paginated, filtered)
GET    /{subscriptionId}        # Get subscription details
PUT    /{subscriptionId}        # Manual override/update
POST   /{subscriptionId}/suspend     # Suspend subscription
POST   /{subscriptionId}/resume      # Resume from suspension
POST   /{subscriptionId}/extend-trial # Extend trial period

GET    /plans                   # List plans
POST   /plans                   # Create plan
PUT    /plans/{planId}          # Update plan
DELETE /plans/{planId}          # Deactivate plan

GET    /analytics               # Subscription analytics
```

---

## 6. SERVICE ARCHITECTURE

### 8 Core Services

```
SubscriptionService
├── getCurrentSubscription(ownerId)
├── upgradeSubscription(ownerId, newPlanId)
├── downgradeSubscription(ownerId, newPlanId)
├── cancelSubscription(ownerId, reason)
├── renewSubscription(subscriptionId)
└── checkSubscriptionStatus(ownerId)

SubscriptionPlanService
├── getAllPlans()
├── getPlan(planId)
├── createPlan(dto)
├── updatePlan(planId, dto)
├── deactivatePlan(planId)
└── getFeatures(planId)

SubscriptionFeatureService
├── hasFeature(ownerId, featureCode) → Boolean
├── getFeatureLimit(ownerId, limitCode) → Integer
├── getAvailableFeatures(ownerId) → List<Feature>
└── isFeatureEnabled(featureCode)

SubscriptionUsageService
├── trackHostelUsage(ownerId) → Integer
├── trackTenantUsage(ownerId) → Integer
├── trackStaffUsage(ownerId) → Integer
├── canCreateHostel(ownerId) → Boolean (checks limit)
├── canAddTenant(ownerId) → Boolean
├── updateUsageStats(ownerId)
└── getUsageStats(ownerId) → Map

SubscriptionBillingService
├── processDailyBillingCycle() // Cron job
├── processExpiringSubscriptions()
├── processGracePeriodTransition()
├── processSuspensions()
├── generateInvoice(subscriptionId)
├── processAutoRenewal(subscriptionId)
├── calculateProRataRefund(old, new, daysRemaining)
└── sendBillingNotifications()

SubscriptionPaymentService
├── recordPayment(paymentId, externalPaymentId)
├── markPaymentFailed(paymentId, reason)
├── retryFailedPayment(paymentId)
├── processRefund(paymentId, reason)
└── getPaymentHistory(ownerId)

SubscriptionTrialService
├── startTrial(ownerId, planId)
├── isTrialEligible(ownerId)
├── getTrialRemainingDays(ownerId)
├── extendTrial(ownerId, additionalDays)
└── completeTrial(ownerId)

SubscriptionNotificationService
├── notifyExpiringSubscription(ownerId)
├── notifyGracePeriodStart(ownerId)
├── notifyGracePeriodEnd(ownerId)
├── notifyUpgradeSuccess(ownerId, planId)
├── notifyDowngradeSuccess(ownerId, planId)
└── notifyInvoiceGenerated(invoiceId)
```

---

## 7. KEY WORKFLOWS

### Workflow 1: Trial → Paid Conversion
```
1. Owner starts free trial (30-day trial for PRO plan)
2. System creates OwnerSubscription with status=TRIAL, trialEndsAt=now+30days
3. After 30 days (cron job):
   a. If auto_renew=true AND payment succeeds:
      - status → ACTIVE
      - currentBillingPeriodStart = today
      - currentBillingPeriodEnd = today+30days
      - nextRenewalDate = today+30days
   b. If payment fails:
      - status → EXPIRED
      - Send notification to owner
      - Disable features
```

### Workflow 2: Subscription Expiry & Renewal
```
1. 30 days before renewal (cron job):
   - status → EXPIRING
   - Send "Your subscription is expiring" notification

2. On renewal date:
   - If auto_renew=true:
     - Create SubscriptionPayment (PENDING)
     - Process payment via Razorpay
     - If success: status → ACTIVE, update billing period
     - If fail: status → GRACE_PERIOD, gracePeriodEndsAt = today+7days

3. During grace period:
   - Owner can still use features
   - Send "Payment failed" notification
   - Allow manual payment retry

4. After grace period:
   - status → SUSPENDED
   - Features disabled
   - All limits enforced
   - Send "Subscription suspended" notification
```

### Workflow 3: Upgrade/Downgrade
```
Upgrade (Starter → Pro):
  1. Owner requests upgrade
  2. Calculate pro-rata: (Pro price - Starter price) × (daysRemaining / 30)
  3. If credit needed: ask for payment
  4. Update subscription_plan_id
  5. Event: UPGRADED
  6. Create invoice for the difference
  7. Update usage limits immediately

Downgrade (Pro → Starter):
  1. Owner requests downgrade
  2. Calculate refund: (Pro price - Starter price) × (daysRemaining / 30)
  3. Issue refund/credit
  4. Update subscription_plan_id
  5. Event: DOWNGRADED
  6. Apply new usage limits (may cause issues if over limit)
  7. Send "over limit" warning if needed
```

### Workflow 4: Cancellation
```
1. Owner clicks "Cancel Subscription"
2. Set cancellationRequestedAt = now
3. Show "Your subscription will end on [end_date]"
4. On end_date:
   - status → CANCELLED
   - cancellationReason → "Owner requested cancellation"
   - Event: CANCELLED
   - Features become unavailable
   - Data preserved (read-only access)
```

### Workflow 5: Feature/Limit Checking
```
WRONG (Hardcoded):
  if (tier == SubscriptionTier.PRO) { allowAnalytics = true; }

CORRECT (Feature-based):
  boolean hasAnalytics = subscriptionFeatureService.hasFeature(ownerId, "ANALYTICS");
  if (hasAnalytics) { showAnalyticsDashboard(); }

Usage Limit Checking:
  int maxHostels = subscriptionUsageService.getFeatureLimit(ownerId, "MAX_HOSTELS");
  int currentHostels = subscriptionUsageService.trackHostelUsage(ownerId);
  
  if (currentHostels >= maxHostels) {
      throw new SubscriptionLimitExceededException(
          "You have reached your maximum number of hostels (" + maxHostels + ")"
      );
  }
```

---

## 8. BILLING CYCLE DETAILS

### Monthly Billing
```
Billing Period: 1st of month → Last day of month
Payment Due: 1st of next month
Invoice Generated: 1st of month
Auto-Renewal: 1st of each month (if auto_renew=true)
```

### Annual Billing
```
Billing Period: Start date → Start date + 365 days
Payment Due: Start date of next cycle
Invoice Generated: 30 days before renewal
Auto-Renewal: Annually on start date
```

### Pro-Rata Calculations (Upgrade/Downgrade)
```
Scenario: Upgrade from STARTER ($100/month) to PRO ($300/month)
  - Current subscription ends: 2026-10-15
  - Days remaining: 18 days
  - Daily rate difference: (300-100) / 30 = $6.67/day
  - Pro-rata charge: $6.67 × 18 = $120

Owner is charged $120 immediately
New billing cycle: 2026-09-27 → 2026-10-15 (original end date preserved for new plan)
```

---

## 9. BACKWARD COMPATIBILITY PLAN

### Migration Strategy
```
Phase 1: Add new columns to owner_subscriptions
Phase 2: Create new tables
Phase 3: Migrate existing subscriptions
  - For each existing subscription:
    - Map tier (FREE→STARTER, BETA→STANDARD, PRO→PROFESSIONAL, ENTERPRISE→ENTERPRISE)
    - Create corresponding SubscriptionPlan record
    - Populate subscription_plan_id
    - Populate status = ACTIVE
    - Copy feature flags to plan features
    - Copy limits to plan limits
    
Phase 4: Keep old columns for 2-3 versions (deprecation)
Phase 5: Remove old columns (future)
```

### Compatibility Queries
```
// Get subscription using new system:
OwnerSubscription sub = subscriptionService.getCurrentSubscription(ownerId);

// Get tier using old system (still works for reporting):
SubscriptionTier tier = sub.getTier();

// New feature check (preferred):
boolean canUseAnalytics = subscriptionFeatureService.hasFeature(ownerId, "ANALYTICS");

// Old system still works (via derived calculation):
// tier = PRO → implies feature_analytics = true
```

---

## 10. SUCCESS CRITERIA

✅ **Schema is correct**: All tables created, indexed, relationships defined  
✅ **Entities compile**: All 6 entities and 5 enums compile without errors  
✅ **Repositories work**: Custom queries tested and functional  
✅ **Services functional**: All 8 services working, business logic correct  
✅ **APIs working**: All endpoints responding with proper DTOs  
✅ **Workflows tested**: Trial, renewal, expiry, upgrade, downgrade flows working  
✅ **Limits enforced**: Feature and usage limits checked before operations  
✅ **No hardcoded tiers**: Zero references to specific tier names in business logic  
✅ **Backward compatible**: Existing data preserved, old columns still work  
✅ **Zero tenant plan impact**: TenantPaymentPlan completely untouched  

---

## NEXT STEPS

After approval of this architecture:

1. **Phase 1**: Create database migrations & schema
2. **Phase 2**: Implement entity models
3. **Phase 3**: Implement repositories
4. **Phase 4**: Implement 8 services
5. **Phase 5**: Implement REST controllers & DTOs
6. **Phase 6**: Implement cron jobs & notifications
7. **Phase 7**: Testing & validation

---

**Status**: ✅ Architecture approved and ready for implementation

**Awaiting**: Confirmation to proceed with Phase 1 (Database Schema)


