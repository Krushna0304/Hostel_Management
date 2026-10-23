# Subscription System Deployment Checklist

**Project:** Hostel Management System - Subscription Module  
**Version:** 1.0  
**Date:** 2024-10-20  
**Build Status:** ✅ SUCCESS  
**Total Modules:** 18 (Tasks 16-33 complete)  
**Tests:** 33 integration tests passing  

---

## 📋 Pre-Deployment Verification

### Code Quality
- [x] **Compilation:** All code compiles without errors (Maven clean package)
- [x] **Tests:** 33 integration tests passing (11 payment + 12 quota + 10 downgrade)
- [x] **Build Artifact:** `HostelManagment-0.0.1-SNAPSHOT.jar` generated
- [x] **Dependencies:** All external libraries resolved (Razorpay, Lombok, Spring Data)

### Code Coverage
- [x] Payment flow: 11 tests covering success, failure, duplicate prevention, validation
- [x] Quota enforcement: 12 tests covering usage tracking, limits, batch operations
- [x] Downgrade processing: 10 tests covering cron job, transitions, usage reset

### Documentation
- [x] API Reference: Complete with 10 endpoints and examples
- [x] Quick Start Guide: With integration workflows and troubleshooting
- [x] This deployment checklist: Complete go-live steps

---

## 🔧 Backend Deployment Steps

### Step 1: Database Migration (Pre-deployment)

**Flyway automatically runs on application startup.** No manual steps required.

**What happens:**
```sql
-- V1_8__initialize_subscription_system.sql
-- ✓ Creates 5 subscription plans
-- ✓ Creates plan versions with pricing
-- ✓ Defines features and quotas
-- ✓ Assigns free subscriptions to all owners
-- ✓ Initializes usage counters
-- ✓ Creates audit trail entries
```

**Verify migration completed:**
```bash
# Check database after startup
SELECT COUNT(*) FROM subscription_plans;  -- Should be 5
SELECT COUNT(*) FROM subscription_plan_versions;  -- Should be 5+
SELECT COUNT(*) FROM owner_subscriptions;  -- Should match non-admin user count
```

### Step 2: Environment Configuration

**Required environment variables:**

```properties
# Razorpay Integration
razorpay.key.id=${RAZORPAY_KEY_ID}
razorpay.key.secret=${RAZORPAY_KEY_SECRET}
razorpay.webhook.secret=${RAZORPAY_WEBHOOK_SECRET}

# Payment Webhook Callback
payment.webhook.url=${PAYMENT_WEBHOOK_URL}  # e.g., https://api.example.com/api/subscriptions/payment/success

# Database
spring.datasource.url=${DB_URL}
spring.datasource.username=${DB_USER}
spring.datasource.password=${DB_PASSWORD}

# Application
server.port=${APP_PORT:-8080}
spring.jpa.hibernate.ddl-auto=validate  # Important: use 'validate' in production
spring.flyway.enabled=true  # Ensure Flyway migrations run
```

### Step 3: Scheduled Job Configuration

**Subscription Downgrade Cron Job** - Automatically configured:

```
Schedule: 00:01 AM daily (UTC)
Command: SubscriptionDowngradeCronJob.processPendingDowngrades()
Action: Processes PENDING_DOWNGRADE transitions due today

No configuration needed - Spring @Scheduled annotation handles it.
```

### Step 4: Application Startup

**On boot, application performs:**

1. ✅ Flyway migrations run (V1_8)
2. ✅ Spring context initialized
3. ✅ `SubscriptionInitializationMigration` verifies migration
4. ✅ Cron scheduler starts (daily at 00:01 UTC)
5. ✅ Payment webhooks ready to receive requests

**Expected log output:**
```
================================================================================
Subscription System Initialization
================================================================================
Subscription system has been initialized by Flyway migration V1_8__initialize_subscription_system.sql
The following have been created:
  ✓ Subscription Plans: FREE, TRIAL, BASIC, PROFESSIONAL, ENTERPRISE
  ✓ Plan Versions: One version per plan with pricing
  ✓ Plan Features: 7 features per plan
  ✓ Owner Subscriptions: All existing non-admin users assigned to FREE plan
  ✓ Feature Usage Counters: Initialized to 0 for all features
  ✓ Audit Trail: Migration events logged with actor=SYSTEM
================================================================================
```

### Step 5: Verify Endpoints Are Responsive

```bash
# Test owner subscription endpoint
curl -X GET "https://api.example.com/api/subscriptions/current" \
  -H "Authorization: Bearer {jwt_token}"

# Expected: 200 OK with subscription data

# Test payment validation endpoint (pre-payment)
curl -X GET "https://api.example.com/api/subscriptions/payment/validate?ownerId={id}&planVersionId={id}&price=29.99" \
  -H "Authorization: Bearer {jwt_token}"

# Expected: 200 OK with validation result
```

---

## 🎯 Frontend Deployment Steps

### Step 1: Update TypeScript Interfaces

Create types matching API responses:

```typescript
// types/subscription.ts
export interface Subscription {
  ownerSubscriptionId: string;
  planName: string;
  status: "ACTIVE" | "PENDING_DOWNGRADE" | "EXPIRED";
  pricePaid: number;
  billingCycle: "MONTHLY" | "ANNUAL";
  nextRenewalDate: string;
  features: Feature[];
}

export interface Feature {
  featureCode: string;
  featureName: string;
  limitValue: number;
  currentUsage: number;
  usagePercentage: number;
  isUnlimited: boolean;
}

export interface QuotaError {
  status: 402;
  featureCode: string;
  currentUsage: number;
  limit: number;
}
```

### Step 2: Implement UI Components

**Required components:**

1. **Subscription Status Panel**
   - Display current plan name and renewal date
   - Show days until renewal
   - Display auto-renew status
   - Action buttons: View History, Upgrade, Schedule Downgrade

2. **Feature Usage Dashboard**
   - Progress bars for each feature
   - Current usage / Limit display
   - Visual warnings at 80% usage
   - "Upgrade" button when quota near

3. **Upgrade Flow**
   - Plan comparison table (features and pricing)
   - Select billing cycle (Monthly/Annual)
   - Prorated charge calculation display
   - "Upgrade Now" button → redirect to payment

4. **Downgrade Confirmation**
   - Show current and target plan
   - Confirm next renewal date
   - "Schedule Downgrade" button
   - Show "Cancel Downgrade" option if already pending

### Step 3: Implement Error Handling

```typescript
async function createHostel(hostelData) {
  try {
    const response = await api.post('/api/hostels', hostelData);
    return response.data;
  } catch (error) {
    if (error.status === 402) {
      // Show quota exceeded UI
      showQuotaModal({
        feature: error.featureCode,
        current: error.currentUsage,
        limit: error.limit,
        action: () => redirectToUpgrade()
      });
      return;
    }
    // Handle other errors
    throw error;
  }
}
```

### Step 4: Integrate with Razorpay

```typescript
// After payment completion
function handlePaymentSuccess(response) {
  // Response contains subscription details
  const { ownerSubscriptionId, planName, nextRenewalDate } = response;
  
  // Show success message
  showNotification(`Upgraded to ${planName}. New limits active immediately!`);
  
  // Refresh subscription state
  refreshSubscription();
  
  // Redirect to dashboard
  navigate('/dashboard');
}
```

### Step 5: Update Navigation

Add subscription-related links to main menu:

```
Dashboard
├─ My Subscription          <- NEW
├─ Feature Usage            <- NEW
├─ Subscription History     <- NEW
├─ Manage Hostels
├─ Settings
└─ Logout
```

---

## 🔐 Security Deployment

### Step 1: JWT Token Configuration

Ensure JWT tokens include subscription scopes:

```json
{
  "sub": "user-id",
  "scope": "subscription:read subscription:write",
  "iat": 1629734400,
  "exp": 1629820800
}
```

### Step 2: Enable HTTPS

All subscription endpoints must be HTTPS:

```bash
# Verify SSL certificate
openssl s_client -connect api.example.com:443

# Update endpoints to HTTPS
export API_URL=https://api.example.com
```

### Step 3: Configure CORS

Allow subscription endpoints from frontend domain:

```yaml
# application.yml
cors:
  allowed-origins: 
    - https://app.example.com
    - https://dashboard.example.com
  allowed-methods: GET,POST,PUT,DELETE
  allowed-headers: Authorization,Content-Type
```

### Step 4: Set Up Rate Limiting

```yaml
# Rate limits per plan
rate-limit:
  free: 1000       # per day
  trial: 5000
  basic: 10000
  professional: 50000
  enterprise: unlimited
```

---

## 💳 Payment Gateway Setup

### Step 1: Razorpay Configuration

1. **Create Razorpay Account** (if not already done)
2. **Get API Keys** from Razorpay Dashboard:
   - Key ID: `razorpay_live_xxxxxx`
   - Key Secret: `xxxxxxxxxxxxxxxxxx`

3. **Configure Webhook**:
   - URL: `https://api.example.com/api/subscriptions/payment/success`
   - Method: POST
   - Events: `subscription.charged_successfully`, `subscription.failed`
   - Webhook Secret: Set in Razorpay dashboard

4. **Set Environment Variables**:
```bash
export RAZORPAY_KEY_ID=razorpay_live_xxxxxx
export RAZORPAY_KEY_SECRET=xxxxxxxxxxxxxxxxxx
export RAZORPAY_WEBHOOK_SECRET=webhook_xxxxxxxxx
export PAYMENT_WEBHOOK_URL=https://api.example.com/api/subscriptions/payment/success
```

### Step 2: Test Payment Flow

```bash
# 1. Create subscription request
curl -X POST "https://api.example.com/api/subscriptions/payment/validate" \
  -H "Authorization: Bearer {token}"

# 2. Simulate Razorpay webhook
curl -X POST "https://api.example.com/api/subscriptions/payment/success" \
  -H "Content-Type: application/json" \
  -d '{
    "ownerId": "550e8400-e29b-41d4-a716-446655440000",
    "planVersionId": "fd000000-0000-0000-0000-000000000001",
    "pricePaid": 29.99,
    "billingCycle": "MONTHLY",
    "paymentId": "razorpay_test_123"
  }'

# Expected: 201 Created with subscription details
```

### Step 3: Enable Test Mode

During deployment to staging:

```bash
export RAZORPAY_TEST_MODE=true
export RAZORPAY_KEY_ID=razorpay_test_xxxxxx  # Use test keys
```

Switch to production keys only after thorough testing.

---

## 📊 Monitoring & Alerting Setup

### Step 1: Application Metrics

Configure Prometheus scraping:

```yaml
# application.yml
management:
  endpoints:
    web:
      exposure:
        include: health,metrics,prometheus
  metrics:
    export:
      prometheus:
        enabled: true
```

**Key metrics to monitor:**

```
subscriptions_active_total              # Total active subscriptions
subscriptions_created_total             # Total created (counter)
subscriptions_upgraded_total            # Total upgraded
subscriptions_downgraded_total          # Total downgraded

quota_enforced_total                    # Total quota checks
quota_exceeded_total                    # Total exceeded errors
quota_usage_current{feature="HOSTELS"}  # Current usage by feature
quota_usage_limit{feature="HOSTELS"}    # Limits by feature

payment_success_total                   # Successful payments
payment_failure_total                   # Failed payments
```

### Step 2: Alerting Rules

```yaml
# prometheus-rules.yml
groups:
  - name: subscription_alerts
    rules:
      - alert: HighQuotaExceededRate
        expr: rate(quota_exceeded_total[5m]) > 10
        for: 5m
        annotations:
          summary: "High rate of quota exceeded errors"
          
      - alert: PaymentFailureRate
        expr: rate(payment_failure_total[5m]) / rate(payment_total[5m]) > 0.1
        for: 10m
        annotations:
          summary: "Payment failure rate above 10%"
          
      - alert: MigrationFailed
        expr: flyway_migrations_pending_total > 0
        for: 1m
        annotations:
          summary: "Pending database migrations detected"
```

### Step 3: Logging Configuration

```yaml
# logback.yml
logging:
  level:
    com.krunity.HostelManagment.subscription: DEBUG
    com.krunity.HostelManagment.payment: INFO
  pattern:
    console: "%d{ISO8601} [%thread] %-5level %logger{36} - %msg%n"
    file: "%d{ISO8601} [%thread] %-5level %logger{36} - %msg%n"
  file:
    name: logs/subscription-${date:yyyy-MM-dd}.log
```

---

## 🚀 Go-Live Checklist

### Pre-Launch (48 hours before)

- [ ] **Database backup**: Full backup taken
- [ ] **Code review**: All 18 modules reviewed and approved
- [ ] **Load testing**: API endpoints tested with expected load
- [ ] **Payment gateway**: Razorpay webhooks tested end-to-end
- [ ] **Documentation**: API reference and quick start reviewed
- [ ] **Team training**: Frontend, backend, and ops teams briefed
- [ ] **Rollback plan**: Documented and tested

### Launch Day (T-0)

- [ ] **Monitoring**: All dashboards and alerts active
- [ ] **Team on-call**: Incident response team ready
- [ ] **Communication**: Stakeholders notified
- [ ] **Deployment window**: 2-hour window selected (low traffic time)
- [ ] **Health checks**: All endpoints responding normally
- [ ] **Log monitoring**: Watching for errors or warnings

### During Deployment

1. **Pre-deployment (T-1 hour)**:
   - [ ] Stop application
   - [ ] Backup current database
   - [ ] Verify backup integrity

2. **Deployment (T-0)**:
   - [ ] Deploy new JAR file
   - [ ] Start application
   - [ ] Monitor startup logs for migration completion
   - [ ] Verify application health endpoint

3. **Post-deployment (T+30 min)**:
   - [ ] Verify all users have subscriptions
   - [ ] Test each API endpoint manually
   - [ ] Confirm metrics are being collected
   - [ ] Check payment webhook connectivity

### Post-Launch (Next 7 days)

- [ ] **Day 1**: Monitor for errors, watch payment flow
- [ ] **Day 2-3**: Verify scheduled downgrade cron job runs successfully
- [ ] **Day 4-7**: Observe quota enforcement in production, gather feedback

---

## 📁 New Files Deployed

### Core Modules (Already deployed Tasks 16-31)

- ✅ `SubscriptionPlan.java` - Plan model
- ✅ `SubscriptionPlanVersion.java` - Version model  
- ✅ `OwnerSubscription.java` - Owner subscription model
- ✅ `SubscriptionAuditTrail.java` - Audit model
- ✅ `SubscriptionPendingTransition.java` - Downgrade scheduling model
- ✅ All repositories (6 new repositories)
- ✅ `OwnerSubscriptionService.java` - Owner service
- ✅ `AdminSubscriptionAssignmentService.java` - Admin service
- ✅ `SubscriptionTransitionService.java` - Transition logic
- ✅ `FeatureUsageService.java` - Usage tracking
- ✅ `QuotaEnforcementAspect.java` - AOP quota enforcement
- ✅ `OwnerSubscriptionController.java` - Owner endpoints
- ✅ `AdminSubscriptionAssignmentController.java` - Admin endpoints
- ✅ `SubscriptionAuditTrailService.java` - Audit logging
- ✅ `SubscriptionPaymentService.java` - Payment handler
- ✅ `SubscriptionPaymentController.java` - Payment endpoints
- ✅ `SubscriptionDowngradeCronJob.java` - Scheduled job

### New Files (This Session - Tasks 32-33-3)

- ✅ `SubscriptionPaymentIntegrationTest.java` (11 tests)
- ✅ `QuotaEnforcementIntegrationTest.java` (12 tests)
- ✅ `SubscriptionDowngradeCronJobTest.java` (10 tests)
- ✅ `V1_8__initialize_subscription_system.sql` (Flyway migration)
- ✅ `SubscriptionInitializationMigration.java` (Verification)
- ✅ `SUBSCRIPTION_API_REFERENCE.md` (Documentation)
- ✅ `SUBSCRIPTION_QUICK_START.md` (Quick start guide)
- ✅ `SUBSCRIPTION_DEPLOYMENT_CHECKLIST.md` (This file)

### Modified Files (Quota enforcement integration)

- ✅ `HostelController.java` - Added `@QuotaLimit("HOSTELS")`
- ✅ `RoomController.java` - Added `@QuotaLimit("ROOMS")`
- ✅ `AgreementController.java` - Added `@QuotaLimit("TENANTS")` (3 endpoints)
- ✅ `GlobalExceptionHandler.java` - Added 402 error handling

---

## 📈 Success Metrics

Track these after deployment:

```
✓ All 33 integration tests passing
✓ Zero compilation errors (Maven clean package)
✓ Zero failed migrations (flyway_schema_history)
✓ All owners have active subscriptions
✓ Quota enforcement working (tested with manual over-limit attempts)
✓ Payment webhooks responding (tested with Razorpay simulator)
✓ Cron job running daily at 00:01 UTC
✓ Audit trail showing CREATED events for all owners
✓ Feature usage counters initialized at 0
✓ API endpoints responding with correct data
```

---

## 🆘 Rollback Procedure

If deployment fails:

```bash
# 1. Stop application
docker stop hostel-management-api

# 2. Restore previous database backup
psql -h localhost -U admin < db_backup_20241019.sql

# 3. Deploy previous version
docker run -d --name hostel-management-api \
  -e DB_URL=jdbc:postgresql://localhost:5432/hostel \
  -p 8080:8080 \
  hostel-management:0.0.1-PREVIOUS

# 4. Verify application is running
curl http://localhost:8080/actuator/health

# 5. Notify team of rollback
```

**Note:** Flyway migrations are immutable and cannot be rolled back. Only application code can be rolled back.

---

## 📞 Support Contacts

| Role | Contact | Availability |
|------|---------|--------------|
| Backend Lead | @backend-lead | 24/7 |
| DevOps | @devops-team | 24/7 |
| Frontend Lead | @frontend-lead | Business hours |
| Database Admin | @dba-team | 24/7 (on-call) |

---

## 📝 Sign-Off

### Development Team
- [ ] Code reviewed and approved
- [ ] All tests passing
- [ ] Documentation complete
- Date: ___________

### QA Team  
- [ ] Integration testing complete
- [ ] Load testing passed
- [ ] Payment gateway tested
- Date: ___________

### DevOps Team
- [ ] Infrastructure ready
- [ ] Monitoring configured
- [ ] Rollback procedure tested
- Date: ___________

### Product Team
- [ ] Requirements met
- [ ] Stakeholders informed
- [ ] Go-live approved
- Date: ___________

---

## 📚 Appendix: Key Resources

- **API Reference:** `SUBSCRIPTION_API_REFERENCE.md`
- **Quick Start:** `SUBSCRIPTION_QUICK_START.md`
- **Integration Tests:** `src/test/java/com/krunity/HostelManagment/service/`
- **Database Migration:** `src/main/resources/db/migration/V1_8__initialize_subscription_system.sql`
- **Architecture Docs:** See previous admin documentation

---

**Deployment Status:** READY FOR GO-LIVE ✅  
**Build Date:** 2026-09-29  
**Build Number:** 0.0.1-SNAPSHOT  
**Approvers:** [Signature Lines Above]


