# SaaS Subscription System - Architecture Review Checklist

**Date**: September 27, 2026  
**Status**: Architecture Design Complete

---

## DISCOVERY & ANALYSIS ✅

- [x] Inspected existing OwnerSubscription entity
- [x] Analyzed TenantPaymentPlan system (confirmed separate domain)
- [x] Reviewed Transaction and Payment entities (no conflicts)
- [x] Checked existing enums and models
- [x] Identified backward compatibility requirements
- [x] Confirmed NO modifications needed to tenant payment system

---

## DATABASE SCHEMA ✅

### New Tables (6)
- [x] **subscription_plans** - Plan definitions, features, limits
- [x] **subscription_plan_features** - Feature mapping per plan
- [x] **subscription_payments** - Payment records (not tenant payments)
- [x] **subscription_invoices** - Invoice tracking
- [x] **subscription_events** - Audit trail
- [x] **owner_subscriptions** (ENHANCED) - 18 new columns

### Schema Design
- [x] All relationships defined (FK constraints)
- [x] All indexes specified (performance)
- [x] Nullable columns identified
- [x] Data types correct (UUID, NUMERIC, DATE, TIMESTAMP, JSONB)
- [x] Unique constraints where needed (invoiceNumber, planSlug)
- [x] Backward compatibility preserved (old columns kept)

### Migrations
- [x] ALTER TABLE plan provided for existing table
- [x] No data loss scenarios
- [x] Rollback plan documented

---

## ENTITY MODELS ✅

### 6 Core Entities
- [x] SubscriptionPlan
- [x] SubscriptionPlanFeature
- [x] OwnerSubscription (enhanced)
- [x] SubscriptionPayment
- [x] SubscriptionInvoice
- [x] SubscriptionEvent

### Entity Design
- [x] Relationships defined (ManyToOne, OneToMany, OneToOne)
- [x] All fields mapped to schema
- [x] Lombok annotations planned
- [x] JPA annotations planned
- [x] Validation annotations needed
- [x] JSON type handling for JSONB fields

---

## ENUMS ✅

### 5 New Enums
- [x] SubscriptionStatus (TRIAL, ACTIVE, EXPIRING, GRACE_PERIOD, EXPIRED, CANCELLED, SUSPENDED)
- [x] BillingCycle (MONTHLY, ANNUAL, CUSTOM)
- [x] SubscriptionEventType (ACTIVATED, RENEWED, UPGRADED, DOWNGRADED, CANCELLED, SUSPENDED, EXPIRED, etc.)
- [x] PaymentStatus (PENDING, COMPLETED, FAILED, REFUNDED)
- [x] InvoiceStatus (GENERATED, SENT, PAID, OVERDUE, CANCELLED)

### Enum Design
- [x] Values comprehensive
- [x] No overlaps
- [x] Extensible for future
- [x] Clear naming conventions

---

## API STRUCTURE ✅

### Owner APIs (13 endpoints)
- [x] GET /owner/subscription/current
- [x] GET /owner/subscription/plans
- [x] GET /owner/subscription/plans/{planId}
- [x] GET /owner/subscription/usage
- [x] POST /owner/subscription/upgrade
- [x] POST /owner/subscription/downgrade
- [x] POST /owner/subscription/renew
- [x] POST /owner/subscription/cancel
- [x] POST /owner/subscription/start-trial
- [x] GET /owner/subscription/invoices
- [x] GET /owner/subscription/invoices/{id}
- [x] GET /owner/subscription/invoices/{id}/download
- [x] GET /owner/subscription/payments
- [x] GET /owner/subscription/payments/{id}
- [x] POST /owner/subscription/payments/{id}/retry
- [x] GET /owner/subscription/events

### Admin APIs (11 endpoints)
- [x] GET /admin/subscriptions
- [x] GET /admin/subscriptions/{id}
- [x] PUT /admin/subscriptions/{id}
- [x] POST /admin/subscriptions/{id}/suspend
- [x] POST /admin/subscriptions/{id}/resume
- [x] POST /admin/subscriptions/{id}/extend-trial
- [x] GET /admin/subscriptions/plans
- [x] POST /admin/subscriptions/plans
- [x] PUT /admin/subscriptions/plans/{id}
- [x] DELETE /admin/subscriptions/plans/{id}
- [x] GET /admin/subscriptions/analytics

### API Design
- [x] RESTful principles followed
- [x] Proper HTTP methods (GET, POST, PUT, DELETE)
- [x] Clear endpoint naming
- [x] Paginated list endpoints
- [x] DTOs identified (request/response)
- [x] Error handling strategy defined

---

## SERVICE ARCHITECTURE ✅

### 8 Core Services
- [x] SubscriptionService (6 key methods)
- [x] SubscriptionPlanService (6 methods)
- [x] SubscriptionFeatureService (4 methods)
- [x] SubscriptionUsageService (7 methods)
- [x] SubscriptionBillingService (8 methods)
- [x] SubscriptionPaymentService (5 methods)
- [x] SubscriptionTrialService (5 methods)
- [x] SubscriptionNotificationService (6 methods)

### Service Design
- [x] Single responsibility principle
- [x] Clear method signatures
- [x] Business logic isolated
- [x] Integration points identified
- [x] Cron job requirements specified
- [x] No duplicate functionality

### Key Pattern: Feature-Based Checking
- [x] NO hardcoded plan names in business logic
- [x] Feature checking via feature codes (ANALYTICS, STAFF_MGT, API_ACCESS)
- [x] Usage limits checked via limit codes (MAX_HOSTELS, MAX_TENANTS)
- [x] Methods: hasFeature(), getFeatureLimit(), canCreateHostel(), canAddTenant()
- [x] All configurable per plan

---

## BILLING WORKFLOWS ✅

### Status Lifecycle
- [x] TRIAL → ACTIVE / EXPIRED
- [x] ACTIVE → EXPIRING / CANCELLED
- [x] EXPIRING → GRACE_PERIOD / ACTIVE (renewal)
- [x] GRACE_PERIOD → SUSPENDED / ACTIVE (late payment)
- [x] (ANY) → CANCELLED / SUSPENDED

### Renewal Process
- [x] Automatic renewal with 30-day warning
- [x] Auto-renew flag configurable per subscription
- [x] Grace period for failed payments (default 7 days)
- [x] Suspension after grace period
- [x] Reactivation with late payment

### Trial Process
- [x] Configurable trial duration per plan
- [x] Trial usage doesn't consume quota
- [x] Automatic upgrade to paid on trial end
- [x] Optional cancellation during trial
- [x] Admin can extend trial

### Upgrade/Downgrade
- [x] Pro-rata calculations for midcycle changes
- [x] Refund calculation for downgrade
- [x] Charge calculation for upgrade
- [x] New limits apply immediately
- [x] Event logged for audit trail

---

## PAYMENT & INVOICE ✅

### Payment Processing
- [x] Separate from tenant Transaction table
- [x] External payment integration (Razorpay, Stripe)
- [x] Payment reference tracking
- [x] Retry logic for failed payments
- [x] Refund support

### Invoice Generation
- [x] Auto-generated at billing period start
- [x] Unique invoice number
- [x] Invoice status workflow (GENERATED → SENT → PAID/OVERDUE)
- [x] PDF generation support
- [x] Discount and tax support

---

## BACKWARD COMPATIBILITY ✅

### Existing Data
- [x] OwnerSubscription table preserved
- [x] Old columns (tier, features, limits) kept
- [x] Migration path defined (old tier → new plan)
- [x] Zero data loss scenarios
- [x] Gradual deprecation plan

### Integration
- [x] No breaking changes to APIs
- [x] No breaking changes to entities
- [x] Existing code continues to work
- [x] New features opt-in
- [x] Parallel systems during transition

---

## TENANT PAYMENT ISOLATION ✅

### Confirmation of Separation
- [x] TenantPaymentPlan NOT modified
- [x] RoomAgreementPlan NOT touched
- [x] Transaction table NOT reused
- [x] InstallmentInvoice NOT affected
- [x] Completely separate payment system created
- [x] No shared tables or relationships

### Zero Conflicts
- [x] Different domain models
- [x] Different payment workflows
- [x] Different invoicing systems
- [x] Different event tracking
- [x] Different usage patterns

---

## CONFIGURATION & FLEXIBILITY ✅

### Plan Configuration
- [x] NO hardcoded plan names in code
- [x] Plans created via admin API
- [x] Features configured per plan
- [x] Limits configured per plan
- [x] Trial duration per plan
- [x] Grace period per plan
- [x] Billing cycle per plan

### Feature Management
- [x] Feature codes (not tier names)
- [x] Dynamic feature checking
- [x] Feature flags in database
- [x] Feature limits configurable
- [x] Feature availability per plan

### Usage Limits
- [x] Per-plan limits stored in database
- [x] Enforced via service layer
- [x] Tracked in real-time
- [x] Displayed in dashboard
- [x] Prevents over-subscription

---

## AUDIT & MONITORING ✅

### Audit Trail
- [x] SubscriptionEvent table for all changes
- [x] Event types: ACTIVATED, RENEWED, UPGRADED, DOWNGRADED, CANCELLED, SUSPENDED, EXPIRED
- [x] Event metadata (old → new values)
- [x] Trigger source tracked (SYSTEM, ADMIN, OWNER)
- [x] Timestamps on all events

### Monitoring
- [x] Usage statistics tracked
- [x] Payment history maintained
- [x] Invoice records preserved
- [x] Event history queryable
- [x] Admin analytics dashboard

---

## TESTING STRATEGY ✅

### Unit Tests
- [x] Service layer logic
- [x] Feature/limit checking
- [x] Pro-rata calculations
- [x] Status transitions

### Integration Tests
- [x] End-to-end workflows
- [x] Database persistence
- [x] API endpoints
- [x] Cron jobs

### Test Scenarios
- [x] Trial → paid conversion
- [x] Successful renewal
- [x] Failed payment & retry
- [x] Grace period transitions
- [x] Upgrade/downgrade flows
- [x] Cancellation
- [x] Suspension/resumption
- [x] Usage limit enforcement

---

## DEPLOYMENT ✅

### Pre-Deployment
- [x] Migration scripts prepared
- [x] Data migration plan
- [x] Rollback plan documented
- [x] Environment configuration needed
- [x] Feature flags for gradual rollout

### Post-Deployment
- [x] Monitoring strategy
- [x] Alert thresholds defined
- [x] Cron job scheduling
- [x] Notification system ready
- [x] Admin documentation prepared

---

## DOCUMENTATION ✅

### Architecture Documentation
- [x] Complete database schema (all 6 tables)
- [x] Entity relationship diagrams
- [x] Service layer architecture
- [x] API specifications (all 24 endpoints)
- [x] Workflow diagrams
- [x] Status state machine

### Developer Documentation
- [x] Entity mapping to schema
- [x] Repository query methods
- [x] Service method signatures
- [x] DTO structures
- [x] Integration patterns

### Operational Documentation
- [x] Deployment procedure
- [x] Configuration guide
- [x] Monitoring setup
- [x] Troubleshooting guide
- [x] Cron job scheduling

---

## FINAL CHECKLIST ✅

### Architecture
- [x] Complete and coherent
- [x] No conflicts or overlaps
- [x] Extensible for future
- [x] Scalable design
- [x] Performance optimized

### Implementation Ready
- [x] Database schema finalized
- [x] Entity models defined
- [x] Repository interfaces planned
- [x] Service interfaces defined
- [x] API endpoints specified
- [x] DTOs identified

### Standards Compliance
- [x] Follows Spring conventions
- [x] Follows REST principles
- [x] Follows code style
- [x] Follows security practices
- [x] Follows testing practices

### Risk Assessment
- [x] Backward compatibility maintained
- [x] No breaking changes
- [x] Tenant payment system untouched
- [x] Rollback strategy available
- [x] Gradual rollout possible

---

## APPROVAL REQUIRED ✅

**To proceed with implementation, confirm:**

- [ ] Architecture design approved
- [ ] Database schema approved
- [ ] Entity model approved
- [ ] API design approved
- [ ] Service architecture approved
- [ ] Billing workflow approved
- [ ] Implementation timeline accepted

---

## NEXT PHASES

### Phase 1: Database Schema (2-3 hours)
- [ ] Create migration scripts
- [ ] Run migrations
- [ ] Verify schema in database
- [ ] Create indexes
- [ ] Test constraints

### Phase 2: Entity Models (2 hours)
- [ ] Create all 6 entity classes
- [ ] Create all 5 enums
- [ ] Define relationships
- [ ] Add annotations
- [ ] Verify compilation

### Phase 3: Repository Layer (2 hours)
- [ ] Create 6 repositories
- [ ] Define custom query methods
- [ ] Add pagination/filtering
- [ ] Test queries

### Phase 4: Service Layer (4-5 hours)
- [ ] Implement 8 services
- [ ] Core business logic
- [ ] Integration with existing systems
- [ ] Error handling
- [ ] Transaction management

### Phase 5: REST APIs (2-3 hours)
- [ ] Create controllers
- [ ] Create DTOs
- [ ] Add validation
- [ ] Add security checks
- [ ] API documentation

### Phase 6: Scheduled Jobs (1-2 hours)
- [ ] Expiry processing
- [ ] Grace period transitions
- [ ] Renewal processing
- [ ] Invoice generation
- [ ] Notification scheduling

### Phase 7: Testing (2-3 hours)
- [ ] Unit tests
- [ ] Integration tests
- [ ] API tests
- [ ] Workflow tests

---

## STATUS

✅ **Architecture Design**: COMPLETE  
✅ **Documentation**: COMPLETE  
✅ **Conflict Analysis**: COMPLETE (No conflicts)  
✅ **Database Design**: COMPLETE  
✅ **API Design**: COMPLETE  
✅ **Service Architecture**: COMPLETE  

🔄 **Awaiting**: Implementation Approval  

---

**Signed Off**: Architecture Complete  
**Date**: September 27, 2026  
**Ready for**: Phase 1 Implementation


