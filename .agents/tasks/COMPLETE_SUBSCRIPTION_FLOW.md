# Complete Owner Registration & Subscription Purchase Flow

## Overview
This document explains the end-to-end flow of how an owner registers and purchases a subscription, including all API requests, their purpose, and authentication requirements.

---

## Flow Diagram

```
┌─────────────────────────────────────────────────────────────────────┐
│                         LANDING PAGE                                │
│                    http://localhost:3000/landing                    │
└──────────────────────────┬──────────────────────────────────────────┘
                           │
                           │ User browses subscription plans
                           │ displayed on the landing page
                           │
                           ▼
          ┌────────────────────────────────────────┐
          │  User clicks "Choose Pro Plan" button  │
          │  navigate('/register-owner')           │
          │  state: { selectedPlan: plan }         │
          └────────────────┬───────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│                    OWNER REGISTRATION PAGE                          │
│                 http://localhost:3000/register-owner                │
│                                                                     │
│  Component: OwnerRegistration.jsx                                   │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ On component mount (useEffect)
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│  API REQUEST #1: Fetch Subscription Plans                          │
│                                                                     │
│  GET /api/subscriptions/plans                                       │
│  Authentication: ❌ None (Public endpoint)                          │
│  Purpose: Load all active subscription plans to display             │
│  Response: List of plans with pricing, features, trial info         │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ If plan passed via state, auto-select it
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│  API REQUEST #2: Fetch Plan Versions                               │
│                                                                     │
│  GET /api/subscriptions/plans/{planId}/versions                     │
│  Authentication: ❌ None (Public endpoint)                          │
│  Purpose: Get all versions of the selected plan                     │
│  Triggered: When user selects or when plan is pre-selected          │
│  Response: List of versions with pricing, trial days, etc           │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ User reviews plan details
                           │ and clicks "Continue"
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│                    STEP 2: REGISTRATION FORM                        │
│                                                                     │
│  User enters:                                                       │
│  - Display Name (Hostel name)                                       │
│  - Username (unique)                                                │
│  - Phone Number (10 digits)                                         │
│  - Password + Confirm Password                                      │
│  - Billing Cycle (MONTHLY/ANNUAL)                                   │
│                                                                     │
│  Selected Plan: Displayed (non-editable)                            │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ User clicks "Continue"
                           │ Form validation passes
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│  API REQUEST #3: Register Owner with Subscription                  │
│                                                                     │
│  POST /api/subscriptions/register                                   │
│  Authentication: ❌ None (Public endpoint)                          │
│  Purpose: Create owner user + subscription record                   │
│                                                                     │
│  Request Body:                                                      │
│  {                                                                  │
│    "displayName": "My Hostel",                                      │
│    "username": "myuser",                                            │
│    "password": "securepass123",                                     │
│    "phoneNumber": "9876543210",                                     │
│    "versionId": "uuid-of-selected-version",                         │
│    "billingCycle": "MONTHLY"                                        │
│  }                                                                  │
│                                                                     │
│  Backend Processing:                                                │
│  1. Validate username uniqueness                                    │
│  2. Validate phone uniqueness                                       │
│  3. Hash password                                                   │
│  4. Create User with OWNER role                                     │
│  5. Seed default cash payment OTP settings                          │
│  6. Determine subscription type:                                    │
│     - FREE plan → Create ACTIVE subscription                        │
│     - PAID + trial → Create TRIAL subscription                      │
│     - PAID + no trial → Create PENDING_PAYMENT subscription         │
│  7. Save subscription                                               │
│  8. Log audit trail                                                 │
│                                                                     │
│  Response:                                                          │
│  {                                                                  │
│    "success": true,                                                 │
│    "data": {                                                        │
│      "userId": "uuid",                                              │
│      "username": "myuser",                                          │
│      "subscriptionStatus": "ACTIVE|TRIAL|PENDING_PAYMENT",          │
│      "paymentRequired": true/false,                                 │
│      "orderId": null,  // null at registration                      │
│      "razorpayKey": null,                                           │
│      "nextStep": "DASHBOARD|TRIAL_ACTIVE|PAYMENT"                   │
│    }                                                                │
│  }                                                                  │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ Frontend checks paymentRequired
                           │
                ┌──────────┴──────────┐
                │                     │
                ▼                     ▼
        paymentRequired        paymentRequired
           = false                = true
                │                     │
                │                     │
                ▼                     ▼
    ┌──────────────────┐   ┌─────────────────────┐
    │   FREE PLAN or   │   │   PAID PLAN         │
    │   TRIAL PLAN     │   │   (No Trial)        │
    │                  │   │                     │
    │ Redirect to      │   │ Move to Step 3      │
    │ /login           │   │ Payment Checkout    │
    │                  │   │                     │
    │ Show success:    │   │                     │
    │ "Registration    │   │                     │
    │  successful!     │   │                     │
    │  Please login"   │   │                     │
    └──────────────────┘   └──────────┬──────────┘
                                      │
                                      │ User must login first
                                      │ to complete payment
                                      │
                                      ▼
┌─────────────────────────────────────────────────────────────────────┐
│                           LOGIN                                     │
│                                                                     │
│  POST /users/login                                                  │
│  Authentication: ❌ None (Public endpoint)                          │
│                                                                     │
│  Request:                                                           │
│  {                                                                  │
│    "username": "myuser",                                            │
│    "password": "securepass123"                                      │
│  }                                                                  │
│                                                                     │
│  Backend checks:                                                    │
│  1. User exists and password matches                                │
│  2. User role = OWNER                                               │
│  3. Check subscription status via checkAccess()                     │
│  4. If PENDING_PAYMENT → Allow login                                │
│  5. Generate JWT token                                              │
│                                                                     │
│  Response:                                                          │
│  {                                                                  │
│    "token": "jwt-token-here",                                       │
│    "subscriptionStatus": "PENDING_PAYMENT",                         │
│    "paymentRequired": true                                          │
│  }                                                                  │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ Frontend detects paymentRequired=true
                           │ Redirect to payment page
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│                    STEP 3: PAYMENT CHECKOUT                         │
│                                                                     │
│  Component: SubscriptionCheckout (inside OwnerRegistration.jsx)     │
│  User is now authenticated with JWT token                           │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ On component mount
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│  API REQUEST #4: Create Payment Order                              │
│                                                                     │
│  POST /api/owner/subscription/create-payment-order                  │
│  Authentication: ✅ Required (JWT token with OWNER role)            │
│  Purpose: Create Razorpay payment order                             │
│                                                                     │
│  Request Body:                                                      │
│  {                                                                  │
│    "versionId": "uuid-of-version",                                  │
│    "billingCycle": "MONTHLY",                                       │
│    "couponCode": null                                               │
│  }                                                                  │
│                                                                     │
│  Backend Processing:                                                │
│  1. Get ownerId from JWT token (ApplicationContext.getUser())       │
│  2. Fetch version from DB                                           │
│  3. Calculate amount based on billing cycle:                        │
│     - ANNUAL → version.priceAnnually                                │
│     - MONTHLY → version.priceMonthly                                │
│  4. Get owner's Razorpay credentials (or use default)               │
│  5. Create Razorpay order:                                          │
│     - amount: calculated price * 100 (convert to paise)             │
│     - currency: "INR"                                               │
│     - receipt: "SUB-{versionId-first-32-chars}"                     │
│  6. Return order details                                            │
│                                                                     │
│  Response:                                                          │
│  {                                                                  │
│    "orderId": "order_xxxxx",                                        │
│    "amount": 199900,  // in paise                                   │
│    "currency": "INR",                                               │
│    "razorpayKey": "rzp_test_xxxxx"                                  │
│  }                                                                  │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ Frontend receives order details
                           │ Initialize Razorpay checkout
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│                    RAZORPAY PAYMENT GATEWAY                         │
│                                                                     │
│  Frontend calls:                                                    │
│  const rzp = new Razorpay({                                         │
│    key: razorpayKey,                                                │
│    amount: amount,                                                  │
│    currency: "INR",                                                 │
│    order_id: orderId,                                               │
│    handler: handlePaymentSuccess                                    │
│  })                                                                 │
│  rzp.open()                                                         │
│                                                                     │
│  User completes payment on Razorpay checkout page                   │
│  - Enters card details                                              │
│  - Completes 3D secure                                              │
│  - Payment processed                                                │
│                                                                     │
│  Razorpay returns:                                                  │
│  {                                                                  │
│    razorpay_payment_id: "pay_xxxxx",                                │
│    razorpay_order_id: "order_xxxxx",                                │
│    razorpay_signature: "signature_hash"                             │
│  }                                                                  │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ Payment successful
                           │ Razorpay callback triggers
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│  API REQUEST #5: Verify Payment & Activate Subscription            │
│                                                                     │
│  POST /api/owner/subscription/verify-payment                        │
│  Authentication: ✅ Required (JWT token with OWNER role)            │
│  Purpose: Verify Razorpay signature + Activate subscription         │
│                                                                     │
│  Request Body:                                                      │
│  {                                                                  │
│    "orderId": "order_xxxxx",                                        │
│    "paymentId": "pay_xxxxx",                                        │
│    "signature": "signature_hash",                                   │
│    "versionId": "uuid-of-version",                                  │
│    "billingCycle": "MONTHLY"                                        │
│  }                                                                  │
│                                                                     │
│  Backend Processing:                                                │
│  1. Get ownerId from JWT token                                      │
│  2. Fetch version to get pricing                                    │
│  3. Get owner's payment gateway                                     │
│  4. Verify Razorpay signature:                                      │
│     expected_signature = hmac_sha256(                               │
│       secret_key,                                                   │
│       orderId + "|" + paymentId                                     │
│     )                                                               │
│     if (expected_signature == signature) → verified                 │
│                                                                     │
│  5. If verified, call handleSubscriptionPaymentSuccess():           │
│     a. Find subscription with status=PENDING_PAYMENT                │
│     b. Update subscription:                                         │
│        - status = ACTIVE                                            │
│        - pricePaid = calculated amount                              │
│        - startDate = now                                            │
│        - endDate = now + billing cycle                              │
│        - nextRenewalDate = calculated                               │
│        - autoRenew = true                                           │
│     c. Lock version (version.isLocked = true)                       │
│     d. Initialize features (stub for now)                           │
│     e. Initialize usage tracking (stub for now)                     │
│     f. Log audit trail                                              │
│                                                                     │
│  Response:                                                          │
│  {                                                                  │
│    "verified": true,                                                │
│    "message": "Payment verified successfully"                       │
│  }                                                                  │
└─────────────────────────────────────────────────────────────────────┘
                           │
                           │ Payment verified & subscription activated
                           │
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│                      SUCCESS REDIRECT                               │
│                                                                     │
│  Frontend redirects to:                                             │
│  /login with success message                                        │
│  "Payment successful! Your subscription is active. Please sign in." │
│                                                                     │
│  Owner logs in again (or stays logged in)                           │
│  Redirects to Owner Dashboard                                       │
└─────────────────────────────────────────────────────────────────────┘
```

---

## API Endpoints Summary

### 1. Fetch Subscription Plans (Public)
```
GET /api/subscriptions/plans
Auth: ❌ None
Purpose: Display available plans on landing/registration page
When: Component mount on OwnerRegistration.jsx
```

### 2. Fetch Plan Versions (Public)
```
GET /api/subscriptions/plans/{planId}/versions
Auth: ❌ None
Purpose: Get version details for selected plan
When: Plan is selected or pre-selected
```

### 3. Register Owner (Public)
```
POST /api/subscriptions/register
Auth: ❌ None
Purpose: Create owner user + subscription
When: User submits registration form
```

### 4. Create Payment Order (Authenticated)
```
POST /api/owner/subscription/create-payment-order
Auth: ✅ JWT Token (OWNER role required)
Purpose: Create Razorpay payment order
When: After login, before payment gateway opens
```

### 5. Verify Payment (Authenticated)
```
POST /api/owner/subscription/verify-payment
Auth: ✅ JWT Token (OWNER role required)
Purpose: Verify payment signature + Activate subscription
When: After successful Razorpay payment
```

---

## Subscription State Machine

```
REGISTRATION
    │
    ├── FREE PLAN
    │   └─→ status = ACTIVE
    │       └─→ No payment needed
    │           └─→ Redirect to login
    │
    ├── PAID PLAN + TRIAL
    │   └─→ status = TRIAL
    │       └─→ No payment needed
    │           └─→ Redirect to login
    │
    └── PAID PLAN + NO TRIAL
        └─→ status = PENDING_PAYMENT
            └─→ Payment required
                └─→ Login
                    └─→ Create payment order
                        └─→ Razorpay checkout
                            └─→ Verify payment
                                └─→ status = ACTIVE
                                    └─→ Redirect to dashboard
```

---

## Security Configuration

### Public Endpoints (No Auth Required)
```java
.requestMatchers("/api/subscriptions/**").permitAll()
```
This permits:
- `/api/subscriptions/plans` - Get all plans
- `/api/subscriptions/plans/{planId}/versions` - Get plan versions
- `/api/subscriptions/register` - Register owner

### Protected Endpoints (Auth Required)
```java
.requestMatchers("/api/owner/subscription/**").authenticated()
```
This protects:
- `/api/owner/subscription/create-payment-order` - OWNER role
- `/api/owner/subscription/verify-payment` - OWNER role

---

## Data Flow

### 1. Plan Selection
```
Landing Page
    ↓
User clicks "Choose Pro Plan"
    ↓
navigate('/register-owner', { state: { selectedPlan: plan } })
    ↓
OwnerRegistration receives plan in location.state
    ↓
Auto-select plan, fetch versions
```

### 2. Registration
```
User fills form
    ↓
Submit registration
    ↓
Backend creates User + Subscription
    ↓
Returns subscriptionStatus + paymentRequired
    ↓
Frontend routes based on response
```

### 3. Payment (if required)
```
User logs in
    ↓
LoginResponse shows paymentRequired=true
    ↓
Frontend redirects to payment page
    ↓
Create payment order
    ↓
Open Razorpay
    ↓
Complete payment
    ↓
Verify payment
    ↓
Activate subscription
    ↓
Redirect to dashboard
```

---

## Why These Requests?

### Why fetch plans on registration page?
- **User might refresh the page** → Need to reload plan data
- **User might navigate directly to /register-owner** → No plan in state
- **User might select a different plan** → Need full list to show options
- **User needs to see pricing/features** → Plans must be fetched from API

### Why fetch plan versions?
- **Each plan can have multiple versions** → Need to know which to use
- **Versions have different pricing** → Monthly vs Annual
- **Versions have trial days** → Need to show this to user
- **Backend needs versionId** → Not planId, for registration

### Why is registration public?
- **New users don't have accounts** → Can't authenticate
- **No token exists yet** → Must be public endpoint
- **Landing page is public** → Registration must also be public

### Why is payment order creation protected?
- **Owner must exist in DB** → Needs to be authenticated
- **Owner-specific Razorpay keys** → Need to identify owner
- **Security** → Prevent anonymous payment order creation
- **Audit trail** → Track which owner created order

### Why is payment verification protected?
- **Subscription activation** → Must know which owner
- **Update existing subscription** → Need owner context
- **Security** → Verify signature with owner's keys
- **Prevent fraud** → Only owner can activate their subscription

---

## Error Scenarios

### 1. Plans Not Loading (403 Forbidden)
**Problem**: `/api/subscriptions/plans` returns 403
**Cause**: Endpoint not public in SecurityConfig
**Solution**: Add `.requestMatchers("/api/subscriptions/**").permitAll()`

### 2. Username Already Exists
**Problem**: Registration fails
**Response**: `{ "username": "Username already taken" }`
**Frontend**: Shows error under username field

### 3. Payment Verification Fails
**Problem**: Signature mismatch
**Response**: `{ "verified": false }`
**Frontend**: Shows error, allows retry

### 4. Subscription Not Found
**Problem**: No PENDING_PAYMENT subscription
**Cause**: Owner already activated or never registered
**Response**: NotFoundException

---

## Testing Checklist

- [ ] Landing page loads plans correctly
- [ ] Click "Choose Pro Plan" navigates to registration with plan pre-selected
- [ ] Registration page loads plans (both via state and API)
- [ ] Plan versions are fetched when plan is selected
- [ ] FREE plan registration completes without payment
- [ ] TRIAL plan registration completes without payment
- [ ] PAID plan registration creates PENDING_PAYMENT subscription
- [ ] Login with PENDING_PAYMENT allows access
- [ ] Payment order creation works (requires login)
- [ ] Razorpay checkout opens correctly
- [ ] Payment verification activates subscription
- [ ] Owner can access dashboard after activation

---

## Frontend Components

- **Landing.jsx**: Displays plans, "Choose Plan" button
- **OwnerRegistration.jsx**: Main registration flow
  - Step 1: Plan selection
  - Step 2: Registration form
  - Step 3: Payment checkout (if needed)
- **Login.jsx**: Login page that checks payment status
- **Dashboard**: Owner dashboard (post-activation)

---

## Backend Services

- **SubscriptionService**: Registration logic, plan fetching
- **PaymentService**: Payment order creation, verification
- **SubscriptionPaymentService**: Subscription activation, state transitions
- **UserService**: Login, authentication, subscription access check

---

This completes the comprehensive flow documentation!
