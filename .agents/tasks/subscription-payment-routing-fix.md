# Subscription Payment Routing Fix

## Problem

The subscription payment flow was incorrectly routing payments to the **hostel owner's Razorpay account** instead of the **admin's Razorpay account**.

### Current (Incorrect) Behavior:
- Tenant payments → Hostel Owner's Razorpay ✓ (Correct)
- Owner subscription payments → Owner's Razorpay ✗ (Wrong)

### Should Be:
- Tenant payments → Hostel Owner's Razorpay ✓ (Correct)
- Owner subscription payments → Admin's Razorpay ✓ (SaaS Platform Fee)

## Why This Matters

The platform (Krunity) is a **SaaS (Software-as-a-Service)** offering where:
- **Admin** charges hostel owners a subscription fee to use the platform
- **Owners** charge tenants for room rent, utilities, etc.

These are two separate revenue streams:
1. **Admin Revenue**: Subscription platform fees → Must go to admin's Razorpay
2. **Owner Revenue**: Tenant payments (rent, electricity, etc.) → Goes to owner's Razorpay

Mixing them defeats the business model.

## The Fix

### File: `PaymentService.java`

Changed two methods to use **admin's default Razorpay** instead of owner's credentials:

#### 1. `createSubscriptionPaymentOrder()` (Line 328-345)

**Before:**
```java
// WRONG - uses owner's Razorpay credentials
PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);
```

**After:**
```java
// RIGHT - uses admin's Razorpay credentials (SaaS platform fee)
PaymentGateway gateway = defaultPaymentGateway;
```

#### 2. `verifySubscriptionPayment()` (Line 352-387)

**Before:**
```java
// WRONG - uses owner's Razorpay credentials
PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);
```

**After:**
```java
// RIGHT - uses admin's Razorpay credentials (SaaS platform fee)
PaymentGateway gateway = defaultPaymentGateway;
```

## Payment Flow After Fix

```
Owner Registration
    ↓
Select Subscription Plan (PENDING_PAYMENT state)
    ↓
Owner Logs In (with PENDING_PAYMENT flag)
    ↓
POST /api/owner/subscription/create-payment-order
    → Calls: PaymentService.createSubscriptionPaymentOrder()
    → Uses: defaultPaymentGateway (ADMIN's Razorpay)
    → Returns: Order ID from Admin's Razorpay account
    ↓
Frontend: Razorpay Checkout (shows Admin's account)
    ↓
Owner enters payment details
    ↓
Razorpay processes payment to ADMIN's account
    ↓
POST /api/owner/subscription/verify-payment
    → Calls: PaymentService.verifySubscriptionPayment()
    → Verifies: Using defaultPaymentGateway (ADMIN's Razorpay)
    → On Success: SubscriptionPaymentService.handleSubscriptionPaymentSuccess()
    → Subscription status: PENDING_PAYMENT → ACTIVE
    ↓
Owner has active subscription (paid admin's SaaS fee)
```

## When Owner's Razorpay IS Used

Owner's Razorpay credentials are still used for:
- **Tenant room rent payments** → Agreement acceptance with online payment
- **Utility bill payments** (electricity, etc.)
- **Installment payments**
- **Other charges** (maintenance, services, etc.)

These go through `PaymentService.getPaymentGatewayForOwner(ownerId)` and are unaffected by this fix.

## Verification

✅ Code compiles without errors  
✅ No other changes needed  
✅ Business logic now correct: Admin collects SaaS subscription fees  
✅ Owner's Razorpay still used for tenant payments  

## Testing Recommendations

1. **Unit Test**: Mock `defaultPaymentGateway.createOrder()` and verify it's called for subscription orders
2. **Integration Test**: Register owner → create order → verify Razorpay order belongs to admin account
3. **Manual Test**: 
   - Register new owner with paid subscription plan
   - Create payment order
   - Check Razorpay dashboard: order appears in **admin's account**, not owner's
   - Complete payment verification
   - Verify subscription activates

## Files Changed

- `PaymentService.java` - 2 method fixes
