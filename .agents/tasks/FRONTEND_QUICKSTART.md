# Frontend Subscription Flow - Quick Start Guide

## What Was Implemented

Complete end-to-end frontend for subscription registration and payment, complementing the backend API.

## Files Added

```
src/
├── services/
│   └── subscriptionService.js          (NEW - API service for subscriptions)
├── pages/Auth/
│   ├── OwnerRegistration.jsx          (NEW - 3-step registration with plans & payment)
│   └── OwnerRegistration.css          (NEW - Styling for registration flow)
```

## Files Modified

```
src/
├── App.jsx                             (MODIFIED - Added /register-owner route)
├── pages/Public/Landing.jsx            (MODIFIED - Updated CTAs to /register-owner)
└── services/paymentService.js          (MODIFIED - Added subscription payment methods)
```

## How to Access

### For New Hostel Owners:
1. Navigate to home page or `/landing`
2. Click **"Choose Plan & Register"** button
3. Complete the 3-step flow:
   - **Step 1**: Select subscription plan
   - **Step 2**: Enter registration details
   - **Step 3**: Complete payment (if required)

### Direct URL:
- **Main registration**: `http://localhost:3000/register-owner`

## User Journey

### FREE PLAN
```
Landing
  ↓
Select Plan (FREE)
  ↓
Enter Details (Name, Username, Phone, Password)
  ↓
✅ Registration Complete
  ↓
Redirect to Login
```

### PAID PLAN WITH TRIAL
```
Landing
  ↓
Select Plan (PAID + Trial)
  ↓
Enter Details
  ↓
✅ Registration Complete (Trial Activated)
  ↓
Redirect to Login
```

### PAID PLAN WITHOUT TRIAL
```
Landing
  ↓
Select Plan (PAID)
  ↓
Enter Details
  ↓
💳 Payment Checkout
  ↓
Razorpay Gateway
  ↓
✅ Payment Successful
  ↓
✅ Subscription Activated
  ↓
Redirect to Login
```

## Key Components

### OwnerRegistration.jsx - Multi-Step Form
- **Step 1: Plan Selection**
  - Browse all subscription plans
  - View pricing (monthly/annual)
  - See trial information
  - Shows annual savings %

- **Step 2: Registration**
  - Hostel display name
  - Username (unique)
  - Phone number (10 digits)
  - Billing cycle selector
  - Strong password requirements
  - Password confirmation

- **Step 3: Payment** (if needed)
  - Order summary
  - Amount display
  - Razorpay integration
  - Payment verification

### subscriptionService.js - API Layer
```javascript
// Register with subscription
subscriptionService.registerOwnerWithSubscription(data)

// Create payment order
subscriptionService.createPaymentOrder(data)

// Verify payment
subscriptionService.verifyPayment(data)

// Fetch plans
subscriptionService.getSubscriptionPlans()

// Fetch plan versions
subscriptionService.getSubscriptionPlanVersions(planId)
```

## Form Validation

All fields are validated before submission:
- Display Name: Required, non-empty
- Username: Required, min 3 chars, unique
- Phone: Required, exactly 10 digits
- Password: Required, min 8 chars
- Confirm Password: Must match password
- Billing Cycle: Required (MONTHLY/ANNUAL)
- Plan Selection: Required

Backend provides additional validation on server-side.

## Payment Flow

1. **Order Creation**
   - Calculate amount based on billing cycle
   - Get owner's Razorpay credentials
   - Create order via backend API

2. **Payment Gateway**
   - Initialize Razorpay with order details
   - Customer completes payment
   - Razorpay returns payment ID & signature

3. **Verification**
   - Send payment details to backend
   - Backend verifies Razorpay signature
   - Subscription activated if verified
   - Redirect to login

## Error Handling

- **Network Errors**: Displayed as alerts with retry option
- **Validation Errors**: Field-level error messages
- **Username/Phone Conflicts**: Server error message displayed
- **Payment Failures**: Can retry payment
- **Invalid Plan**: Prevents progression

## Responsive Design

Works seamlessly on:
- ✅ Desktop (1920x1080)
- ✅ Tablet (768px)
- ✅ Mobile (375px+)

Plan cards stack vertically on mobile, form fields adjust spacing.

## Session Management

- Temporary registration data stored in sessionStorage
- Cleared after successful registration
- No sensitive data stored locally

## Razorpay Integration

**Required**: Razorpay account with:
- API Key ID (public)
- API Key Secret (backend only)

**Environment Variables**:
```env
REACT_APP_RAZORPAY_KEY_ID=rzp_test_xxxxx
REACT_APP_API_BASE_URL=http://localhost:8080
```

## Troubleshooting

### Plans not loading?
- Check backend is running on port 8080
- Verify `/api/subscriptions/plans` endpoint
- Check browser console for CORS errors

### Payment gateway not opening?
- Verify Razorpay script loaded (check Network tab)
- Check `REACT_APP_RAZORPAY_KEY_ID` environment variable
- Verify backend returns orderId and razorpayKey

### Registration fails?
- Check all form fields are valid
- Username must be unique (check backend)
- Phone must be 10 digits
- Password must be 8+ chars

### Can't redirect after payment?
- Check network request completed successfully
- Verify payment signature verification in backend
- Check browser console for JavaScript errors

## Testing Credentials

For Razorpay test mode, use:
- **Card**: 4111 1111 1111 1111
- **CVV**: 123
- **Expiry**: Any future date

## Next Steps

After successful registration:
1. User redirected to login page
2. Sign in with username and password
3. Access owner dashboard
4. View subscription details
5. Manage hostels, tenants, payments

## Support

For issues:
1. Check browser console for errors
2. Verify all backend endpoints are accessible
3. Check network requests in DevTools
4. Review backend logs for API errors
5. Verify Razorpay configuration

## Architecture

```
User Input
    ↓
React Components (OwnerRegistration.jsx)
    ↓
subscriptionService (API client)
    ↓
apiClient (HTTP requests with auth)
    ↓
Backend API
    ↓
Database
```

Clean separation of concerns with:
- UI in React components
- API calls in dedicated service
- Error handling at each layer
- Proper HTTP status codes
- JSON request/response

---

**Status**: ✅ Complete and ready for testing

**Backend Required**: Yes, ensure backend server is running on port 8080

**Database**: Uses existing HostelManagement database with subscription tables
