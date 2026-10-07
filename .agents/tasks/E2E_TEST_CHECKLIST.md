# End-to-End Subscription Registration Test Checklist

## Prerequisites
- [ ] Backend server running on http://localhost:8080
- [ ] Frontend dev server running on http://localhost:5173
- [ ] Database has at least one subscription plan with a current version
- [ ] Razorpay test API keys configured in backend application.properties

## Test Scenario: Complete Owner Registration with Subscription Purchase

### 1. Landing Page - Plan Display
**URL:** http://localhost:5173/

**Test Steps:**
- [ ] Page loads without errors
- [ ] All subscription plans are visible (Free, Basic, Pro, Enterprise)
- [ ] Only plans with `currentVersionId != null` are shown
- [ ] Each plan displays:
  - [ ] Plan name
  - [ ] Price (monthly/yearly)
  - [ ] Feature list (comma-separated or bullet points)
  - [ ] "Choose Plan" button

**Expected Results:**
- Plans render correctly
- No "undefined" or null values visible
- Features display as readable text (not "[object Object]")

---

### 2. Plan Selection from Landing Page
**Action:** Click "Choose Pro Plan" button

**Test Steps:**
- [ ] Button click is captured
- [ ] Navigation occurs to `/register-owner`
- [ ] Selected plan data is passed via `location.state`

**Expected Results:**
- Redirects to OwnerRegistration component
- No navigation to old `/register` page
- No console errors

---

### 3. Registration Page - Step 1: Plan Selection
**URL:** http://localhost:5173/register-owner

**Test Steps:**
- [ ] Page loads successfully
- [ ] Step indicator shows "Step 1 of 3: Select Plan"
- [ ] Pre-selected plan (Pro) is highlighted/selected
- [ ] All available plans are displayed with:
  - [ ] Plan name and price
  - [ ] Features list
  - [ ] Visual selection indicator
- [ ] Billing cycle toggle (Monthly/Yearly) works
- [ ] Price updates when toggling billing cycle

**Plan Switching:**
- [ ] Click on a different plan (e.g., Basic)
- [ ] Selection updates visually
- [ ] Price reflects the new plan
- [ ] Features update to show new plan's features

**Version Details:**
- [ ] Version information displays without 500 error
- [ ] Uses `currentVersionId` from plan object
- [ ] Does not call `/api/subscriptions/plans/{planId}/versions` unnecessarily

**Expected Results:**
- All plans load correctly
- Plan switching works smoothly
- No TypeError on features rendering
- Selected plan is clearly indicated
- Continue button is enabled

---

### 4. Registration Page - Step 2: Registration Form
**Action:** Click "Continue" from Step 1

**Test Steps:**
- [ ] Progress moves to "Step 2 of 3: Registration"
- [ ] Registration form displays with fields:
  - [ ] Full Name
  - [ ] Email
  - [ ] Phone Number
  - [ ] Password
  - [ ] Confirm Password
- [ ] "Back" button returns to plan selection without losing data
- [ ] Form validation works:
  - [ ] Required fields show error if empty
  - [ ] Email format validation
  - [ ] Password strength validation
  - [ ] Passwords match validation

**Test Valid Submission:**
- [ ] Fill all fields with valid data:
  - Name: "Test Owner"
  - Email: "testowner@example.com"
  - Phone: "9876543210"
  - Password: "Test@1234"
  - Confirm Password: "Test@1234"
- [ ] Click "Continue to Payment"

**Expected Results:**
- Form validation triggers appropriately
- No console errors
- Successful validation allows progress to step 3

---

### 5. Registration Page - Step 3: Payment Checkout
**Action:** Form submits and payment order is created

**Test Steps:**
- [ ] API call to `/api/subscriptions/register` succeeds (POST)
- [ ] Response contains:
  - [ ] `ownerId`
  - [ ] `subscriptionId`
  - [ ] `token` (JWT)
- [ ] Token is stored in sessionStorage/localStorage
- [ ] API call to `/api/owner/subscription/create-payment-order` succeeds (POST)
- [ ] Request includes:
  - [ ] `subscriptionId`
  - [ ] `planId`
  - [ ] `billingCycle`
- [ ] Response contains Razorpay order details:
  - [ ] `orderId`
  - [ ] `amount`
  - [ ] `currency`
- [ ] Razorpay checkout modal opens
- [ ] Payment summary displays:
  - [ ] Selected plan name
  - [ ] Billing cycle
  - [ ] Amount to pay

**Expected Results:**
- Registration API succeeds with 200/201 status
- JWT token is received and stored
- Payment order creation succeeds
- Razorpay modal opens correctly
- No authentication errors (401/403)

---

### 6. Payment Processing
**Action:** Complete payment in Razorpay test mode

**Test Steps:**
- [ ] Razorpay modal shows test payment options
- [ ] Use test card: 4111 1111 1111 1111, any future expiry, any CVV
- [ ] Payment succeeds
- [ ] Razorpay calls success handler with:
  - [ ] `razorpay_payment_id`
  - [ ] `razorpay_order_id`
  - [ ] `razorpay_signature`

**Payment Verification:**
- [ ] API call to `/api/owner/subscription/verify-payment` succeeds (POST)
- [ ] Request includes:
  - [ ] `razorpay_payment_id`
  - [ ] `razorpay_order_id`
  - [ ] `razorpay_signature`
  - [ ] `subscriptionId`
- [ ] Response confirms payment verification
- [ ] Subscription status updates to ACTIVE in database

**Expected Results:**
- Payment completes successfully
- Verification API returns success
- Subscription is activated
- Success message displays

---

### 7. Post-Payment Redirect
**Action:** After successful payment verification

**Test Steps:**
- [ ] Success message/modal appears
- [ ] User is redirected to dashboard or appropriate page
- [ ] JWT token is still valid
- [ ] User can access authenticated endpoints

**Expected Results:**
- Smooth transition to authenticated area
- No authentication errors
- Owner can start using the platform

---

## Edge Cases & Error Handling

### No Plans Available
- [ ] API returns empty array
- [ ] UI shows "No subscription plans available" message
- [ ] No JavaScript errors

### Plan Without Current Version
- [ ] Plans without `currentVersionId` are filtered out
- [ ] Do not appear in plan selection
- [ ] No errors in console

### Features Format Variations
- [ ] Array format: `["Feature 1", "Feature 2"]` → renders correctly
- [ ] String format: `"Feature 1,Feature 2"` → splits and renders
- [ ] Object format: fallback message or skip
- [ ] Null/undefined: shows "No features available"

### Payment Failure
- [ ] Click "Cancel" in Razorpay modal
- [ ] Error message displays
- [ ] User can retry payment
- [ ] Subscription remains in PENDING state

### Network Errors
- [ ] Backend offline → shows connection error
- [ ] Slow network → shows loading indicators
- [ ] 403/401 errors → proper authentication error message

---

## Database Verification

After successful registration and payment:

### Check `owner` table:
```sql
SELECT * FROM owner WHERE email = 'testowner@example.com';
```
- [ ] Owner record exists
- [ ] Password is hashed
- [ ] `created_at` timestamp is set

### Check `owner_subscription` table:
```sql
SELECT * FROM owner_subscription WHERE owner_id = (SELECT owner_id FROM owner WHERE email = 'testowner@example.com');
```
- [ ] Subscription record exists
- [ ] `status` = 'ACTIVE'
- [ ] `start_date` is set
- [ ] `end_date` is calculated correctly (monthly/yearly)
- [ ] `plan_id` matches selected plan
- [ ] `version_id` matches current version

### Check `subscription_payment` table:
```sql
SELECT * FROM subscription_payment WHERE subscription_id = <subscription_id>;
```
- [ ] Payment record exists
- [ ] `razorpay_payment_id` is stored
- [ ] `razorpay_order_id` is stored
- [ ] `amount` matches plan price
- [ ] `status` = 'SUCCESS'
- [ ] `payment_date` is set

---

## Console Checks

### Frontend Console (Browser DevTools)
- [ ] No TypeErrors
- [ ] No null/undefined errors
- [ ] API responses logged correctly (if debug mode on)
- [ ] Razorpay script loads successfully

### Backend Console (Spring Boot)
- [ ] No NullPointerExceptions
- [ ] Payment order creation logged
- [ ] Payment verification logged
- [ ] Subscription activation logged
- [ ] No stack traces or errors

---

## Performance Checks
- [ ] Landing page loads < 2 seconds
- [ ] Plan selection step renders < 500ms
- [ ] Registration API responds < 1 second
- [ ] Payment order creation < 2 seconds
- [ ] Payment verification < 2 seconds

---

## Security Checks
- [ ] Password is not visible in network requests
- [ ] JWT token is in Authorization header (not URL)
- [ ] `/api/subscriptions/**` endpoints are public
- [ ] `/api/owner/subscription/**` endpoints require authentication
- [ ] Razorpay signature verification passes
- [ ] No sensitive data in console logs (production)

---

## Test Data Cleanup

After testing, clean up test data:
```sql
-- Delete in reverse order of foreign keys
DELETE FROM subscription_payment WHERE subscription_id IN (
    SELECT subscription_id FROM owner_subscription WHERE owner_id = (
        SELECT owner_id FROM owner WHERE email = 'testowner@example.com'
    )
);

DELETE FROM owner_subscription WHERE owner_id = (
    SELECT owner_id FROM owner WHERE email = 'testowner@example.com'
);

DELETE FROM owner WHERE email = 'testowner@example.com';
```

---

## Known Issues & Limitations
1. ✅ Fixed: Plan features rendering error (handle array/string/object formats)
2. ✅ Fixed: Plans without current version now filtered out
3. ✅ Fixed: Version details using currentVersionId directly (no 500 error)
4. ⚠️ Pending: Need test subscription plans in database to fully test
5. ⚠️ Pending: Razorpay test mode configuration

---

## Success Criteria
✅ All checklist items pass
✅ No console errors throughout the flow
✅ Payment completes successfully
✅ Subscription is activated in database
✅ User can access platform features
