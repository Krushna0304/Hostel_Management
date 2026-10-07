# Quick Start - Testing Subscription Registration Flow

## Prerequisites Check
- [ ] Java 17 installed
- [ ] Node.js installed
- [ ] MySQL database running
- [ ] Razorpay test API keys configured

---

## Step 1: Start Backend Server

```bash
cd "d:\Last Project\HostelManagment_Backend"
./mvnw.cmd spring-boot:run
```

**Wait for:** `Started HostelManagmentApplication in X seconds`

**Verify:** Open http://localhost:8080/actuator/health (should return `{"status":"UP"}`)

---

## Step 2: Check Database Has Plans

```sql
-- Check if subscription plans exist
SELECT sp.plan_id, sp.plan_name, sp.current_version_id
FROM subscription_plan sp
WHERE sp.is_active = true;
```

**If empty, create test plan:**
```sql
-- Create a test plan
INSERT INTO subscription_plan (plan_name, description, is_active, display_order, created_at, updated_at) 
VALUES ('Pro Plan', 'Professional plan for medium-sized hostels', true, 2, NOW(), NOW());

SET @plan_id = LAST_INSERT_ID();

-- Create a version for the plan
INSERT INTO subscription_plan_version (
    plan_id, version_number, price, billing_cycle, 
    max_hostels, max_rooms, max_tenants, 
    is_current, created_at
) VALUES (
    @plan_id, 1, 499.00, 'MONTHLY', 
    5, 50, 100, 
    true, NOW()
);

SET @version_id = LAST_INSERT_ID();

-- Link version as current
UPDATE subscription_plan 
SET current_version_id = @version_id 
WHERE plan_id = @plan_id;

-- Add features
INSERT INTO subscription_plan_version_feature (version_id, feature_name, display_order)
VALUES 
    (@version_id, 'Up to 5 hostels', 1),
    (@version_id, 'Up to 50 rooms per hostel', 2),
    (@version_id, 'Up to 100 tenants', 3),
    (@version_id, 'Payment tracking', 4),
    (@version_id, 'Basic reporting', 5),
    (@version_id, 'Email support', 6);
```

---

## Step 3: Start Frontend Dev Server

```bash
cd "d:\Last Project\HostelManagement_Frontend"
npm run dev
```

**Wait for:** `Local: http://localhost:5173/`

---

## Step 4: Test Registration Flow

### 4.1 Open Landing Page
1. Open browser: http://localhost:5173/
2. Scroll to subscription plans section
3. Verify plans are visible

### 4.2 Select a Plan
1. Click **"Choose Pro Plan"** button
2. Should navigate to: http://localhost:5173/register-owner
3. Pro plan should be pre-selected (highlighted)

### 4.3 Plan Selection Step
- [ ] Can see all available plans
- [ ] Can click different plans to switch selection
- [ ] Toggle Monthly/Yearly billing works
- [ ] Price updates when switching
- [ ] Features list displays correctly
- [ ] Click **"Continue"** button

### 4.4 Registration Form Step
1. Fill the form:
   - **Full Name:** Test Owner
   - **Email:** testowner@example.com
   - **Phone:** 9876543210
   - **Password:** Test@1234
   - **Confirm Password:** Test@1234

2. Click **"Continue to Payment"**

3. Watch browser console for:
   - Registration API call
   - Token received
   - Payment order created

### 4.5 Payment Checkout Step
1. Razorpay modal should open
2. Use test card details:
   - **Card Number:** 4111 1111 1111 1111
   - **Expiry:** Any future date (e.g., 12/25)
   - **CVV:** Any 3 digits (e.g., 123)
   - **Name:** Test User

3. Click **"Pay"**

4. Payment should succeed

5. Watch for:
   - Payment verification API call
   - Success message
   - Redirect to dashboard

---

## Step 5: Verify in Database

```sql
-- Check owner was created
SELECT * FROM owner WHERE email = 'testowner@example.com';

-- Check subscription was created
SELECT os.*, sp.plan_name 
FROM owner_subscription os
JOIN subscription_plan sp ON os.plan_id = sp.plan_id
WHERE os.owner_id = (SELECT owner_id FROM owner WHERE email = 'testowner@example.com');

-- Check payment was recorded
SELECT sp.*, os.subscription_id
FROM subscription_payment sp
JOIN owner_subscription os ON sp.subscription_id = os.subscription_id
WHERE os.owner_id = (SELECT owner_id FROM owner WHERE email = 'testowner@example.com');
```

**Expected Results:**
- Owner record exists with hashed password
- Subscription status = 'ACTIVE'
- Payment status = 'SUCCESS'
- Razorpay payment_id, order_id stored

---

## Common Issues & Quick Fixes

### Issue: Plans not showing (empty array)
**Fix:** Run the SQL script in Step 2 to create a test plan

### Issue: 403 Forbidden on /api/subscriptions/plans
**Check:** SecurityConfig should have `.requestMatchers("/api/subscriptions/**").permitAll()`

### Issue: TypeError: plan.features.split is not a function
**Fixed in:** Commit 886f300 (should not occur if using latest code)

### Issue: 500 error on versions endpoint
**Fixed in:** Commit 786a316 (now uses currentVersionId directly)

### Issue: Payment order returns null
**Fixed in:** Commit 40d2a17 (payment service properly called)

### Issue: Payment verified but subscription not activated
**Fixed in:** Commit 40d2a17 (calls handleSubscriptionPaymentSuccess)

---

## Browser Console Checks

### Should See (Success):
```
✓ Fetching subscription plans...
✓ Plans loaded: [{ planId: 1, planName: "Pro Plan", ... }]
✓ Registration successful, token received
✓ Payment order created: { orderId: "...", amount: 49900 }
✓ Payment verified successfully
✓ Subscription activated
```

### Should NOT See (Errors):
```
✗ TypeError: plan.features.split is not a function
✗ Cannot read property 'currentVersionId' of undefined
✗ 403 Forbidden
✗ 500 Internal Server Error
✗ Network Error
```

---

## Backend Console Checks

### Should See (Success):
```
INFO - Creating payment order for subscription: <id>
INFO - Payment order created successfully: <razorpay_order_id>
INFO - Verifying payment: <razorpay_payment_id>
INFO - Payment verified successfully
INFO - Activating subscription: <subscription_id>
INFO - Subscription activated successfully
```

### Should NOT See (Errors):
```
ERROR - NullPointerException
ERROR - Payment verification failed
ERROR - Razorpay signature mismatch
ERROR - Subscription not found
```

---

## Quick Cleanup (After Testing)

```sql
-- Remove test data
SET @test_owner_id = (SELECT owner_id FROM owner WHERE email = 'testowner@example.com');

DELETE FROM subscription_payment 
WHERE subscription_id IN (
    SELECT subscription_id FROM owner_subscription WHERE owner_id = @test_owner_id
);

DELETE FROM owner_subscription WHERE owner_id = @test_owner_id;
DELETE FROM owner WHERE owner_id = @test_owner_id;
```

---

## Test Result Summary

- [ ] ✅ Plans load correctly
- [ ] ✅ Plan selection works
- [ ] ✅ Plan switching works
- [ ] ✅ Registration form submits
- [ ] ✅ JWT token received
- [ ] ✅ Payment order created
- [ ] ✅ Razorpay modal opens
- [ ] ✅ Payment succeeds
- [ ] ✅ Payment verified
- [ ] ✅ Subscription activated
- [ ] ✅ Database records correct
- [ ] ✅ No console errors

---

## Time Estimate
**Total testing time:** 10-15 minutes
- Backend startup: 2-3 minutes
- Frontend startup: 1 minute
- Registration flow: 5 minutes
- Database verification: 2 minutes
- Cleanup: 1 minute

---

## Next Steps After Testing

If all tests pass:
- [ ] Test with different plans (Basic, Enterprise)
- [ ] Test yearly billing cycle
- [ ] Test payment failure scenarios
- [ ] Test form validation errors
- [ ] Test with real Razorpay account (not test mode)
- [ ] Deploy to staging environment

If tests fail:
- [ ] Check error messages in console
- [ ] Review backend logs
- [ ] Verify database schema matches code
- [ ] Check Razorpay API keys configuration
- [ ] Refer to `E2E_TEST_CHECKLIST.md` for detailed troubleshooting

---

## Support Documentation
- **Full Implementation Details:** `IMPLEMENTATION_SUMMARY.md`
- **Comprehensive Test Guide:** `E2E_TEST_CHECKLIST.md`
- **API Flow Documentation:** `COMPLETE_SUBSCRIPTION_FLOW.md`
- **Original Plan:** `subscription-reg-plan.md`
