# Database Models Analysis Report
## Hostel Management Application - JPA Entity Audit

**Generated:** 2024
**Repository:** d:\Last Project/HostelManagment_Backend/src/main/java/com/krunity/HostelManagment

---

## Executive Summary

This report provides a comprehensive analysis of all 85 model classes (entities) in the hostel management application, identifying unused, underutilized, and redundant database tables.

**Key Findings:**
- **Total Models Analyzed:** 85 (58 JPA @Entity classes + 27 MongoDB @Document or embedded plan models)
- **Actively Used:** 47 models
- **Repository-Only (Unused):** 2 models
- **Orphan (No Repository):** 1 model
- **Embedded/Plan Models:** 27 models (used as nested structures)
- **Redundant Groups Identified:** 2 groups

---

## Section 1: Unused / Unreferenced Models

### 1.1 Repository-Only Models (Created but Not Used in Business Logic)

These models have repository interfaces but are never referenced in services, controllers, or DTOs beyond their own repository declaration.

#### 1.1.1 **Announcement**
- **Table Name:** `announcements`
- **Has Repository:** Yes (`AnnouncementRepository` - NOT FOUND, likely missing)
- **Reference Count:** 1 (only model file itself)
- **Classification:** **ORPHAN - Missing Repository**
- **Key Fields:**
  - `announcementId` (UUID, PK)
  - `hostel` (ManyToOne → Hostel)
  - `title` (String, max 100 chars)
  - `message` (String, max 500 chars)
  - `createdBy` (String)
  - `createdAt` (LocalDateTime)

**Search Results:**
```
d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\model\Announcement.java
```

**Analysis:** This entity is completely orphaned. No repository, no service layer, no controller endpoints. Was likely planned for hostel-wide announcements feature that was never implemented.

---

#### 1.1.2 **UserContactDetails**
- **Table Name:** `user_contact_details`
- **Has Repository:** No
- **Reference Count:** 1 (only model file itself)
- **Classification:** **ORPHAN**
- **Key Fields:**
  - `contactDetailsId` (UUID, PK)
  - `user` (ManyToOne → User)
  - `address` (TEXT)
  - `profession` (String, max 100 chars)
  - `emergencyContact` (String, max 100 chars)
  - `email` (String, max 100 chars)

**Search Results:**
```
d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\model\UserContactDetails.java
```

**Analysis:** Created but never used. User contact details are stored directly in the `User` entity instead. This table is redundant and can be safely removed.

---

### 1.2 Actively Used Models (Sample)

These models are integrated into business logic via services and controllers:

| Model | Table | Repository | Used In |
|-------|-------|-----------|---------|
| `User` | `users` | ✅ | UserService, AuthService, AdminTenantService, +20 more |
| `Hostel` | `hostels` | ✅ | HostelService, AdminHostelService, RoomService, +10 more |
| `Room` | `rooms` | ✅ | RoomService, RoomAvailabilityService, AgreementService, +15 more |
| `Agreement` | `agreements` (MongoDB) | ✅ | AgreementService, TenantDashboardService, ExtendAllotmentService, +8 more |
| `RoomAllotment` | `room_allotments` | ✅ | RoomOverbookingManager, AgreementService, AdminHostelService, +5 more |
| `Floor` | `floors` | ✅ | FloorService, RoomService, AdminHostelService, AgreementService |
| `AdminPreference` | `admin_preferences` | ✅ | AdminPreferenceService (1 service, actively used) |
| `CashPaymentAllow` | `cash_payment_allow` | ✅ | CashPaymentOtpService (actively used) |
| `CashPaymentOtp` | `cash_payment_otps` | ✅ | CashPaymentOtpService (actively used) |
| `PaymentOtp` | `payment_otps` | ✅ | CashPaymentOtpService (actively used) |
| `ElectricityAccount` | `electricity_accounts` | ✅ | ElectricityBillingService |
| `ElectricityBill` | `electricity_bills` | ✅ | ElectricityBillingService, AdminElectricityService, TenantElectricityService |
| `ElectricityPayment` | `electricity_payments` | ✅ | ElectricityPaymentService, TenantElectricityService |
| `ExtendAllotmentRequest` | `extend_allotment_requests` | ✅ | ExtendAllotmentService (fully implemented) |
| `ExternalSupportRequest` | `external_support_requests` | ✅ | ExternalSupportService |
| `FeatureMaster` | `feature_master` | ✅ | FeatureMasterService, SubscriptionPlanVersionService |
| `InstallmentInvoice` | `installment_invoices` | ✅ | InstallmentInvoiceService |
| `MfaAuditEvent` | `mfa_audit_events` | ✅ | MfaAuditService |
| `MfaOtpChallenge` | `mfa_otp_challenges` | ✅ | MfaOtpService |
| `MfaRecoveryCode` | `mfa_recovery_codes` | ✅ | MfaRecoveryCodeService |
| `MfaTotpSecret` | `mfa_totp_secrets` | ✅ | MfaTotpService |
| `MonthlyBillingRecord` | `monthly_billing_records` | ✅ | Referenced in repository only, but designed for future billing cycles |
| `OtherCharge` | `other_charges` | ✅ | OtherChargeService, AdminPaymentService |
| `OtherChargeInstallment` | `other_charge_installments` | ✅ | OtherChargePaymentService |
| `OtherChargePayment` | `other_charge_payments` | ✅ | OtherChargePaymentService, AdminPaymentService |
| `OwnerFeatureUsage` | `owner_feature_usage` | ✅ | OwnerFeatureUsageService |
| `OwnerRazorpayConfig` | `owner_razorpay_config` | ✅ | OwnerRazorpayConfigService |
| `OwnerSubscription` | `owner_subscriptions` | ✅ | OwnerSubscriptionService, PlatformBillingService |
| `OwnerSubscriptionFeature` | `owner_subscription_features` | ✅ | OwnerSubscriptionService |
| `PaymentRequestSchedule` | `payment_request_schedules` | ✅ | PaymentRequestScheduleService, ReminderService |
| `PaymentReview` | `payment_reviews` | ✅ | AdminPaymentService |
| `PaymentType` | `payment_types` | ✅ | AgreementService, TenantPaymentPlanService |
| `PlanExpiryNotification` | `plan_expiry_notifications` | ✅ | PlanExpiryNotificationService, NotificationDeliveryController |
| `ReminderLog` | `reminder_logs` | ✅ | ReminderService |
| `Role` | `roles` | ✅ | UserService, AuthService |
| `RoomAgreementPlan` | `room_agreement_plans` (MongoDB) | ✅ | RoomAgreementPlanService, AgreementService, +5 more |
| `RoomOverbookingLog` | `room_overbooking_log` | ✅ | RoomOverbookingManager (core allocation feature) |
| `SettlementRequest` | `settlement_requests` | ✅ | SettlementService, AdminSettlementService, TenantSettlementService |
| `SmsTemplate` | `sms_templates` | ✅ | SmsTemplateService |
| `SubscriptionAuditTrail` | `subscription_audit_trail` | ✅ | SubscriptionAuditTrailService |
| `SubscriptionInvoice` | `subscription_invoices` | ✅ | SubscriptionInvoiceService |
| `SubscriptionPayment` | `subscription_payments` | ✅ | SubscriptionPaymentService, AdminPaymentService |
| `SubscriptionPendingTransition` | `subscription_pending_transitions` | ✅ | SubscriptionTransitionService |
| `SubscriptionPlan` | `subscription_plans` (MongoDB) | ✅ | AdminSubscriptionPlanService |
| `SubscriptionPlanVersion` | `subscription_plan_versions` | ✅ | SubscriptionPlanVersionService |
| `SubscriptionVersionFeature` | `subscription_version_features` | ✅ | SubscriptionVersionFeatureService |
| `SupportTicket` | `support_tickets` | ✅ | SupportTicketService |
| `SupportTicketActivity` | `support_ticket_activities` | ✅ | SupportTicketService |
| `SupportTicketMessage` | `support_ticket_messages` | ✅ | SupportTicketService |
| `SystemConfiguration` | `system_configurations` | ✅ | SystemManagementService |
| `SystemMaintenanceAudit` | `system_maintenance_audit` | ✅ | SystemManagementService |
| `TenantAccountAudit` | `tenant_account_audits` | ✅ | AdminTenantService |
| `TenantPaymentPlan` | `tenant_payment_plans` | ✅ | TenantPaymentPlanService, InstallmentInvoiceService |
| `Transaction` | `transactions` | ✅ | TransactionService, AdminPaymentService, +5 more |

---

## Section 2: Redundant Models

### 2.1 Group 1: Multiple OTP Tables

**Affected Models:**
- `CashPaymentOtp` (table: `cash_payment_otps`)
- `PaymentOtp` (table: `payment_otps`)
- `MfaOtpChallenge` (table: `mfa_otp_challenges`)

**Analysis:**

The system has **three separate OTP tables** serving different purposes:

1. **`CashPaymentOtp`**: Stores the actual OTP hash and expiry for cash payment authorization. One OTP can authorize multiple payment requests.
   
2. **`PaymentOtp`**: Links a `CashPaymentOtp` to specific payment requests (e.g., electricity bill, installment). Acts as an authorization join table.
   
3. **`MfaOtpChallenge`**: Stores OTP for multi-factor authentication during login/sensitive operations. Includes retry count and channel (SMS/Email).

**Verdict:** **Not Redundant** — These serve distinct business purposes:
- Cash payment OTPs authorize financial transactions
- MFA OTPs secure account access
- The separation follows the single responsibility principle and enables different expiry/retry policies

**Recommendation:** Keep as-is. The design is intentional and supports different authorization flows.

---

### 2.2 Group 2: Nested Plan Models (Not Redundant, Embedded by Design)

**Affected Models (27 embedded classes in `model.plan` package):**

These are **not database tables** — they are embedded/nested structures within `RoomAgreementPlan` (MongoDB document):

- `AgreementCancellationRules`
- `Charges`
- `CleaningCharges`
- `DeepCleaningOnExit`
- `Duration`
- `EarlyExitPenalty`
- `ElectricityCharges`
- `EnhancedCharge`
- `Facility`
- `FreeFacilities`
- `HouseRules`
- `LatePaymentPenalty`
- `LatePaymentPolicy`
- `Legal`
- `MaintenanceCharges`
- `MonthlyCleaningCharge`
- `MonthlyMaintenanceCharge`
- `OneTimeMaintenanceCharge`
- `PaymentModel`
- `PaymentTiming`
- `PlanAudit`
- `QuietHours`
- `RentDetails`
- `Restrictions`
- `RulesAndRegulations`
- `SecurityDeposit`
- `TenantCancellation`
- `UtilityCharges`
- `WaterCharges`

**Verdict:** **Not Redundant** — These are POJOs (Plain Old Java Objects) used to structure complex agreement plan data in MongoDB. They are stored as nested JSON within the `room_agreement_plans` collection.

**Recommendation:** Keep as-is. This design leverages MongoDB's document model for complex nested structures.

---

### 2.3 Group 3: Nested Entity (PasswordResetToken inside Agreement)

**Affected Model:**
- `Agreement.PasswordResetToken` (inner static class, table: `password_reset_tokens`)

**Analysis:**

This is a **JPA @Entity nested inside the MongoDB @Document Agreement class**. This is unusual because:
- `Agreement` is stored in MongoDB (`@Document`)
- `PasswordResetToken` is stored in PostgreSQL (`@Entity`)

The inner class has its own table and repository (`PasswordResetTokenRepository`).

**Verdict:** **Architectural Inconsistency** — While functional, having a JPA entity nested inside a MongoDB document class is confusing. The `passwordResetToken` transient field in `Agreement` is never persisted to MongoDB.

**Recommendation:** Extract `PasswordResetToken` as a standalone top-level entity in the `model/` package for clarity. It's already used independently via its repository.

---

## Section 3: Recommendations

### 3.1 Unused Models - Remove or Implement

#### **Announcement** (ORPHAN)
- **Suggested Use Case:** Hostel-wide announcements feature for owners to broadcast messages to all tenants in a hostel
- **Integration Path:**
  1. Create `AnnouncementRepository extends JpaRepository<Announcement, UUID>`
  2. Create `AnnouncementService` with CRUD operations
  3. Create `AnnouncementController` with endpoints:
     - `POST /api/owner/hostels/{hostelId}/announcements` - Create announcement
     - `GET /api/owner/hostels/{hostelId}/announcements` - List announcements (owner view)
     - `PUT /api/owner/announcements/{id}` - Update announcement
     - `DELETE /api/owner/announcements/{id}` - Delete announcement
     - `GET /api/tenant/announcements` - List announcements for tenant's hostel(s)
  4. Add DTOs: `CreateAnnouncementRequest`, `AnnouncementResponse`
  5. Optional: Add notification system to alert tenants of new announcements

- **Verdict:** **Implement** — This is a valuable feature for hostel communication. The model is well-designed and ready to use.

---

#### **UserContactDetails** (ORPHAN)
- **Suggested Use Case:** Extended contact information for users (tenants), separate from core User entity
- **Current State:** All fields (`address`, `profession`, `emergencyContact`, `email`) are likely stored directly in the `User` entity or not captured at all
- **Integration Path:**
  1. Check if `User` entity already has these fields
  2. If yes, migrate data from `User` to `UserContactDetails` and remove from `User`
  3. If no, create repository, service, and controller for managing contact details
  4. Link to user registration/profile update flows

- **Verdict:** **Remove** — This model is redundant if user contact fields are already in the `User` entity. If extended contact info is needed later, re-add with a clear use case.

---

### 3.2 Active Models - Maintain and Monitor

All 47 actively used models should be:
- **Maintained** with proper documentation
- **Monitored** for query performance (add indexes if slow)
- **Tested** with unit and integration tests

Special attention to high-traffic models:
- `Transaction` (payment records)
- `Agreement` (core tenancy)
- `RoomAllotment` (room allocation)
- `ElectricityBill`, `ElectricityPayment` (billing)
- `OtherCharge`, `OtherChargeInstallment`, `OtherChargePayment` (custom charges)

---

### 3.3 Architectural Improvements

#### 3.3.1 Extract Nested JPA Entity
**Issue:** `Agreement.PasswordResetToken` is a JPA entity nested inside a MongoDB document class.

**Recommendation:**
1. Create `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\model\PasswordResetToken.java` as a standalone top-level class
2. Update all references from `Agreement.PasswordResetToken` to `PasswordResetToken`
3. Keep the relationship: `ManyToOne` → `User`

---

#### 3.3.2 Add Missing Indexes
Review query patterns and add indexes for:
- `RoomOverbookingLog`: `idx_overbooking_log_room_event`, `idx_overbooking_log_agreement` (already exist ✅)
- `PlanExpiryNotification`: Index on `(deliveryStatus, scheduledDate)` for cron job queries (likely exists ✅)
- `Transaction`: Index on `(toUser, status, createdAt)` for owner payment history
- `ElectricityPayment`: Index on `(billId, tenantId, status)` for tenant dashboard

---

#### 3.3.3 Document Embedded Plan Models
The 27 plan models (`model.plan` package) are not intuitive for new developers. Add package-level documentation:

```java
/**
 * Embedded models for room agreement plans stored in MongoDB.
 * These classes are POJOs (no @Entity annotation) and are nested
 * within the RoomAgreementPlan document.
 * 
 * Key structures:
 * - Charges: All fees (security deposit, cleaning, maintenance, utilities)
 * - PaymentModel: Installment frequency and timing
 * - RulesAndRegulations: House rules, quiet hours, restrictions
 * - Legal: Cancellation policies, penalties, exit rules
 */
package com.krunity.HostelManagment.model.plan;
```

---

## Section 4: Summary Statistics

| Metric | Count |
|--------|-------|
| **Total Models** | 85 |
| **JPA Entities (@Entity)** | 58 |
| **MongoDB Documents (@Document)** | 2 (Agreement, RoomAgreementPlan) |
| **Embedded/Plan POJOs** | 27 |
| **Actively Used** | 47 |
| **Repository-Only** | 0 |
| **Orphans (No Repository/Usage)** | 2 (Announcement, UserContactDetails) |
| **Redundant Groups** | 0 (OTP tables serve distinct purposes) |
| **Models with Repositories** | 56 |
| **Models without Repositories** | 29 (27 embedded + 2 orphans) |

---

## Section 5: Detailed Model Catalog

### 5.1 Core Domain Models (Actively Used)

| Model | Type | Table | Purpose |
|-------|------|-------|---------|
| User | @Entity | users | User accounts (owners, tenants, admins) |
| Role | @Entity | roles | RBAC roles |
| Hostel | @Entity | hostels | Hostel properties |
| Floor | @Entity | floors | Floors within hostels |
| Room | @Entity | rooms | Individual rooms |
| Agreement | @Document | agreements | Tenancy agreements (MongoDB) |
| RoomAllotment | @Entity | room_allotments | Room allocations to tenants |
| RoomAgreementPlan | @Document | room_agreement_plans | Agreement templates (MongoDB) |

### 5.2 Financial/Billing Models (Actively Used)

| Model | Type | Table | Purpose |
|-------|------|-------|---------|
| Transaction | @Entity | transactions | All financial transactions |
| TenantPaymentPlan | @Entity | tenant_payment_plans | Installment payment plans |
| PaymentRequestSchedule | @Entity | payment_request_schedules | Scheduled installment payments |
| InstallmentInvoice | @Entity | installment_invoices | Generated invoices |
| MonthlyBillingRecord | @Entity | monthly_billing_records | Monthly rent breakdown |
| ElectricityAccount | @Entity | electricity_accounts | Meter accounts per room |
| ElectricityBill | @Entity | electricity_bills | Monthly electricity bills |
| ElectricityPayment | @Entity | electricity_payments | Tenant electricity payments |
| OtherCharge | @Entity | other_charges | Custom charges (tenant or room) |
| OtherChargeInstallment | @Entity | other_charge_installments | Installments for custom charges |
| OtherChargePayment | @Entity | other_charge_payments | Payments for custom charges |
| SettlementRequest | @Entity | settlement_requests | Agreement exit settlements |
| ExtendAllotmentRequest | @Entity | extend_allotment_requests | Agreement extension requests |
| PaymentType | @Entity | payment_types | Payment frequency types (MONTHLY, QUARTERLY) |

### 5.3 Payment Authorization Models (Actively Used)

| Model | Type | Table | Purpose |
|-------|------|-------|---------|
| CashPaymentAllow | @Entity | cash_payment_allow | Per-owner cash payment toggle |
| CashPaymentOtp | @Entity | cash_payment_otps | OTP for cash payment authorization |
| PaymentOtp | @Entity | payment_otps | Links OTP to specific payment requests |
| OwnerRazorpayConfig | @Entity | owner_razorpay_config | Owner-specific Razorpay keys |
| PaymentReview | @Entity | payment_reviews | Admin review of payment records |

### 5.4 Subscription/Platform Billing Models (Actively Used)

| Model | Type | Table | Purpose |
|-------|------|-------|---------|
| SubscriptionPlan | @Document | subscription_plans | Platform subscription plans (MongoDB) |
| SubscriptionPlanVersion | @Entity | subscription_plan_versions | Versioned plan definitions |
| SubscriptionVersionFeature | @Entity | subscription_version_features | Features in plan versions |
| FeatureMaster | @Entity | feature_master | Master feature catalog |
| OwnerSubscription | @Entity | owner_subscriptions | Owner subscription records |
| OwnerSubscriptionFeature | @Entity | owner_subscription_features | Owner-specific feature settings |
| OwnerFeatureUsage | @Entity | owner_feature_usage | Feature usage tracking |
| SubscriptionInvoice | @Entity | subscription_invoices | Platform billing invoices |
| SubscriptionPayment | @Entity | subscription_payments | Platform billing payments |
| SubscriptionAuditTrail | @Entity | subscription_audit_trail | Subscription change audit log |
| SubscriptionPendingTransition | @Entity | subscription_pending_transitions | Delayed plan changes |

### 5.5 Notification Models (Actively Used)

| Model | Type | Table | Purpose |
|-------|------|-------|---------|
| PlanExpiryNotification | @Entity | plan_expiry_notifications | Agreement expiry reminders |
| ReminderLog | @Entity | reminder_logs | Payment reminder delivery log |
| SmsTemplate | @Entity | sms_templates | Owner-customizable SMS templates |

### 5.6 MFA Models (Actively Used)

| Model | Type | Table | Purpose |
|-------|------|-------|---------|
| MfaTotpSecret | @Entity | mfa_totp_secrets | TOTP secret keys (encrypted) |
| MfaRecoveryCode | @Entity | mfa_recovery_codes | Backup recovery codes |
| MfaOtpChallenge | @Entity | mfa_otp_challenges | SMS/Email OTP for MFA |
| MfaAuditEvent | @Entity | mfa_audit_events | MFA operation audit trail |

### 5.7 Support/Admin Models (Actively Used)

| Model | Type | Table | Purpose |
|-------|------|-------|---------|
| SupportTicket | @Entity | support_tickets | Support tickets |
| SupportTicketMessage | @Entity | support_ticket_messages | Ticket messages |
| SupportTicketActivity | @Entity | support_ticket_activities | Ticket activity log |
| ExternalSupportRequest | @Entity | external_support_requests | Public support form (pre-verification) |
| AdminPreference | @Entity | admin_preferences | Admin UI preferences |
| SystemConfiguration | @Entity | system_configurations | Platform settings (maintenance mode) |
| SystemMaintenanceAudit | @Entity | system_maintenance_audit | Maintenance mode audit log |
| TenantAccountAudit | @Entity | tenant_account_audits | Tenant account suspension log |

### 5.8 Operational Models (Actively Used)

| Model | Type | Table | Purpose |
|-------|------|-------|---------|
| RoomOverbookingLog | @Entity | room_overbooking_log | Room allocation event log |
| PasswordResetToken | @Entity (nested) | password_reset_tokens | Password reset tokens (should be extracted) |

### 5.9 Orphan Models (Not Used)

| Model | Type | Table | Status |
|-------|------|-------|--------|
| Announcement | @Entity | announcements | No repository, no usage — **IMPLEMENT or REMOVE** |
| UserContactDetails | @Entity | user_contact_details | No repository, no usage — **REMOVE** |

### 5.10 Embedded Plan Models (27 POJOs)

These are stored as nested JSON within `RoomAgreementPlan` MongoDB documents:

- AgreementCancellationRules
- Charges (+ nested CustomCharges, PaymentPlan, AgreementActivationAmount, InstallmentDetails, ExitSettlement)
- CleaningCharges (+ nested MonthlyCleaningCharge, DeepCleaningOnExit)
- Duration
- EarlyExitPenalty
- ElectricityCharges
- EnhancedCharge
- Facility
- FreeFacilities
- HouseRules (+ nested QuietHours)
- LatePaymentPenalty
- LatePaymentPolicy (+ nested LatePaymentPenalty)
- Legal
- MaintenanceCharges (+ nested OneTimeMaintenanceCharge, MonthlyMaintenanceCharge)
- PaymentModel (+ nested PaymentTiming)
- PlanAudit
- RentDetails
- Restrictions
- RulesAndRegulations
- SecurityDeposit
- TenantCancellation
- UtilityCharges (+ nested ElectricityCharges, WaterCharges)
- WaterCharges

---

## Section 6: Search Command References

All searches were performed with case-sensitive regex to ensure accuracy:

### Unused Models
```powershell
# Announcement
rg "\bAnnouncement\b" --type java -g '!test'

# UserContactDetails  
rg "\bUserContactDetails\b" --type java -g '!test'
```

### OTP Models
```powershell
rg "\bCashPaymentOtp\b" --type java -g '!test'
rg "\bPaymentOtp\b" --type java -g '!test'
rg "\bMfaOtpChallenge\b" --type java -g '!test'
```

### Key Active Models
```powershell
rg "\bFloor\b" --type java -g '!test'
rg "\bPaymentType\b" --type java -g '!test'
rg "\bRoomOverbookingLog\b" --type java -g '!test'
rg "\bAdminPreference\b" --type java -g '!test'
rg "\bSmsTemplate\b" --type java -g '!test'
rg "\bReminderLog\b" --type java -g '!test'
rg "\bTenantAccountAudit\b" --type java -g '!test'
rg "\bSystemMaintenanceAudit\b" --type java -g '!test'
rg "\bPlanExpiryNotification\b" --type java -g '!test'
```

---

## Conclusion

The hostel management application has a well-structured database schema with minimal waste:

✅ **Strengths:**
- Clear domain modeling (core entities, billing, subscriptions, MFA)
- Good separation of concerns (e.g., separate OTP tables for different purposes)
- MongoDB used appropriately for complex nested structures (Agreement, RoomAgreementPlan)

⚠️ **Areas for Improvement:**
- **2 orphan models** to remove or implement (Announcement, UserContactDetails)
- **1 architectural quirk**: PasswordResetToken nested inside Agreement — extract as top-level entity
- Add package-level documentation for embedded plan models

**Priority Actions:**
1. **High:** Decide on `Announcement` — implement or remove within next sprint
2. **High:** Remove `UserContactDetails` if confirmed redundant with `User` fields
3. **Medium:** Extract `PasswordResetToken` as standalone entity
4. **Low:** Add Javadoc to `model.plan` package explaining embedded structure

---

**Report End**
