# ADMIN DASHBOARD - DETAILED API REFERENCE

**Document Status**: API Specification (Pre-Implementation)  
**Version**: 1.0  

---

## API ENDPOINT REFERENCE

All endpoints use **JWT Bearer Token** authentication and prefix `/admin/`

### Response Format (Standardized)

**Success Response**
```json
{
  "success": true,
  "data": { /* response data */ },
  "timestamp": "2026-09-15T10:30:00Z"
}
```

**Paginated Response**
```json
{
  "success": true,
  "data": [
    { /* item 1 */ },
    { /* item 2 */ }
  ],
  "pagination": {
    "page": 1,
    "pageSize": 20,
    "totalItems": 150,
    "totalPages": 8,
    "hasNext": true,
    "hasPrev": false
  },
  "timestamp": "2026-09-15T10:30:00Z"
}
```

**Error Response**
```json
{
  "success": false,
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Invalid parameters",
    "details": { /* validation details */ }
  },
  "timestamp": "2026-09-15T10:30:00Z"
}
```

---

## 1. DASHBOARD API

### 1.1 Get System Metrics
```
GET /admin/dashboard/metrics

Query Parameters:
  - None

Response: AdminDashboardMetricsDto
{
  "totalUsers": 1250,
  "totalOwners": 45,
  "activeOwners": 42,
  "totalTenants": 1100,
  "activeTenants": 1050,
  "totalRevenue": "50000000.00",
  "collectedRevenue": "47500000.00",
  "pendingRevenue": "2500000.00",
  "overdueAmount": "500000.00",
  "avgOccupancyRate": 87.5,
  "pendingTickets": 12,
  "failedPayments": 8,
  "expiringSoon": 5
}
```

### 1.2 Get Revenue Trend Chart
```
GET /admin/dashboard/revenue-chart

Query Parameters:
  - period: "daily" | "weekly" | "monthly" | "yearly" (default: "monthly")
  - months: number of periods to fetch (default: 6)

Response:
{
  "period": "monthly",
  "data": [
    { "date": "2026-04-01", "revenue": "8000000.00", "collected": "7600000.00" },
    { "date": "2026-05-01", "revenue": "8500000.00", "collected": "8100000.00" },
    ...
  ]
}
```

### 1.3 Get User Growth Chart
```
GET /admin/dashboard/user-growth-chart

Query Parameters:
  - months: number of months (default: 6)

Response:
{
  "data": [
    { "month": "2026-04", "owners": 40, "tenants": 950, "total": 990 },
    { "month": "2026-05", "owners": 42, "tenants": 1000, "total": 1042 },
    ...
  ]
}
```

### 1.4 Get Collection Status
```
GET /admin/dashboard/collection-status

Response:
{
  "collected": 47500000.00,
  "pending": 2500000.00,
  "overdue": 500000.00,
  "total": 50500000.00,
  "collectionRate": 94.0
}
```

### 1.5 Get Top Owners
```
GET /admin/dashboard/top-owners

Query Parameters:
  - metric: "revenue" | "tenants" | "hostels" (default: "revenue")
  - limit: number of top results (default: 5)

Response:
{
  "metric": "revenue",
  "data": [
    {
      "ownerId": "uuid",
      "displayName": "Owner Name",
      "value": "5000000.00",
      "unit": "Revenue in INR"
    },
    ...
  ]
}
```

### 1.6 Get Quick Action Items
```
GET /admin/dashboard/pending-items

Response:
{
  "openTickets": 12,
  "failedPayments": 8,
  "expiringSoon": 5,
  "suspendedOwners": 2,
  "lockedUsers": 3
}
```

---

## 2. OWNER MANAGEMENT API

### 2.1 List All Owners
```
GET /admin/owners

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20, max: 100)
  - search: string (searches in name, username, phone)
  - status: "ACTIVE" | "SUSPENDED" | "DEACTIVATED" (optional)
  - tier: "STARTER" | "PROFESSIONAL" | "ENTERPRISE" (optional)
  - sortBy: "name" | "createdAt" | "revenue" (default: "createdAt")
  - sortDirection: "ASC" | "DESC" (default: "DESC")
  - createdFrom: ISO date (optional)
  - createdTo: ISO date (optional)

Response: PaginatedAdminResponse<OwnerProfileAdminDto>
```

### 2.2 Get Owner Details
```
GET /admin/owners/{ownerId}

Path Parameters:
  - ownerId: UUID

Response: OwnerProfileAdminDto
{
  "ownerId": "uuid",
  "displayName": "Arun Kumar",
  "username": "arun_kumar",
  "phoneNumber": "9876543210",
  "subscriptionTier": "PROFESSIONAL",
  "isActive": true,
  "hostelCount": 3,
  "tenantCount": 45,
  "monthlyRevenue": "150000.00",
  "totalRevenue": "2500000.00",
  "lastActivityAt": "2026-09-15T08:30:00Z",
  "createdAt": "2025-01-10T10:00:00Z",
  "suspensionReason": null,
  "suspendedAt": null
}
```

### 2.3 Get Owner Statistics
```
GET /admin/owners/{ownerId}/statistics

Response: OwnerStatisticsDto
{
  "totalHostels": 3,
  "totalRooms": 45,
  "occupiedRooms": 38,
  "occupancyRate": 84.44,
  "totalTenants": 45,
  "activeTenants": 42,
  "monthlyRevenue": "150000.00",
  "collectionRate": 92.5,
  "overduePayments": 3,
  "overdueAmount": "45000.00",
  "activeAgreements": 42,
  "settledAgreements": 185,
  "pendingPayments": 5
}
```

### 2.4 Get Owner Hostels
```
GET /admin/owners/{ownerId}/hostels

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)

Response: PaginatedAdminResponse<HostelResponseDto>
```

### 2.5 Get Owner Payment History
```
GET /admin/owners/{ownerId}/payment-history

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - status: "COMPLETED" | "PENDING" | "FAILED" (optional)
  - dateFrom: ISO date (optional)
  - dateTo: ISO date (optional)

Response: PaginatedAdminResponse<AdminPaymentDto>
```

### 2.6 Update Owner Subscription
```
PUT /admin/owners/{ownerId}/subscription

Request Body:
{
  "tier": "ENTERPRISE",
  "extendMonths": 12
}

Response: OwnerSubscriptionDto
{
  "subscriptionId": "uuid",
  "tier": "ENTERPRISE",
  "startDate": "2026-09-15",
  "endDate": "2027-09-15",
  "isActive": true,
  "features": {
    "smsRemindersEnabled": true,
    "emailRemindersEnabled": true,
    "customTemplatesEnabled": true,
    "maxHostels": 100,
    "maxTenants": 1000
  }
}
```

### 2.7 Suspend Owner
```
POST /admin/owners/{ownerId}/suspend

Request Body:
{
  "reason": "Excessive failed payments",
  "suspendDays": 30
}

Response: { "success": true, "message": "Owner suspended for 30 days" }
```

### 2.8 Reactivate Owner
```
POST /admin/owners/{ownerId}/reactivate

Response: { "success": true, "message": "Owner reactivated" }
```

### 2.9 Get Owner Audit Log
```
GET /admin/owners/{ownerId}/audit-log

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)

Response: PaginatedAdminResponse<AdminAuditLogDto>
```

---

## 3. HOSTEL MANAGEMENT API

### 3.1 List All Hostels
```
GET /admin/hostels

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - search: string (searches name, address, owner)
  - ownerId: UUID (filter by owner, optional)
  - city: string (optional)
  - sortBy: "name" | "createdAt" | "occupancy"
  - sortDirection: "ASC" | "DESC"

Response: PaginatedAdminResponse<HostelResponseDto>
```

### 3.2 Get Hostel Details
```
GET /admin/hostels/{hostelId}

Response: HostelResponseDto
{
  "hostelId": "uuid",
  "hostelName": "Green Valley Hostel",
  "hostelAddress": "123 Main St, City",
  "ownerId": "uuid",
  "ownerName": "Arun Kumar",
  "totalFloors": 3,
  "totalRooms": 45,
  "occupiedRooms": 38,
  "occupancyRate": 84.44,
  "totalBeds": 85,
  "occupiedBeds": 68,
  "createdAt": "2025-01-10T10:00:00Z"
}
```

### 3.3 Get Hostel Rooms
```
GET /admin/hostels/{hostelId}/rooms

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - status: "ACTIVE" | "INACTIVE" (optional)
  - type: "SINGLE" | "SHARED" | "DOUBLE" (optional)

Response: PaginatedAdminResponse<RoomResponseDto>
```

### 3.4 Get Hostel Occupancy
```
GET /admin/hostels/{hostelId}/occupancy

Response:
{
  "hostelId": "uuid",
  "hostelName": "Green Valley Hostel",
  "totalRooms": 45,
  "occupiedRooms": 38,
  "availableRooms": 7,
  "occupancyRate": 84.44,
  "totalBeds": 85,
  "occupiedBeds": 68,
  "availableBeds": 17,
  "roomWiseBreakdown": [
    { "roomNumber": "101", "type": "SINGLE", "capacity": 1, "occupied": 1, "status": "ACTIVE" },
    ...
  ]
}
```

### 3.5 Get Hostel Revenue
```
GET /admin/hostels/{hostelId}/revenue

Query Parameters:
  - months: number of months (default: 6)

Response:
{
  "hostelId": "uuid",
  "hostelName": "Green Valley Hostel",
  "totalRevenue": "500000.00",
  "collectedRevenue": "475000.00",
  "pendingRevenue": "25000.00",
  "monthlyBreakdown": [
    { "month": "2026-04", "revenue": "80000.00", "collected": "76000.00" },
    ...
  ]
}
```

---

## 4. TENANT MANAGEMENT API

### 4.1 List All Tenants
```
GET /admin/tenants

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - search: string
  - status: "ACTIVE" | "INACTIVE" | "SETTLED" | "SUSPENDED" (optional)
  - ownerId: UUID (optional)
  - hostelId: UUID (optional)
  - sortBy: "name" | "createdAt" | "currentDue"
  - sortDirection: "ASC" | "DESC"

Response: PaginatedAdminResponse<TenantProfileAdminDto>
```

### 4.2 Get Tenant Details
```
GET /admin/tenants/{tenantId}

Response: TenantProfileAdminDto
{
  "tenantId": "uuid",
  "displayName": "Raj Kumar",
  "username": "raj_kumar",
  "phoneNumber": "9876543211",
  "isActive": true,
  "currentHostelId": "uuid",
  "currentHostelName": "Green Valley Hostel",
  "currentOwnerId": "uuid",
  "currentOwnerName": "Arun Kumar",
  "checkInDate": "2026-06-01",
  "expectedCheckOutDate": "2027-03-01",
  "currentDue": "15000.00",
  "totalOutstanding": "45000.00",
  "lastActivityAt": "2026-09-14T15:30:00Z",
  "createdAt": "2026-06-01T10:00:00Z"
}
```

### 4.3 Get Tenant Agreements
```
GET /admin/tenants/{tenantId}/agreements

Response: PaginatedAdminResponse<AgreementResponseDto>
```

### 4.4 Get Tenant Payment History
```
GET /admin/tenants/{tenantId}/payment-history

Response: PaginatedAdminResponse<AdminPaymentDto>
```

### 4.5 List Overdue Tenants
```
GET /admin/tenants/overdue

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - minDaysOverdue: number (default: 1)
  - minAmount: number (optional)

Response: PaginatedAdminResponse<OverdueTenantDto>
{
  "tenantId": "uuid",
  "displayName": "Raj Kumar",
  "hostelName": "Green Valley Hostel",
  "ownerName": "Arun Kumar",
  "overdueAmount": "45000.00",
  "daysOverdue": 45,
  "overdueDate": "2026-07-31",
  "lastPaymentDate": "2026-07-15"
}
```

### 4.6 List Inactive Tenants
```
GET /admin/tenants/inactive

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)

Response: PaginatedAdminResponse<TenantProfileAdminDto>
```

### 4.7 Update Tenant Status
```
PUT /admin/tenants/{tenantId}/status

Request Body:
{
  "status": "SUSPENDED",
  "reason": "Non-payment"
}

Response: { "success": true, "message": "Tenant status updated" }
```

### 4.8 Suspend Tenant
```
POST /admin/tenants/{tenantId}/suspend

Request Body:
{
  "reason": "Excessive noise complaints"
}

Response: { "success": true, "message": "Tenant suspended" }
```

### 4.9 Reactivate Tenant
```
POST /admin/tenants/{tenantId}/reactivate

Response: { "success": true, "message": "Tenant reactivated" }
```

### 4.10 Issue Warning to Tenant
```
POST /admin/tenants/{tenantId}/issue-warning

Request Body:
{
  "reason": "Overdue payment of ₹15,000"
}

Response: { "success": true, "message": "Warning issued to tenant" }
```

---

## 5. SUBSCRIPTION MANAGEMENT API

### 5.1 List All Subscriptions
```
GET /admin/subscriptions

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - tier: "STARTER" | "PROFESSIONAL" | "ENTERPRISE" (optional)
  - status: "ACTIVE" | "EXPIRED" | "CANCELLED" (optional)
  - expiringDays: number (optional - subscriptions expiring within N days)
  - sortBy: "createdAt" | "expiryDate"

Response: PaginatedAdminResponse<OwnerSubscriptionDto>
```

### 5.2 Get Subscription Details
```
GET /admin/subscriptions/{subscriptionId}

Response: OwnerSubscriptionDto
{
  "subscriptionId": "uuid",
  "ownerId": "uuid",
  "ownerName": "Arun Kumar",
  "tier": "PROFESSIONAL",
  "startDate": "2026-01-15",
  "endDate": "2027-01-15",
  "isActive": true,
  "features": {
    "smsRemindersEnabled": true,
    "emailRemindersEnabled": true,
    "customTemplatesEnabled": true,
    "maxHostels": 100,
    "maxTenants": 1000
  },
  "createdAt": "2026-01-15T10:00:00Z"
}
```

### 5.3 List Subscriptions by Tier
```
GET /admin/subscriptions/tier/{tier}

Response: PaginatedAdminResponse<OwnerSubscriptionDto>
```

### 5.4 Get Expiring Subscriptions
```
GET /admin/subscriptions/expiring

Query Parameters:
  - days: number (default: 30 - subscriptions expiring within N days)

Response: PaginatedAdminResponse<OwnerSubscriptionDto>
```

### 5.5 Upgrade Subscription
```
POST /admin/subscriptions/upgrade

Request Body:
{
  "ownerId": "uuid",
  "fromTier": "STARTER",
  "toTier": "PROFESSIONAL",
  "reason": "Owner requested upgrade"
}

Response: OwnerSubscriptionDto
```

### 5.6 Downgrade Subscription
```
POST /admin/subscriptions/downgrade

Request Body:
{
  "ownerId": "uuid",
  "toTier": "STARTER",
  "reason": "Cost reduction"
}

Response: OwnerSubscriptionDto
```

### 5.7 Extend Subscription
```
POST /admin/subscriptions/extend

Request Body:
{
  "subscriptionId": "uuid",
  "months": 12
}

Response: OwnerSubscriptionDto
```

### 5.8 Cancel Subscription
```
POST /admin/subscriptions/cancel

Request Body:
{
  "subscriptionId": "uuid",
  "reason": "Owner requested cancellation"
}

Response: { "success": true, "message": "Subscription cancelled" }
```

### 5.9 Get Billing Report
```
GET /admin/subscriptions/billing-report

Query Parameters:
  - month: string (YYYY-MM format, optional)

Response:
{
  "month": "2026-09",
  "totalSubscriptions": 45,
  "tier_breakdown": {
    "STARTER": 10,
    "PROFESSIONAL": 25,
    "ENTERPRISE": 10
  },
  "total_billing": "450000.00",
  "status": "BILLING_GENERATED"
}
```

---

## 6. PAYMENT MONITORING API

### 6.1 List All Payments
```
GET /admin/payments

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - status: "COMPLETED" | "PENDING" | "FAILED" (optional)
  - mode: "CASH" | "ONLINE" (optional)
  - ownerId: UUID (optional)
  - tenantId: UUID (optional)
  - gateway: "RAZORPAY" | "STRIPE" (optional)
  - dateFrom: ISO date (optional)
  - dateTo: ISO date (optional)
  - minAmount: number (optional)
  - maxAmount: number (optional)
  - sortBy: "createdAt" | "amount"

Response: PaginatedAdminResponse<AdminPaymentDto>
```

### 6.2 Get Payment Details
```
GET /admin/payments/{paymentId}

Response: AdminPaymentDto
{
  "transactionId": "uuid",
  "fromUserId": "uuid",
  "fromUserName": "Raj Kumar",
  "toUserId": "uuid",
  "toUserName": "Arun Kumar",
  "amount": "15000.00",
  "mode": "ONLINE",
  "status": "COMPLETED",
  "gateway": "RAZORPAY",
  "gatewayTransactionId": "pay_XXXXXXX",
  "createdAt": "2026-09-14T15:30:00Z",
  "confirmedAt": "2026-09-14T15:35:00Z",
  "reason": "Rent payment",
  "otpVerified": true,
  "isReconciled": false
}
```

### 6.3 Get Failed Payments
```
GET /admin/payments/failed

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - dateFrom: ISO date (optional)
  - dateTo: ISO date (optional)

Response: PaginatedAdminResponse<AdminPaymentDto>
```

### 6.4 Get Pending Payments
```
GET /admin/payments/pending

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - minDaysPending: number (default: 1)

Response: PaginatedAdminResponse<AdminPaymentDto>
```

### 6.5 Get Payments by Owner
```
GET /admin/payments/by-owner/{ownerId}

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)

Response: PaginatedAdminResponse<AdminPaymentDto>
```

### 6.6 Get Payments by Tenant
```
GET /admin/payments/by-tenant/{tenantId}

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)

Response: PaginatedAdminResponse<AdminPaymentDto>
```

### 6.7 Get Payments in Date Range
```
GET /admin/payments/date-range

Query Parameters:
  - dateFrom: ISO date (required)
  - dateTo: ISO date (required)
  - page: number (default: 1)
  - pageSize: number (default: 20)

Response: PaginatedAdminResponse<AdminPaymentDto>
```

### 6.8 Reconcile Payment
```
POST /admin/payments/{paymentId}/reconcile

Request Body:
{
  "newStatus": "COMPLETED",
  "reason": "Payment confirmed via bank statement",
  "evidenceUrl": "https://example.com/screenshot.png"
}

Response: AdminPaymentReconciliationDto
{
  "reconciliationId": "uuid",
  "transactionId": "uuid",
  "adminId": "uuid",
  "originalStatus": "FAILED",
  "newStatus": "COMPLETED",
  "reason": "Payment confirmed via bank statement",
  "createdAt": "2026-09-15T10:00:00Z"
}
```

### 6.9 Reverse/Refund Payment
```
POST /admin/payments/{paymentId}/reverse

Request Body:
{
  "reason": "Duplicate payment",
  "refundAmount": "15000.00"
}

Response: { "success": true, "message": "Refund processed" }
```

### 6.10 Get Settlement Report
```
GET /admin/payments/settlement-report

Query Parameters:
  - month: string (YYYY-MM format, optional)

Response:
{
  "month": "2026-09",
  "totalCollected": "45000000.00",
  "totalPending": "2500000.00",
  "totalOverdue": "500000.00",
  "collectionRate": 94.0
}
```

---

## 7. AGREEMENT MONITORING API

### 7.1 List All Agreements (Admin Only)
```
GET /admin/agreements
```

Requires the `ADMIN` role. Returns a read-only array of monitoring records for agreements across all owners. QR tokens and mutation operations are not exposed. Pagination and server-side filters are not currently supported.

Response fields include: `id`, `type`, `status`, `ownerId`, `ownerName`, `userId`, `tenantName`, `tenantMobileNumber`, `hostelName`, `roomNumber`, `startDate`, `endDate`, `rent`, `deposit`, `createdAt`, and `activatedAt`.

### 7.2 Get Agreement Details
```
GET /admin/agreements/{agreementId}

Response: AgreementResponseDto
{
  "agreementId": "uuid",
  "tenantId": "uuid",
  "tenantName": "Raj Kumar",
  "ownerId": "uuid",
  "ownerName": "Arun Kumar",
  "hostelId": "uuid",
  "hostelName": "Green Valley Hostel",
  "roomId": "uuid",
  "roomNumber": "101",
  "type": "PG_ROOM",
  "status": "ACTIVE",
  "startDate": "2026-06-01",
  "endDate": "2027-06-01",
  "rent": "15000.00",
  "deposit": "30000.00",
  "plan": { /* full plan details */ },
  "createdAt": "2026-05-15T10:00:00Z"
}
```

### 7.3 Get Agreements by Owner
```
GET /admin/agreements/by-owner/{ownerId}

Response: PaginatedAdminResponse<AgreementResponseDto>
```

### 7.4 Get Agreements by Tenant
```
GET /admin/agreements/by-tenant/{tenantId}

Response: PaginatedAdminResponse<AgreementResponseDto>
```

### 7.5 Get Pending Approval Agreements
```
GET /admin/agreements/pending-approval

Response: PaginatedAdminResponse<AgreementResponseDto>
```

### 7.6 Get Active Agreements
```
GET /admin/agreements/active

Response: PaginatedAdminResponse<AgreementResponseDto>
```

### 7.7 Get Settled Agreements
```
GET /admin/agreements/settled

Response: PaginatedAdminResponse<AgreementResponseDto>
```

### 7.8 Search Agreements
```
GET /admin/agreements/search

Query Parameters:
  - query: string (searches agreement ID, tenant name, owner name)

Response: PaginatedAdminResponse<AgreementResponseDto>
```

---

## 8. SUPPORT TICKETS API

### 8.1 List All Tickets
```
GET /admin/support/tickets

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - status: "OPEN" | "IN_PROGRESS" | "RESOLVED" | "CLOSED" (optional)
  - priority: "LOW" | "NORMAL" | "HIGH" | "CRITICAL" (optional)
  - assignedAdminId: UUID (optional)
  - category: "BILLING" | "PAYMENT" | "AGREEMENT" | "TENANT" | "OTHER" (optional)
  - dateFrom: ISO date (optional)
  - dateTo: ISO date (optional)

Response: PaginatedAdminResponse<SupportTicketDto>
```

### 8.2 Get Ticket Details
```
GET /admin/support/tickets/{ticketId}

Response: SupportTicketDto (with replies)
{
  "ticketId": "uuid",
  "reporterId": "uuid",
  "reporterName": "Arun Kumar",
  "reporterType": "OWNER",
  "title": "Payment gateway integration issue",
  "description": "Razorpay integration not working for tenant payments",
  "category": "BILLING",
  "priority": "HIGH",
  "status": "IN_PROGRESS",
  "assignedAdminId": "uuid",
  "assignedAdminName": "Admin User",
  "createdAt": "2026-09-10T10:00:00Z",
  "updatedAt": "2026-09-14T15:30:00Z",
  "resolvedAt": null,
  "replies": [
    {
      "replyId": "uuid",
      "adminId": "uuid",
      "adminName": "Admin User",
      "message": "We are investigating this issue...",
      "createdAt": "2026-09-11T10:00:00Z"
    }
  ]
}
```

### 8.3 List Open Tickets
```
GET /admin/support/tickets/open

Response: PaginatedAdminResponse<SupportTicketDto>
```

### 8.4 Get Assigned Tickets
```
GET /admin/support/tickets/assigned-to-me

Response: PaginatedAdminResponse<SupportTicketDto>
```

### 8.5 Assign Ticket
```
POST /admin/support/tickets/{ticketId}/assign

Request Body:
{
  "assignedAdminId": "uuid"
}

Response: SupportTicketDto
```

### 8.6 Add Reply to Ticket
```
POST /admin/support/tickets/{ticketId}/reply

Request Body:
{
  "message": "We have resolved the issue. Please verify..."
}

Response: SupportTicketReplyDto
{
  "replyId": "uuid",
  "ticketId": "uuid",
  "adminId": "uuid",
  "message": "We have resolved the issue...",
  "createdAt": "2026-09-15T10:00:00Z"
}
```

### 8.7 Resolve Ticket
```
POST /admin/support/tickets/{ticketId}/resolve

Request Body:
{
  "resolutionNotes": "Issue fixed on payment gateway side"
}

Response: SupportTicketDto
```

### 8.8 Close Ticket
```
POST /admin/support/tickets/{ticketId}/close

Request Body:
{
  "resolutionNotes": "Ticket closed after resolution confirmation"
}

Response: SupportTicketDto
```

### 8.9 Get Ticket Statistics
```
GET /admin/support/tickets/statistics

Response:
{
  "totalTickets": 125,
  "openTickets": 12,
  "inProgressTickets": 8,
  "resolvedTickets": 95,
  "closedTickets": 10,
  "avgResolutionTimeHours": 24.5,
  "avgResolutionTimeDays": 1.02,
  "criticalTickets": 2,
  "highPriorityTickets": 8
}
```

---

## 9. NOTIFICATIONS API

### 9.1 Get Admin Notifications
```
GET /admin/notifications

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - isRead: boolean (optional)
  - type: "SYSTEM" | "ALERT" | "INFO" | "WARNING" (optional)
  - priority: "LOW" | "NORMAL" | "HIGH" | "CRITICAL" (optional)

Response: PaginatedAdminResponse<AdminNotificationDto>
{
  "notificationId": "uuid",
  "title": "Settlement Completed",
  "message": "Settlement for agreement XXX completed successfully",
  "type": "INFO",
  "priority": "NORMAL",
  "isRead": false,
  "relatedEntityType": "Settlement",
  "relatedEntityId": "uuid",
  "actionUrl": "/admin/agreements/uuid",
  "createdAt": "2026-09-15T10:00:00Z"
}
```

### 9.2 Get Unread Notifications
```
GET /admin/notifications/unread

Response: PaginatedAdminResponse<AdminNotificationDto>
```

### 9.3 Mark Notification as Read
```
POST /admin/notifications/{notificationId}/read

Response: { "success": true, "message": "Notification marked as read" }
```

### 9.4 Mark All as Read
```
POST /admin/notifications/mark-all-read

Response: { "success": true, "count": 12 }
```

### 9.5 Delete Notification
```
DELETE /admin/notifications/{notificationId}

Response: { "success": true }
```

### 9.6 Get Notification Preferences
```
GET /admin/notifications/preferences

Response: AdminNotificationPreferencesDto
{
  "emailNotifications": true,
  "inAppNotifications": true,
  "smsNotifications": false,
  "notifyOn": {
    "paymentFailed": true,
    "settlementCompleted": true,
    "subscriptionExpiring": true,
    "overduePayment": true,
    "newTicket": true,
    "ticketResolved": false
  }
}
```

### 9.7 Update Notification Preferences
```
PUT /admin/notifications/preferences

Request Body:
{
  "emailNotifications": true,
  "inAppNotifications": true,
  "smsNotifications": true,
  "notifyOn": {
    "paymentFailed": true,
    "settlementCompleted": true,
    "subscriptionExpiring": true,
    "overduePayment": true,
    "newTicket": true,
    "ticketResolved": true
  }
}

Response: AdminNotificationPreferencesDto
```

---

## 10. REPORTS API

### 10.1 Get Revenue Report
```
GET /admin/reports/revenue-report

Query Parameters:
  - dateFrom: ISO date (required)
  - dateTo: ISO date (required)
  - groupBy: "daily" | "weekly" | "monthly" (default: "monthly")
  - ownerId: UUID (optional - filter by owner)

Response:
{
  "reportType": "REVENUE",
  "dateRange": {
    "from": "2026-06-01",
    "to": "2026-09-15"
  },
  "groupBy": "monthly",
  "data": [
    {
      "period": "2026-06",
      "totalRevenue": "8000000.00",
      "collectedRevenue": "7600000.00",
      "pendingRevenue": "400000.00",
      "transactionCount": 450,
      "avgTransactionValue": "17777.78"
    },
    ...
  ],
  "summary": {
    "totalRevenue": "50000000.00",
    "totalCollected": "47500000.00",
    "totalPending": "2500000.00",
    "collectionRate": 95.0
  }
}
```

### 10.2 Get Payment Report
```
GET /admin/reports/payment-report

Query Parameters:
  - dateFrom: ISO date (required)
  - dateTo: ISO date (required)
  - status: "COMPLETED" | "FAILED" | "PENDING" (optional)
  - mode: "CASH" | "ONLINE" (optional)

Response:
{
  "reportType": "PAYMENT",
  "dateRange": { "from": "2026-06-01", "to": "2026-09-15" },
  "summary": {
    "totalPayments": 2500,
    "completedPayments": 2375,
    "failedPayments": 75,
    "pendingPayments": 50,
    "totalAmount": "50000000.00",
    "completedAmount": "47500000.00",
    "failedAmount": "1500000.00",
    "pendingAmount": "1000000.00",
    "successRate": 95.0
  },
  "modeBreakdown": {
    "ONLINE": { "count": 2000, "amount": "40000000.00", "successRate": 97.5 },
    "CASH": { "count": 500, "amount": "10000000.00", "successRate": 88.0 }
  }
}
```

### 10.3 Get Collection Report
```
GET /admin/reports/collection-report

Query Parameters:
  - dateFrom: ISO date (required)
  - dateTo: ISO date (required)
  - ownerId: UUID (optional)

Response:
{
  "reportType": "COLLECTION",
  "dateRange": { "from": "2026-06-01", "to": "2026-09-15" },
  "summary": {
    "totalDue": "50000000.00",
    "collected": "47500000.00",
    "pending": "2500000.00",
    "overdue": "500000.00",
    "collectionRate": 95.0,
    "daysOverdue": 45
  },
  "byOwner": [
    {
      "ownerId": "uuid",
      "ownerName": "Arun Kumar",
      "totalDue": "500000.00",
      "collected": "475000.00",
      "pending": "25000.00",
      "collectionRate": 95.0
    },
    ...
  ]
}
```

### 10.4 Get User Report
```
GET /admin/reports/user-report

Query Parameters:
  - dateFrom: ISO date (required)
  - dateTo: ISO date (required)

Response:
{
  "reportType": "USER",
  "dateRange": { "from": "2026-06-01", "to": "2026-09-15" },
  "summary": {
    "totalUsers": 1250,
    "owners": 45,
    "tenants": 1100,
    "admins": 5,
    "newOwnersMonthly": 5,
    "newTenantsMonthly": 100,
    "activeUsers": 1200,
    "inactiveUsers": 50,
    "activeRate": 96.0
  },
  "monthlyGrowth": [
    { "month": "2026-06", "owners": 40, "tenants": 950, "admins": 5 },
    { "month": "2026-07", "owners": 42, "tenants": 1000, "admins": 5 },
    ...
  ]
}
```

### 10.5 Get Settlement Report
```
GET /admin/reports/settlement-report

Query Parameters:
  - dateFrom: ISO date (required)
  - dateTo: ISO date (required)

Response:
{
  "reportType": "SETTLEMENT",
  "dateRange": { "from": "2026-06-01", "to": "2026-09-15" },
  "summary": {
    "totalSettlements": 500,
    "pendingSettlements": 45,
    "approvedSettlements": 350,
    "rejectedSettlements": 25,
    "completedSettlements": 80,
    "totalAmount": "5000000.00",
    "avgResolutionDays": 15
  }
}
```

### 10.6 Get Agreement Report
```
GET /admin/reports/agreement-report

Query Parameters:
  - dateFrom: ISO date (required)
  - dateTo: ISO date (required)

Response:
{
  "reportType": "AGREEMENT",
  "dateRange": { "from": "2026-06-01", "to": "2026-09-15" },
  "summary": {
    "totalAgreements": 2500,
    "activeAgreements": 2200,
    "settledAgreements": 250,
    "draftAgreements": 50,
    "avgAgreementValue": "15000.00",
    "avgTenancyDays": 365
  }
}
```

### 10.7 Export Report
```
POST /admin/reports/export

Request Body:
{
  "reportType": "REVENUE",
  "dateFrom": "2026-06-01",
  "dateTo": "2026-09-15",
  "format": "CSV" | "PDF" | "EXCEL",
  "includeCharts": true
}

Response:
{
  "success": true,
  "downloadUrl": "https://example.com/reports/revenue_2026.csv",
  "fileName": "revenue_2026.csv",
  "fileSize": "2.5MB"
}
```

---

## 11. AUDIT & SECURITY API

### 11.1 Get Audit Logs
```
GET /admin/audit/logs

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - adminId: UUID (optional)
  - entityType: string (optional - User, Hostel, Transaction, etc.)
  - entityId: string (optional)
  - action: string (optional - CREATE, UPDATE, DELETE, APPROVE, REJECT)
  - status: "SUCCESS" | "FAILED" (optional)
  - dateFrom: ISO date (optional)
  - dateTo: ISO date (optional)

Response: PaginatedAdminResponse<AdminAuditLogDto>
```

### 11.2 Get Specific Audit Log
```
GET /admin/audit/logs/{auditId}

Response: AdminAuditLogDto (with detailed old/new values)
```

### 11.3 Get Logs by Admin
```
GET /admin/audit/by-admin/{adminId}

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)

Response: PaginatedAdminResponse<AdminAuditLogDto>
```

### 11.4 Get Logs by Entity
```
GET /admin/audit/by-entity

Query Parameters:
  - entityType: string (required)
  - entityId: string (required)

Response: PaginatedAdminResponse<AdminAuditLogDto>
```

### 11.5 Get Logs in Date Range
```
GET /admin/audit/date-range

Query Parameters:
  - dateFrom: ISO date (required)
  - dateTo: ISO date (required)

Response: PaginatedAdminResponse<AdminAuditLogDto>
```

### 11.6 Get Login Logs
```
GET /admin/security/login-logs

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 20)
  - userId: UUID (optional)
  - status: "SUCCESS" | "FAILED" (optional)
  - dateFrom: ISO date (optional)
  - dateTo: ISO date (optional)

Response: PaginatedAdminResponse<LoginLogDto>
```

### 11.7 Get Locked Users
```
GET /admin/security/locked-users

Response: PaginatedAdminResponse<UserDto>
```

### 11.8 Unlock User
```
POST /admin/security/unlock-user/{userId}

Request Body:
{
  "reason": "Admin unlocking after password reset"
}

Response: { "success": true, "message": "User account unlocked" }
```

### 11.9 Get Suspicious Activity
```
GET /admin/security/suspicious-activity

Query Parameters:
  - days: number (default: 7 - last N days)

Response:
{
  "alerts": [
    {
      "alertId": "uuid",
      "type": "MULTIPLE_FAILED_LOGINS",
      "userId": "uuid",
      "description": "5 failed login attempts in 1 hour",
      "severity": "HIGH",
      "createdAt": "2026-09-15T10:00:00Z",
      "resolved": false
    },
    ...
  ]
}
```

---

## 12. SYSTEM MANAGEMENT API

### 12.1 Get System Settings
```
GET /admin/system/settings

Response: List<AdminSystemSettingDto>
{
  "settings": [
    {
      "settingKey": "payment_gateway_timeout",
      "settingValue": "30000",
      "settingType": "NUMBER",
      "description": "Payment gateway timeout in ms",
      "isGlobal": true
    },
    ...
  ]
}
```

### 12.2 Get Specific Setting
```
GET /admin/system/settings/{settingKey}

Response: AdminSystemSettingDto
```

### 12.3 Update Setting
```
PUT /admin/system/settings/{settingKey}

Request Body:
{
  "settingValue": "45000"
}

Response: AdminSystemSettingDto
```

### 12.4 Get System Health
```
GET /admin/system/health

Response:
{
  "status": "HEALTHY",
  "components": {
    "database": "UP",
    "cache": "UP",
    "paymentGateway": "UP",
    "smsService": "UP",
    "emailService": "DOWN"
  },
  "timestamp": "2026-09-15T10:00:00Z"
}
```

### 12.5 Get Database Statistics
```
GET /admin/system/database-stats

Response:
{
  "totalUsers": 1250,
  "totalHostels": 45,
  "totalRooms": 2000,
  "totalAgreements": 2500,
  "totalTransactions": 50000,
  "databaseSize": "2.5GB",
  "lastBackup": "2026-09-14T23:00:00Z"
}
```

### 12.6 Get Cache Statistics
```
GET /admin/system/cache-stats

Response:
{
  "cacheHits": 1000000,
  "cacheMisses": 50000,
  "hitRate": 95.2,
  "totalEntries": 5000,
  "memoryUsage": "512MB"
}
```

### 12.7 Trigger Backup
```
POST /admin/system/backup

Request Body:
{
  "backupType": "FULL" | "INCREMENTAL"
}

Response:
{
  "success": true,
  "backupId": "uuid",
  "backupType": "FULL",
  "startTime": "2026-09-15T10:00:00Z",
  "status": "IN_PROGRESS"
}
```

### 12.8 Get System Logs
```
GET /admin/system/logs

Query Parameters:
  - page: number (default: 1)
  - pageSize: number (default: 100)
  - level: "ERROR" | "WARN" | "INFO" | "DEBUG" (optional)
  - dateFrom: ISO date (optional)
  - dateTo: ISO date (optional)

Response: PaginatedAdminResponse<SystemLogDto>
```

---

## HTTP Status Codes Reference

| Code | Meaning |
|------|---------|
| 200 | Success |
| 201 | Created |
| 204 | No Content |
| 400 | Bad Request (validation error) |
| 401 | Unauthorized (not authenticated) |
| 403 | Forbidden (not authorized - not admin) |
| 404 | Not Found |
| 409 | Conflict (business logic error) |
| 500 | Internal Server Error |
| 503 | Service Unavailable |

---

## Error Code Reference

| Code | Description |
|------|-------------|
| `UNAUTHORIZED` | User not authenticated |
| `FORBIDDEN` | User authenticated but not admin |
| `NOT_FOUND` | Resource not found |
| `VALIDATION_ERROR` | Input validation failed |
| `INVALID_STATUS_TRANSITION` | Invalid state change |
| `DUPLICATE_RECORD` | Record already exists |
| `BUSINESS_LOGIC_ERROR` | Business rule violation |
| `DATABASE_ERROR` | Database operation failed |
| `EXTERNAL_SERVICE_ERROR` | Payment gateway or SMS error |

---

**End of API Reference Document**


