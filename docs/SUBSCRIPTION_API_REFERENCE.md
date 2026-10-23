# Subscription System API Reference

## Overview

The Subscription System provides a complete subscription management solution with support for:
- **Multiple pricing tiers** (Free, Trial, Basic, Professional, Enterprise)
- **Flexible billing** (Monthly, Annual)
- **Feature quotas** (Hostels, Rooms, Tenants, Users, Storage, API calls)
- **Quota enforcement** (Hard limits preventing resource over-allocation)
- **Pro-ration** (Charge/credit for mid-cycle upgrades)
- **Scheduled downgrades** (Safe downgrades at next billing cycle)
- **Audit trails** (Complete history of all subscription changes)
- **Payment integration** (Razorpay webhook support)

---

## Base URL

```
http://localhost:8080/api/subscriptions
```

---

## Authentication

All endpoints require authentication via Bearer token in the `Authorization` header:

```
Authorization: Bearer {jwt_token}
```

---

## API Endpoints

### Owner Subscription Management

#### 1. Get Current Subscription

**Endpoint:** `GET /api/subscriptions/current`

**Description:** Retrieve the owner's active subscription details including plan, pricing, and feature limits.

**Request:**
```bash
curl -X GET "http://localhost:8080/api/subscriptions/current" \
  -H "Authorization: Bearer {token}" \
  -H "Content-Type: application/json"
```

**Response (200 OK):**
```json
{
  "ownerSubscriptionId": "550e8400-e29b-41d4-a716-446655440000",
  "planName": "Professional",
  "planSlug": "professional",
  "status": "ACTIVE",
  "pricePaid": 29.99,
  "billingCycle": "MONTHLY",
  "nextRenewalDate": "2024-11-15",
  "autoRenew": true,
  "daysUntilRenewal": 16,
  "features": [
    {
      "featureCode": "HOSTELS",
      "featureName": "Hostels",
      "limitValue": 10,
      "currentUsage": 3,
      "usagePercentage": 30
    },
    {
      "featureCode": "ROOMS",
      "featureName": "Rooms per Hostel",
      "limitValue": 50,
      "currentUsage": 28,
      "usagePercentage": 56
    }
  ]
}
```

**Status Codes:**
- `200 OK`: Subscription retrieved successfully
- `401 Unauthorized`: Invalid or missing authentication token
- `404 Not Found`: Owner has no active subscription (should not occur post-migration)

---

#### 2. Get Subscription History

**Endpoint:** `GET /api/subscriptions/history?page=0&size=10`

**Description:** Get paginated audit trail of all subscription transitions and changes.

**Query Parameters:**
- `page` (optional, default: 0): Page number (0-indexed)
- `size` (optional, default: 10): Records per page

**Request:**
```bash
curl -X GET "http://localhost:8080/api/subscriptions/history?page=0&size=5" \
  -H "Authorization: Bearer {token}"
```

**Response (200 OK):**
```json
{
  "content": [
    {
      "auditId": "660e8400-e29b-41d4-a716-446655440001",
      "transitionType": "UPGRADED",
      "fromPlan": "Basic",
      "toPlan": "Professional",
      "proratedAmount": 15.50,
      "reason": "User-initiated upgrade",
      "actor": "OWNER",
      "timestamp": "2024-10-20T14:30:00Z"
    },
    {
      "auditId": "660e8400-e29b-41d4-a716-446655440002",
      "transitionType": "CREATED",
      "fromPlan": null,
      "toPlan": "Free",
      "proratedAmount": null,
      "reason": "Initial subscription assignment via migration",
      "actor": "SYSTEM",
      "timestamp": "2024-09-29T08:15:00Z"
    }
  ],
  "totalPages": 3,
  "totalElements": 25,
  "currentPage": 0
}
```

---

#### 3. Upgrade Subscription

**Endpoint:** `POST /api/subscriptions/transitions/upgrade`

**Description:** Upgrade to a higher tier subscription. Charges prorated amount immediately and schedules next billing at upgraded rate.

**Request Body:**
```json
{
  "targetPlanId": "fc000000-0000-0000-0000-000000000001",
  "billingCycle": "MONTHLY",
  "reason": "Business expansion"
}
```

**Request:**
```bash
curl -X POST "http://localhost:8080/api/subscriptions/transitions/upgrade" \
  -H "Authorization: Bearer {token}" \
  -H "Content-Type: application/json" \
  -d '{
    "targetPlanId": "fc000000-0000-0000-0000-000000000001",
    "billingCycle": "MONTHLY",
    "reason": "Business expansion"
  }'
```

**Response (200 OK):**
```json
{
  "ownerSubscriptionId": "550e8400-e29b-41d4-a716-446655440000",
  "previousPlan": "Basic",
  "newPlan": "Professional",
  "proratedCharge": 15.50,
  "nextRenewalDate": "2024-11-15",
  "status": "ACTIVE",
  "message": "Subscription upgraded successfully. Prorated charge of $15.50 applied."
}
```

**Status Codes:**
- `200 OK`: Upgrade successful
- `400 Bad Request`: Invalid plan or same tier as current
- `402 Payment Required`: Quota limit would be exceeded
- `409 Conflict`: Duplicate tier (same plan or equivalent pricing)

---

#### 4. Schedule Downgrade

**Endpoint:** `POST /api/subscriptions/transitions/schedule-downgrade`

**Description:** Schedule a downgrade to occur at the next billing cycle. No charge, but usage will be reset at that time.

**Request Body:**
```json
{
  "targetPlanId": "cccccccc-cccc-cccc-cccc-cccccccccccc",
  "reason": "Reducing feature needs"
}
```

**Request:**
```bash
curl -X POST "http://localhost:8080/api/subscriptions/transitions/schedule-downgrade" \
  -H "Authorization: Bearer {token}" \
  -H "Content-Type: application/json" \
  -d '{
    "targetPlanId": "cccccccc-cccc-cccc-cccc-cccccccccccc",
    "reason": "Reducing feature needs"
  }'
```

**Response (200 OK):**
```json
{
  "ownerSubscriptionId": "550e8400-e29b-41d4-a716-446655440000",
  "currentPlan": "Professional",
  "scheduledPlan": "Basic",
  "scheduledDate": "2024-11-15",
  "status": "PENDING_DOWNGRADE",
  "message": "Downgrade scheduled for 2024-11-15. Your current plan remains active until then."
}
```

**Status Codes:**
- `200 OK`: Downgrade scheduled
- `400 Bad Request`: Invalid plan or not a downgrade
- `409 Conflict`: Downgrade already pending

---

#### 5. Cancel Scheduled Downgrade

**Endpoint:** `POST /api/subscriptions/transitions/cancel-downgrade`

**Description:** Cancel a previously scheduled downgrade to keep the current plan.

**Request:**
```bash
curl -X POST "http://localhost:8080/api/subscriptions/transitions/cancel-downgrade" \
  -H "Authorization: Bearer {token}"
```

**Response (200 OK):**
```json
{
  "ownerSubscriptionId": "550e8400-e29b-41d4-a716-446655440000",
  "currentPlan": "Professional",
  "status": "ACTIVE",
  "message": "Scheduled downgrade cancelled. Your subscription remains Professional."
}
```

**Status Codes:**
- `200 OK`: Downgrade cancelled
- `409 Conflict`: No pending downgrade to cancel

---

### Feature Usage & Quota Management

#### 6. Get Feature Usage

**Endpoint:** `GET /api/subscriptions/usage`

**Description:** Get current usage for all features in the subscription.

**Request:**
```bash
curl -X GET "http://localhost:8080/api/subscriptions/usage" \
  -H "Authorization: Bearer {token}"
```

**Response (200 OK):**
```json
{
  "planName": "Professional",
  "features": [
    {
      "featureCode": "HOSTELS",
      "featureName": "Hostels",
      "limitValue": 10,
      "currentUsage": 3,
      "usagePercentage": 30,
      "isUnlimited": false
    },
    {
      "featureCode": "ROOMS",
      "featureName": "Rooms per Hostel",
      "limitValue": 50,
      "currentUsage": 28,
      "usagePercentage": 56,
      "isUnlimited": false
    },
    {
      "featureCode": "STORAGE_GB",
      "featureName": "Storage (GB)",
      "limitValue": 50,
      "currentUsage": 18,
      "usagePercentage": 36,
      "isUnlimited": false
    }
  ]
}
```

**Status Codes:**
- `200 OK`: Usage retrieved successfully
- `404 Not Found`: No active subscription

---

### Payment Integration

#### 7. Payment Success Webhook

**Endpoint:** `POST /api/subscriptions/payment/success`

**Description:** Webhook endpoint called by Razorpay when a subscription payment succeeds. Creates or activates subscription based on payment details.

**Request Body (from Razorpay):**
```json
{
  "ownerId": "550e8400-e29b-41d4-a716-446655440000",
  "planVersionId": "fc000000-0000-0000-0000-000000000001",
  "pricePaid": 29.99,
  "billingCycle": "MONTHLY",
  "paymentId": "razorpay_1234567890abcd"
}
```

**Response (201 Created):**
```json
{
  "ownerSubscriptionId": "550e8400-e29b-41d4-a716-446655440000",
  "planName": "Professional",
  "status": "ACTIVE",
  "pricePaid": 29.99,
  "nextRenewalDate": "2024-11-15",
  "message": "Subscription activated successfully"
}
```

**Status Codes:**
- `201 Created`: Subscription created/activated
- `400 Bad Request`: Invalid payment data
- `409 Conflict`: Owner already has active subscription (duplicate)
- `404 Not Found`: Owner or plan version not found

---

#### 8. Payment Failure Webhook

**Endpoint:** `POST /api/subscriptions/payment/failure`

**Description:** Webhook endpoint called by Razorpay when a subscription payment fails. Logs failure for audit purposes.

**Request Body:**
```json
{
  "ownerId": "550e8400-e29b-41d4-a716-446655440000",
  "planVersionId": "fc000000-0000-0000-0000-000000000001",
  "reason": "Card declined"
}
```

**Response (200 OK):**
```json
{
  "message": "Payment failure recorded",
  "ownerId": "550e8400-e29b-41d4-a716-446655440000"
}
```

---

#### 9. Validate Payment Request

**Endpoint:** `GET /api/subscriptions/payment/validate?ownerId={id}&planVersionId={id}&price={price}`

**Description:** Validates a payment request before processing. Checks for duplicates and basic validity.

**Query Parameters:**
- `ownerId` (required): UUID of the owner
- `planVersionId` (required): UUID of the plan version
- `price` (required): Amount to charge

**Request:**
```bash
curl -X GET "http://localhost:8080/api/subscriptions/payment/validate?ownerId=550e8400-e29b-41d4-a716-446655440000&planVersionId=fc000000-0000-0000-0000-000000000001&price=29.99" \
  -H "Authorization: Bearer {token}"
```

**Response (200 OK):**
```json
{
  "isValid": true,
  "message": "Payment request is valid"
}
```

**Status Codes:**
- `200 OK`: Validation passed
- `400 Bad Request`: Invalid price or missing parameters
- `409 Conflict`: Duplicate subscription detected

---

#### 10. Check Active Subscription

**Endpoint:** `GET /api/subscriptions/payment/has-active?ownerId={id}`

**Description:** Check if owner has an active subscription (used before payment processing).

**Query Parameters:**
- `ownerId` (required): UUID of the owner

**Request:**
```bash
curl -X GET "http://localhost:8080/api/subscriptions/payment/has-active?ownerId=550e8400-e29b-41d4-a716-446655440000" \
  -H "Authorization: Bearer {token}"
```

**Response (200 OK):**
```json
{
  "hasActive": true,
  "planName": "Professional"
}
```

---

## Error Responses

### 400 Bad Request
```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Invalid billing cycle. Must be MONTHLY or ANNUAL",
  "timestamp": "2024-10-20T14:30:00Z"
}
```

### 402 Payment Required
```json
{
  "status": 402,
  "error": "Payment Required",
  "message": "Quota exceeded for feature HOSTELS. Current: 10/10",
  "featureCode": "HOSTELS",
  "currentUsage": 10,
  "limit": 10,
  "timestamp": "2024-10-20T14:30:00Z"
}
```

### 409 Conflict
```json
{
  "status": 409,
  "error": "Conflict",
  "message": "Owner already has an active subscription for this plan tier",
  "timestamp": "2024-10-20T14:30:00Z"
}
```

---

## Feature Limits by Plan

| Feature | Free | Trial | Basic | Professional | Enterprise |
|---------|------|-------|-------|--------------|------------|
| Hostels | 1 | 1 | 3 | 10 | ∞ |
| Rooms/Hostel | 5 | 10 | 20 | 50 | ∞ |
| Floors/Hostel | 2 | 5 | 10 | 20 | ∞ |
| Tenants | 10 | 50 | 100 | 500 | ∞ |
| Team Members | 2 | 5 | 10 | 25 | ∞ |
| Daily API Calls | 1,000 | 5,000 | 10,000 | 50,000 | ∞ |
| Storage (GB) | 1 | 5 | 10 | 50 | ∞ |

---

## Pricing

| Plan | Monthly | Annual | Billing |
|------|---------|--------|---------|
| Free | $0 | $0 | No renewal |
| Trial | $0 | $0 | 14-day trial |
| Basic | $9.99 | $99.99 | Monthly/Annual |
| Professional | $29.99 | $299.99 | Monthly/Annual |
| Enterprise | $99.99 | $999.99 | Custom |

---

## Subscription Status Flowchart

```
FREE PLAN (Initial)
    ↓
    └─→ ACTIVE (After migration)
        ├─→ UPGRADE → ACTIVE (new tier)
        ├─→ SCHEDULE_DOWNGRADE → PENDING_DOWNGRADE
        │   └─→ (at next renewal) → ACTIVE (downgraded tier)
        │   └─→ CANCEL_DOWNGRADE → ACTIVE (current tier)
        └─→ PAYMENT_FAILURE → (stays in current status)

Subscription States:
- ACTIVE: Current subscription is active
- PENDING_DOWNGRADE: Downgrade scheduled for next cycle
- EXPIRED: Subscription has expired (no renewal)
- SUSPENDED: Suspended due to payment failure
```

---

## Integration Examples

### Example 1: Upgrading a Subscription

```bash
# Step 1: Get current subscription
curl -X GET "http://localhost:8080/api/subscriptions/current" \
  -H "Authorization: Bearer {token}"

# Step 2: Upgrade to Professional
curl -X POST "http://localhost:8080/api/subscriptions/transitions/upgrade" \
  -H "Authorization: Bearer {token}" \
  -H "Content-Type: application/json" \
  -d '{
    "targetPlanId": "fd000000-0000-0000-0000-000000000001",
    "billingCycle": "MONTHLY",
    "reason": "Business growth"
  }'

# Response: Prorated charge of $XX.XX applied
# Usage limits updated to Professional tier
```

### Example 2: Scheduling a Downgrade

```bash
# Step 1: Schedule downgrade to Basic
curl -X POST "http://localhost:8080/api/subscriptions/transitions/schedule-downgrade" \
  -H "Authorization: Bearer {token}" \
  -H "Content-Type: application/json" \
  -d '{
    "targetPlanId": "fc000000-0000-0000-0000-000000000001",
    "reason": "Cost reduction"
  }'

# Step 2: View audit trail to confirm
curl -X GET "http://localhost:8080/api/subscriptions/history?size=5" \
  -H "Authorization: Bearer {token}"
```

### Example 3: Handling Quota Errors

When a user tries to create a resource that would exceed quota:

```bash
# Attempt to create 11th hostel (on Free plan limited to 1)
curl -X POST "http://localhost:8080/api/hostels" \
  -H "Authorization: Bearer {token}" \
  -H "Content-Type: application/json" \
  -d '{"name": "New Hostel"}'

# Response (402 Payment Required):
{
  "status": 402,
  "error": "Payment Required",
  "message": "Quota exceeded for feature HOSTELS. Current: 1/1",
  "featureCode": "HOSTELS",
  "currentUsage": 1,
  "limit": 1
}

# User should upgrade subscription:
curl -X POST "http://localhost:8080/api/subscriptions/transitions/upgrade" \
  -H "Authorization: Bearer {token}" \
  -H "Content-Type: application/json" \
  -d '{
    "targetPlanId": "cccccccc-cccc-cccc-cccc-cccccccccccc",
    "billingCycle": "MONTHLY"
  }'

# Then retry creating the hostel
```

---

## Rate Limits

API calls are tracked and limited per plan:

| Plan | Daily Limit |
|------|-------------|
| Free | 1,000 |
| Trial | 5,000 |
| Basic | 10,000 |
| Professional | 50,000 |
| Enterprise | Unlimited |

Rate limit headers in response:
```
X-RateLimit-Limit: 10000
X-RateLimit-Remaining: 9950
X-RateLimit-Reset: 1634765400
```

---

## Webhook Events

### Subscription Created
```json
{
  "event": "subscription.created",
  "timestamp": "2024-10-20T14:30:00Z",
  "data": {
    "ownerSubscriptionId": "550e8400-e29b-41d4-a716-446655440000",
    "planName": "Professional",
    "nextRenewalDate": "2024-11-15"
  }
}
```

### Subscription Upgraded
```json
{
  "event": "subscription.upgraded",
  "timestamp": "2024-10-20T14:30:00Z",
  "data": {
    "ownerSubscriptionId": "550e8400-e29b-41d4-a716-446655440000",
    "previousPlan": "Basic",
    "newPlan": "Professional",
    "proratedCharge": 15.50
  }
}
```

### Subscription Downgraded
```json
{
  "event": "subscription.downgraded",
  "timestamp": "2024-10-20T14:30:00Z",
  "data": {
    "ownerSubscriptionId": "550e8400-e29b-41d4-a716-446655440000",
    "previousPlan": "Professional",
    "newPlan": "Basic"
  }
}
```

---

## Support

For API issues or questions:
- **Documentation:** See SUBSCRIPTION_QUICK_START.md
- **Status:** Check `/api/health` for service status
- **Errors:** All endpoints return detailed error messages with HTTP status codes

---

*Last Updated: 2024-10-20*
*API Version: 1.0*


