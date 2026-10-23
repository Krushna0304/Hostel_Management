# ADMIN DASHBOARD - FINAL TECHNICAL ARCHITECTURE

**Document Status**: Architecture Design (Pre-Implementation)  
**Version**: 1.0  
**Date**: September 2026

---

## TABLE OF CONTENTS

1. [Architecture Overview](#1-architecture-overview)
2. [Platform-Level Role Design](#2-platform-level-role-design)
3. [Database Design](#3-database-design)
4. [Backend API Design](#4-backend-api-design)
5. [Frontend Architecture](#5-frontend-architecture)
6. [Integration Points](#6-integration-points)
7. [Access Control Matrix](#7-access-control-matrix)
8. [Implementation Roadmap](#8-implementation-roadmap)

---

## 1. ARCHITECTURE OVERVIEW

### 1.1 Admin Role Hierarchy

```
┌─────────────────────────────────────────────────────────────────────┐
│                         PLATFORM LEVEL                              │
│                          (ADMIN ROLE)                               │
│                                                                     │
│  Manages: Platform operations, user accounts, subscriptions,        │
│           payments, agreements, support, notifications, reports     │
│           and system settings                                       │
│                                                                     │
│  Access: System-wide (all owners, tenants, properties)             │
│  Permissions: Read, audit, manage, moderate                        │
└─────────────────────────────────────────────────────────────────────┘
         │                    │                    │
    ┌────┴─────┐         ┌────┴─────┐         ┌────┴─────┐
    │           │         │           │         │           │
    ▼           ▼         ▼           ▼         ▼           ▼
┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐
│ OWNER  │ │ TENANT │ │ OWNER  │ │ TENANT │ │ OWNER  │ │ TENANT │
│        │ │        │ │        │ │        │ │        │ │        │
│ (View) │ │ (View) │ │(Manage)│ │(Manage)│ │(Manage)│ │(Manage)│
│ Hostels│ │Account │ │ Plan   │ │ Agree- │ │Payment │ │Payment │
│ & Ops  │ │ & Stay │ │Configs │ │ ments  │ │Settings│ │History │
└────────┘ └────────┘ └────────┘ └────────┘ └────────┘ └────────┘
   OWNER       TENANT    OWNER ADMIN   TENANT ADMIN   OWNER ADMIN TENANT ADMIN
 OPERATIONAL  OPERATIONAL  MANAGEMENT   MANAGEMENT    MANAGEMENT  MANAGEMENT
```

### 1.2 Core Principles

1. **Platform-Level Management**: Admin operates at system level, not individual owner/tenant level
2. **Non-Destructive by Default**: Admin primarily reads, audits, and monitors
3. **Owner Autonomy**: Admin doesn't interfere with operational decisions
4. **Tenant Protection**: Admin can moderate but not arbitrarily modify tenant accounts
5. **Complete Audit Trail**: All admin actions logged for compliance
6. **Reuse Existing Patterns**: Leverage Owner/Tenant entities and APIs

### 1.3 Admin Dashboard Structure

```
ADMIN DASHBOARD
├── Dashboard (System Overview & KPIs)
├── Owners (Account management & subscriptions)
├── Hostels (Property monitoring & overview)
├── Tenants (Account management & moderation)
├── Subscriptions (Tier management & billing)
├── Payments (System-wide payment monitoring)
├── Agreements (Workflow monitoring & statistics)
├── Support (User support tickets & requests)
├── Notifications (System notifications & preferences)
├── Reports (Analytics & export)
├── Audit & Security (Activity logs & security)
└── System Management (Settings & configuration)
```

---

## 2. PLATFORM-LEVEL ROLE DESIGN

### 2.1 Role Definition

**ADMIN Role** (New)
- Platform-level system administrator
- Manages user accounts, subscriptions, and platform operations
- Audits owner/tenant activities
- Cannot impersonate or forcibly modify owner/tenant operations
- Can view all data across all owners and tenants

### 2.2 Relationship to Existing Roles

| Aspect | OWNER | TENANT | ADMIN |
|--------|-------|--------|-------|
| **Scope** | Own hostels | Own stay | Entire platform |
| **Data Access** | Their properties | Their stay | All properties |
| **Operations** | Create/manage hostels | Pay rent, view bills | Monitor, audit, moderate |
| **Subscriptions** | Personal tier | N/A | Manage all tiers |
| **Payments** | Collect rent | Pay rent | Monitor all transactions |
| **Agreements** | Create & manage | Accept & view | Monitor & report |
| **Moderation** | Manage own tenants | N/A | Moderate disputes |

### 2.3 Admin Permissions by Module

| Module | List | View | Create | Edit | Delete | Audit |
|--------|------|------|--------|------|--------|-------|
| **Owners** | ✓ | ✓ | ✓ | ✓ (tier) | ✓ (soft) | ✓ |
| **Hostels** | ✓ | ✓ | ✗ | ✗ | ✗ | ✓ |
| **Tenants** | ✓ | ✓ | ✓ | ✓ (status) | ✓ (soft) | ✓ |
| **Payments** | ✓ | ✓ | ✗ | ✗ | ✗ | ✓ |
| **Agreements** | ✓ | ✓ | ✗ | ✗ | ✗ | ✓ |
| **Subscriptions** | ✓ | ✓ | ✗ | ✓ | ✗ | ✓ |
| **Support** | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| **Reports** | ✓ | ✓ | ✗ | ✗ | ✗ | N/A |
| **System Settings** | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |

---

## 3. DATABASE DESIGN

### 3.1 New Entities Required

#### 3.1.1 AdminAuditLog
```sql
CREATE TABLE admin_audit_logs (
  audit_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  admin_id UUID NOT NULL REFERENCES users(user_id),
  action VARCHAR(50) NOT NULL,  -- CREATE, READ, UPDATE, DELETE, APPROVE, REJECT
  entity_type VARCHAR(100) NOT NULL,  -- User, Hostel, Transaction, etc.
  entity_id VARCHAR(255),  -- ID of the affected entity
  old_values JSONB,  -- Previous state
  new_values JSONB,  -- New state
  reason TEXT,  -- Why the action was taken
  ip_address VARCHAR(45),  -- IPv4 or IPv6
  user_agent TEXT,  -- Browser info
  status VARCHAR(20),  -- SUCCESS, FAILED
  error_message TEXT,  -- If status = FAILED
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_admin_audit_admin_id ON admin_audit_logs(admin_id);
CREATE INDEX idx_admin_audit_entity ON admin_audit_logs(entity_type, entity_id);
CREATE INDEX idx_admin_audit_created ON admin_audit_logs(created_at DESC);
```

#### 3.1.2 AdminNotification
```sql
CREATE TABLE admin_notifications (
  notification_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  admin_id UUID NOT NULL REFERENCES users(user_id),
  title VARCHAR(255) NOT NULL,
  message TEXT NOT NULL,
  notification_type VARCHAR(50) NOT NULL,  -- SYSTEM, ALERT, INFO, WARNING
  priority VARCHAR(20) DEFAULT 'NORMAL',  -- LOW, NORMAL, HIGH, CRITICAL
  is_read BOOLEAN DEFAULT FALSE,
  related_entity_type VARCHAR(100),  -- User, Hostel, Transaction, etc.
  related_entity_id VARCHAR(255),
  action_url TEXT,  -- Link to take action
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at TIMESTAMP
);

CREATE INDEX idx_admin_notifications_admin_id ON admin_notifications(admin_id);
CREATE INDEX idx_admin_notifications_read ON admin_notifications(is_read, created_at DESC);
```

#### 3.1.3 SupportTicket
```sql
CREATE TABLE support_tickets (
  ticket_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(user_id),  -- Reporter (Owner or Tenant)
  assigned_admin_id UUID REFERENCES users(user_id),  -- Assigned to admin
  title VARCHAR(255) NOT NULL,
  description TEXT NOT NULL,
  category VARCHAR(50) NOT NULL,  -- BILLING, PAYMENT, AGREEMENT, TENANT, OTHER
  priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',  -- LOW, NORMAL, HIGH, CRITICAL
  status VARCHAR(50) NOT NULL DEFAULT 'OPEN',  -- OPEN, IN_PROGRESS, RESOLVED, CLOSED
  resolution_notes TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  resolved_at TIMESTAMP,
  related_entity_type VARCHAR(100),
  related_entity_id VARCHAR(255)
);

CREATE INDEX idx_support_tickets_user_id ON support_tickets(user_id);
CREATE INDEX idx_support_tickets_admin_id ON support_tickets(assigned_admin_id);
CREATE INDEX idx_support_tickets_status ON support_tickets(status);
CREATE INDEX idx_support_tickets_created ON support_tickets(created_at DESC);
```

#### 3.1.4 AdminPaymentReconciliation
```sql
CREATE TABLE admin_payment_reconciliation (
  reconciliation_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  transaction_id UUID NOT NULL REFERENCES transactions(transaction_id),
  admin_id UUID NOT NULL REFERENCES users(user_id),
  original_status VARCHAR(50) NOT NULL,
  new_status VARCHAR(50) NOT NULL,
  reason TEXT NOT NULL,
  evidence_url TEXT,  -- Screenshot or proof
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_reconciliation_transaction ON admin_payment_reconciliation(transaction_id);
```

#### 3.1.5 AdminSystemSetting
```sql
CREATE TABLE admin_system_settings (
  setting_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  setting_key VARCHAR(100) NOT NULL UNIQUE,  -- payment_gateway_timeout, sms_batch_size
  setting_value TEXT NOT NULL,
  setting_type VARCHAR(50),  -- STRING, NUMBER, BOOLEAN, JSON
  description TEXT,
  is_global BOOLEAN DEFAULT TRUE,  -- Global setting vs per-owner
  updated_by UUID REFERENCES users(user_id),
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_system_settings_key ON admin_system_settings(setting_key);
```

#### 3.1.6 PlatformMetrics (Computed/Cached)
```sql
CREATE TABLE platform_metrics (
  metric_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  metric_date DATE NOT NULL,
  total_users INTEGER,
  total_owners INTEGER,
  total_active_owners INTEGER,
  total_tenants INTEGER,
  total_active_tenants INTEGER,
  total_hostels INTEGER,
  total_rooms INTEGER,
  occupied_rooms INTEGER,
  total_revenue NUMERIC(15, 2),
  collected_revenue NUMERIC(15, 2),
  pending_revenue NUMERIC(15, 2),
  overdue_amount NUMERIC(15, 2),
  total_agreements INTEGER,
  active_agreements INTEGER,
  settled_agreements INTEGER,
  avg_occupancy_rate DECIMAL(5, 2),
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  UNIQUE(metric_date)
);

CREATE INDEX idx_platform_metrics_date ON platform_metrics(metric_date DESC);
```

#### 3.1.7 ModifyUser Model (No New Table)
```java
// Extend existing User model:
@Column(name = "is_admin", columnDefinition = "BOOLEAN DEFAULT FALSE")
private Boolean isAdmin;

@Column(name = "admin_permissions", columnDefinition = "jsonb")
private String adminPermissions;  // JSON string of permissions
```

### 3.2 Schema Modifications Required

#### Existing Tables to Modify:

**users table**
```sql
ALTER TABLE users 
ADD COLUMN IF NOT EXISTS is_admin BOOLEAN DEFAULT FALSE,
ADD COLUMN IF NOT EXISTS admin_permissions JSONB DEFAULT NULL,
ADD COLUMN IF NOT EXISTS is_active BOOLEAN DEFAULT TRUE,
ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMP,
ADD COLUMN IF NOT EXISTS login_attempts INT DEFAULT 0,
ADD COLUMN IF NOT EXISTS locked_until TIMESTAMP;
```

**owner_subscriptions table**
```sql
ALTER TABLE owner_subscriptions
ADD COLUMN IF NOT EXISTS suspension_reason TEXT,
ADD COLUMN IF NOT EXISTS suspended_at TIMESTAMP,
ADD COLUMN IF NOT EXISTS suspension_by_admin UUID REFERENCES users(user_id);
```

**transactions table**
```sql
ALTER TABLE transactions
ADD COLUMN IF NOT EXISTS reconciled_by_admin UUID REFERENCES users(user_id),
ADD COLUMN IF NOT EXISTS reconciliation_reason TEXT,
ADD COLUMN IF NOT EXISTS reconciled_at TIMESTAMP;
```

### 3.3 Database Relationships Diagram

```
users (ADMIN with is_admin=true)
  ├── admin_audit_logs (admin_id FK) ← Logs all admin actions
  ├── admin_notifications (admin_id FK) ← Notifications to admin
  ├── support_tickets (assigned_admin_id FK) ← Assigned tickets
  ├── admin_payment_reconciliation (admin_id FK) ← Payment fixes
  └── admin_system_settings (updated_by FK) ← Settings changes

support_tickets (user_id FK to users)
  ├── Reported by: Owner or Tenant
  ├── Assigned to: Admin
  └── Related to: Entity (Hostel, Agreement, Transaction)

admin_payment_reconciliation
  └── Modifies: transactions

admin_system_settings
  └── Platform-level configuration

platform_metrics
  └── Computed daily metrics for reporting
```

---

## 4. BACKEND API DESIGN

### 4.1 Base Endpoint Structure

All admin endpoints follow pattern: `/admin/{module}/{resource}`

**Authentication**: Bearer JWT token with ADMIN role  
**Authorization**: @EnableMethodSecurity with @PreAuthorize("hasRole('ADMIN')")

### 4.2 Admin API Endpoints by Module

#### 4.2.1 Dashboard API
```
GET    /admin/dashboard/metrics                 # System KPIs (counts, revenue, stats)
GET    /admin/dashboard/revenue-chart           # Revenue trend (daily/monthly)
GET    /admin/dashboard/user-growth-chart       # User registration trend
GET    /admin/dashboard/collection-status       # Collection rate pie chart
GET    /admin/dashboard/top-owners              # Top 5 owners by revenue
GET    /admin/dashboard/pending-items           # Quick action items (tickets, alerts)
```

#### 4.2.2 Owner Management API
```
GET    /admin/owners                            # List all owners (paginated, filtered)
GET    /admin/owners/{ownerId}                  # Owner details + stats
GET    /admin/owners/{ownerId}/hostels          # All hostels of owner
GET    /admin/owners/{ownerId}/statistics       # Revenue, tenants, agreements stats
GET    /admin/owners/{ownerId}/payment-history  # All transactions of owner's tenants
GET    /admin/owners/search                     # Search owners (name, email, phone)

PUT    /admin/owners/{ownerId}/subscription     # Upgrade/downgrade subscription tier
POST   /admin/owners/{ownerId}/suspend          # Suspend owner account
POST   /admin/owners/{ownerId}/reactivate       # Reactivate owner account
POST   /admin/owners/{ownerId}/override-config  # Override owner settings (Razorpay, SMS)

GET    /admin/owners/{ownerId}/audit-log        # Audit log for owner's actions
```

#### 4.2.3 Hostel Management API
```
GET    /admin/hostels                           # List all hostels (paginated)
GET    /admin/hostels/{hostelId}                # Hostel details
GET    /admin/hostels/{hostelId}/rooms          # Rooms in hostel
GET    /admin/hostels/{hostelId}/occupancy      # Room occupancy stats
GET    /admin/hostels/{hostelId}/revenue        # Revenue from hostel
GET    /admin/hostels/search                    # Search hostels (name, owner, city)
```

#### 4.2.4 Tenant Management API
```
GET    /admin/tenants                           # List all tenants (paginated)
GET    /admin/tenants/{tenantId}                # Tenant details + current stay
GET    /admin/tenants/{tenantId}/agreements     # All agreements of tenant
GET    /admin/tenants/{tenantId}/payment-history # All payments of tenant
GET    /admin/tenants/overdue                   # List overdue tenants
GET    /admin/tenants/inactive                  # Inactive/settled tenants
GET    /admin/tenants/search                    # Search tenants

PUT    /admin/tenants/{tenantId}/status         # Update tenant status (ACTIVE, SUSPENDED, DEACTIVATED)
POST   /admin/tenants/{tenantId}/suspend        # Suspend tenant account
POST   /admin/tenants/{tenantId}/reactivate     # Reactivate tenant account
POST   /admin/tenants/{tenantId}/issue-warning  # Send warning to tenant
```

#### 4.2.5 Subscription Management API
```
GET    /admin/subscriptions                     # List subscriptions (paginated)
GET    /admin/subscriptions/{subscriptionId}    # Subscription details
GET    /admin/subscriptions/tier/{tier}         # Subscriptions in tier
GET    /admin/subscriptions/expiring            # Expiring subscriptions

POST   /admin/subscriptions/upgrade             # Upgrade subscription
POST   /admin/subscriptions/downgrade           # Downgrade subscription
POST   /admin/subscriptions/extend              # Extend subscription period
POST   /admin/subscriptions/cancel              # Cancel subscription
GET    /admin/subscriptions/billing-report      # Subscription billing summary
```

#### 4.2.6 Payment Monitoring API
```
GET    /admin/payments                          # All payments (paginated, filtered)
GET    /admin/payments/{paymentId}              # Payment details
GET    /admin/payments/failed                   # Failed payments
GET    /admin/payments/pending                  # Pending payments
GET    /admin/payments/by-owner/{ownerId}       # Payments from owner's tenants
GET    /admin/payments/by-tenant/{tenantId}     # Payments from tenant
GET    /admin/payments/date-range               # Payments in date range

POST   /admin/payments/{paymentId}/reconcile    # Mark failed payment as reconciled
POST   /admin/payments/{paymentId}/reverse      # Reverse/refund payment
GET    /admin/payments/settlement-report        # Payment collection stats
```

#### 4.2.7 Agreement Monitoring API
```
GET    /admin/agreements                        # All agreements (paginated)
GET    /admin/agreements/{agreementId}          # Agreement details
GET    /admin/agreements/by-owner/{ownerId}     # All agreements of owner
GET    /admin/agreements/by-tenant/{tenantId}   # All agreements of tenant
GET    /admin/agreements/pending-approval       # Pending agreements
GET    /admin/agreements/active                 # Active agreements
GET    /admin/agreements/settled                # Settled agreements
GET    /admin/agreements/search                 # Search agreements
```

#### 4.2.8 Support Tickets API
```
GET    /admin/support/tickets                   # All tickets (paginated, filtered)
GET    /admin/support/tickets/{ticketId}        # Ticket details
GET    /admin/support/tickets/open              # Open tickets
GET    /admin/support/tickets/assigned-to-me    # My assigned tickets

POST   /admin/support/tickets/{ticketId}/assign # Assign ticket to admin
POST   /admin/support/tickets/{ticketId}/reply  # Add reply to ticket
POST   /admin/support/tickets/{ticketId}/resolve # Mark ticket resolved
POST   /admin/support/tickets/{ticketId}/close  # Close ticket
GET    /admin/support/tickets/statistics        # Ticket stats (resolution time, etc.)
```

#### 4.2.9 Notifications API
```
GET    /admin/notifications                     # Admin notifications (paginated)
GET    /admin/notifications/unread              # Unread notifications
POST   /admin/notifications/{notificationId}/read # Mark as read
POST   /admin/notifications/mark-all-read       # Mark all as read
DELETE /admin/notifications/{notificationId}    # Delete notification

GET    /admin/notifications/preferences         # Notification preferences
PUT    /admin/notifications/preferences         # Update preferences
```

#### 4.2.10 Reports API
```
GET    /admin/reports/revenue-report            # Revenue by period/owner (CSV/PDF)
GET    /admin/reports/payment-report            # Payment analytics
GET    /admin/reports/collection-report         # Collection rate analysis
GET    /admin/reports/user-report               # User growth and retention
GET    /admin/reports/settlement-report         # Settlement statistics
GET    /admin/reports/agreement-report          # Agreement lifecycle report

POST   /admin/reports/export                    # Export report (CSV/PDF/EXCEL)
GET    /admin/reports/scheduled                 # Scheduled reports
POST   /admin/reports/schedule                  # Schedule report generation
```

#### 4.2.11 Audit & Security API
```
GET    /admin/audit/logs                        # Admin activity logs (paginated)
GET    /admin/audit/logs/{auditId}              # Audit log details
GET    /admin/audit/by-admin/{adminId}          # Logs by specific admin
GET    /admin/audit/by-entity                   # Logs by entity type/id
GET    /admin/audit/date-range                  # Logs in date range

GET    /admin/security/login-logs               # Failed login attempts
GET    /admin/security/locked-users              # Locked user accounts
POST   /admin/security/unlock-user              # Unlock locked account
GET    /admin/security/suspicious-activity      # Suspicious activity alerts
```

#### 4.2.12 System Management API
```
GET    /admin/system/settings                   # All system settings
GET    /admin/system/settings/{settingKey}      # Specific setting
PUT    /admin/system/settings/{settingKey}      # Update setting

GET    /admin/system/health                     # System health check
GET    /admin/system/database-stats             # Database statistics
GET    /admin/system/cache-stats                # Cache statistics

POST   /admin/system/backup                     # Trigger backup
GET    /admin/system/logs                       # System logs
```

### 4.3 Request/Response DTOs

#### 4.3.1 Admin Dashboard DTOs

**AdminDashboardMetricsDto**
```java
@Data
public class AdminDashboardMetricsDto {
    private Long totalUsers;
    private Long totalOwners;
    private Long activeOwners;
    private Long totalTenants;
    private Long activeTenants;
    private BigDecimal totalRevenue;
    private BigDecimal collectedRevenue;
    private BigDecimal pendingRevenue;
    private BigDecimal overdueAmount;
    private Double avgOccupancyRate;
    private Long pendingTickets;
    private Long failedPayments;
    private Long expiringSoon;
    private LocalDate date;
}
```

#### 4.3.2 Owner Management DTOs

**OwnerProfileAdminDto**
```java
@Data
public class OwnerProfileAdminDto {
    private UUID ownerId;
    private String displayName;
    private String username;
    private String phoneNumber;
    private SubscriptionTier subscriptionTier;
    private Boolean isActive;
    private Long hostelCount;
    private Long tenantCount;
    private BigDecimal monthlyRevenue;
    private BigDecimal totalRevenue;
    private LocalDateTime lastActivityAt;
    private LocalDateTime createdAt;
    private String suspensionReason;
    private LocalDateTime suspendedAt;
}
```

**OwnerStatisticsDto**
```java
@Data
public class OwnerStatisticsDto {
    private Long totalHostels;
    private Long totalRooms;
    private Long occupiedRooms;
    private Double occupancyRate;
    private Long totalTenants;
    private Long activeTenants;
    private BigDecimal monthlyRevenue;
    private BigDecimal collectionRate;
    private Long overduePayments;
    private BigDecimal overdueAmount;
    private Long activeAgreements;
    private Long settledAgreements;
    private Long pendingPayments;
}
```

#### 4.3.3 Tenant Management DTOs

**TenantProfileAdminDto**
```java
@Data
public class TenantProfileAdminDto {
    private UUID tenantId;
    private String displayName;
    private String username;
    private String phoneNumber;
    private Boolean isActive;
    private UUID currentHostelId;
    private String currentHostelName;
    private UUID currentOwnerId;
    private String currentOwnerName;
    private LocalDate checkInDate;
    private LocalDate expectedCheckOutDate;
    private BigDecimal currentDue;
    private BigDecimal totalOutstanding;
    private LocalDateTime lastActivityAt;
    private LocalDateTime createdAt;
}
```

#### 4.3.4 Payment & Settlement DTOs

**AdminPaymentDto**
```java
@Data
public class AdminPaymentDto {
    private UUID transactionId;
    private UUID fromUserId;
    private String fromUserName;
    private UUID toUserId;
    private String toUserName;
    private BigDecimal amount;
    private TransactionMode mode;
    private TransactionStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime confirmedAt;
    private String reason;
    private Boolean isReconciled;
    private String reconciliationReason;
}
```

#### 4.3.5 Support Ticket DTOs

**SupportTicketDto**
```java
@Data
public class SupportTicketDto {
    private UUID ticketId;
    private UUID reporterId;
    private String reporterName;
    private String title;
    private String description;
    private String category;
    private String priority;
    private String status;
    private UUID assignedAdminId;
    private String assignedAdminName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;
    private String resolutionNotes;
}
```

#### 4.3.6 Audit Log DTOs

**AdminAuditLogDto**
```java
@Data
public class AdminAuditLogDto {
    private UUID auditId;
    private UUID adminId;
    private String adminName;
    private String action;  // CREATE, READ, UPDATE, DELETE, APPROVE, REJECT
    private String entityType;
    private String entityId;
    private Map<String, Object> oldValues;
    private Map<String, Object> newValues;
    private String reason;
    private String status;  // SUCCESS, FAILED
    private String errorMessage;
    private LocalDateTime createdAt;
}
```

#### 4.3.7 List Response DTOs

**PaginatedAdminResponse<T>**
```java
@Data
public class PaginatedAdminResponse<T> {
    private List<T> data;
    private int page;
    private int pageSize;
    private long totalItems;
    private int totalPages;
    private boolean hasNext;
    private boolean hasPrev;
    private LocalDateTime timestamp;
}
```

**AdminFilterCriteria** (Reusable)
```java
@Data
public class AdminFilterCriteria {
    private String searchTerm;
    private String sortBy;
    private String sortDirection;  // ASC, DESC
    private int page;
    private int pageSize;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private String subscriptionTier;
    private Boolean isActive;
    private String roleFilter;
}
```

### 4.4 New Services Required

#### Backend Services to Create

```
├── admin/
│   ├── AdminDashboardService
│   ├── AdminOwnerService
│   ├── AdminTenantService
│   ├── AdminHostelService
│   ├── AdminPaymentService
│   ├── AdminAgreementService
│   ├── AdminSettlementService
│   ├── AdminSubscriptionService
│   ├── AdminSupportService
│   ├── AdminNotificationService
│   ├── AdminReportService
│   ├── AdminAuditService
│   ├── AdminSecurityService
│   └── AdminSystemService
├── admin/repository/
│   ├── AdminAuditLogRepository
│   ├── AdminNotificationRepository
│   ├── SupportTicketRepository
│   ├── AdminPaymentReconciliationRepository
│   ├── AdminSystemSettingRepository
│   └── PlatformMetricsRepository
└── admin/controller/
    ├── AdminDashboardController
    ├── AdminOwnerController
    ├── AdminTenantController
    ├── AdminHostelController
    ├── AdminPaymentController
    ├── AdminAgreementController
    ├── AdminSettlementController
    ├── AdminSubscriptionController
    ├── AdminSupportController
    ├── AdminNotificationController
    ├── AdminReportController
    ├── AdminAuditController
    ├── AdminSecurityController
    └── AdminSystemController
```

### 4.5 Security Annotations

**Custom Security Annotation**
```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireAdmin {
    String[] permissions() default {};  // Optional: specific admin permissions
    String auditAction() default "";     // Audit log action
}
```

**Usage Example**
```java
@RequireAdmin(auditAction = "SUSPEND_OWNER")
@PostMapping("/owners/{ownerId}/suspend")
public ResponseEntity<?> suspendOwner(@PathVariable UUID ownerId) {
    // Implementation
}
```

---

## 5. FRONTEND ARCHITECTURE

### 5.1 Frontend Directory Structure

```
src/
├── pages/
│   └── Admin/                          (NEW)
│       ├── Dashboard/
│       │   └── AdminDashboard.jsx
│       ├── Owners/
│       │   ├── OwnerList.jsx
│       │   ├── OwnerDetail.jsx
│       │   ├── OwnerHostelList.jsx
│       │   └── OwnerSubscriptionModal.jsx
│       ├── Hostels/
│       │   ├── HostelList.jsx
│       │   ├── HostelDetail.jsx
│       │   └── OccupancyChart.jsx
│       ├── Tenants/
│       │   ├── TenantList.jsx
│       │   ├── TenantDetail.jsx
│       │   ├── OverdueTenantsList.jsx
│       │   └── TenantActionModal.jsx
│       ├── Subscriptions/
│       │   ├── SubscriptionList.jsx
│       │   ├── SubscriptionDetail.jsx
│       │   ├── TierManagement.jsx
│       │   └── BillingReport.jsx
│       ├── Payments/
│       │   ├── PaymentList.jsx
│       │   ├── PaymentDetail.jsx
│       │   ├── FailedPaymentsList.jsx
│       │   └── ReconciliationModal.jsx
│       ├── Agreements/
│       │   ├── AgreementList.jsx
│       │   ├── AgreementDetail.jsx
│       │   └── AgreementStatistics.jsx
│       ├── Support/
│       │   ├── TicketList.jsx
│       │   ├── TicketDetail.jsx
│       │   └── TicketReplyPanel.jsx
│       ├── Notifications/
│       │   ├── NotificationList.jsx
│       │   └── NotificationPreferences.jsx
│       ├── Reports/
│       │   ├── RevenueReport.jsx
│       │   ├── PaymentReport.jsx
│       │   ├── CollectionReport.jsx
│       │   └── ReportExport.jsx
│       ├── AuditLogs/
│       │   ├── AuditLogList.jsx
│       │   └── AuditLogDetail.jsx
│       ├── Security/
│       │   ├── LoginLogs.jsx
│       │   └── SuspiciousActivity.jsx
│       ├── Settings/
│       │   ├── SystemSettings.jsx
│       │   ├── NotificationSettings.jsx
│       │   └── BackupRestore.jsx
│       └── AdminLayout.jsx              (NEW)
├── components/
│   └── admin/                           (NEW)
│       ├── tables/
│       │   ├── OwnerDataTable.jsx
│       │   ├── TenantDataTable.jsx
│       │   ├── PaymentDataTable.jsx
│       │   ├── AgreementDataTable.jsx
│       │   ├── TicketDataTable.jsx
│       │   └── AuditLogDataTable.jsx
│       ├── charts/
│       │   ├── RevenueChart.jsx
│       │   ├── UserGrowthChart.jsx
│       │   ├── CollectionStatusChart.jsx
│       │   ├── OccupancyChart.jsx
│       │   ├── OverdueBreakdownChart.jsx
│       │   └── SubscriptionChart.jsx
│       ├── filters/
│       │   ├── AdminFilterBar.jsx
│       │   ├── DateRangePicker.jsx
│       │   ├── StatusFilter.jsx
│       │   └── TierFilter.jsx
│       ├── modals/
│       │   ├── OwnerActionModal.jsx
│       │   ├── TenantActionModal.jsx
│       │   ├── PaymentReconciliationModal.jsx
│       │   ├── SuspendReasonModal.jsx
│       │   └── TicketReplyModal.jsx
│       ├── cards/
│       │   ├── KPICard.jsx
│       │   ├── OwnerSummaryCard.jsx
│       │   ├── TenantSummaryCard.jsx
│       │   └── AlertCard.jsx
│       └── sidebar/
│           └── AdminNavigation.jsx      (NEW)
├── services/
│   └── admin/                           (NEW)
│       ├── adminDashboardService.js
│       ├── adminOwnerService.js
│       ├── adminTenantService.js
│       ├── adminHostelService.js
│       ├── adminPaymentService.js
│       ├── adminAgreementService.js
│       ├── adminSubscriptionService.js
│       ├── adminSupportService.js
│       ├── adminNotificationService.js
│       ├── adminReportService.js
│       ├── adminAuditService.js
│       └── adminSecurityService.js
├── contexts/
│   └── AdminContext.jsx                 (NEW - for admin-specific state)
├── hooks/
│   └── admin/                           (NEW)
│       ├── useAdminAuth.js
│       ├── useAdminFilters.js
│       ├── useAdminNotifications.js
│       └── useAdminData.js
└── constants/
    └── admin/                           (NEW)
        ├── adminNavigation.js
        ├── adminPermissions.js
        └── adminFilters.js
```

### 5.2 Admin Navigation Structure

**AdminNavigation.jsx** (Sidebar Menu)
```
┌─────────────────────────────────┐
│  ADMIN PANEL                    │
├─────────────────────────────────┤
│ 📊 Dashboard                    │
│ 👥 Owners                       │
│    ├─ All Owners               │
│    ├─ Subscriptions            │
│    └─ Search                   │
│ 🏢 Hostels                      │
│    ├─ All Hostels              │
│    └─ Occupancy                │
│ 👤 Tenants                      │
│    ├─ All Tenants              │
│    ├─ Overdue                  │
│    └─ Search                   │
│ 💳 Subscriptions                │
│    ├─ Active Plans             │
│    ├─ Expiring Soon            │
│    └─ Billing                  │
│ 💰 Payments                     │
│    ├─ All Transactions         │
│    ├─ Failed Payments          │
│    └─ Reconciliation           │
│ 📋 Agreements                   │
│    ├─ All Agreements           │
│    ├─ Active                   │
│    └─ Settled                  │
│ 🎫 Support                      │
│    ├─ Open Tickets             │
│    ├─ Assigned to Me           │
│    └─ Statistics               │
│ 🔔 Notifications                │
│ 📊 Reports                      │
│    ├─ Revenue                  │
│    ├─ Payment                  │
│    ├─ Collection               │
│    └─ Export                   │
│ 📋 Audit Logs                   │
│ 🔐 Security                     │
│ ⚙️ Settings                      │
└─────────────────────────────────┘
```

### 5.3 Route Structure

```javascript
// In App.jsx
const AdminDashboard = lazy(() => import('./pages/Admin/Dashboard/AdminDashboard'))
const AdminOwners = lazy(() => import('./pages/Admin/Owners/OwnerList'))
const AdminOwnerDetail = lazy(() => import('./pages/Admin/Owners/OwnerDetail'))
// ... etc

<Route path="/admin" element={
  <ProtectedRoute isAuthenticated={isAuthenticated} userRole={userRole} requiredRole="ADMIN">
    <AdminLayout />
  </ProtectedRoute>
}>
  <Route path="dashboard" element={<AdminDashboard />} />
  <Route path="owners" element={<AdminOwners />} />
  <Route path="owners/:ownerId" element={<AdminOwnerDetail />} />
  <Route path="hostels" element={<AdminHostels />} />
  <Route path="hostels/:hostelId" element={<AdminHostelDetail />} />
  <Route path="tenants" element={<AdminTenants />} />
  <Route path="tenants/:tenantId" element={<AdminTenantDetail />} />
  // ... etc
</Route>
```

### 5.4 Component Design Patterns

**AdminDataTable Pattern** (Reusable)
```jsx
<AdminDataTable
  columns={[
    { key: 'username', label: 'Username', sortable: true, searchable: true },
    { key: 'role', label: 'Role', render: (val) => <Badge>{val}</Badge> },
    { key: 'createdAt', label: 'Created', sortable: true, render: formatDate },
  ]}
  data={owners}
  onRowClick={(owner) => navigate(`/admin/owners/${owner.ownerId}`)}
  filters={filters}
  pagination={{ page, pageSize, totalItems }}
  loading={loading}
/>
```

**FilterBar Pattern**
```jsx
<AdminFilterBar
  filters={[
    { type: 'text', key: 'search', placeholder: 'Search...' },
    { type: 'select', key: 'status', label: 'Status', options: statusOptions },
    { type: 'date-range', key: 'dateRange', label: 'Date Range' },
    { type: 'select', key: 'tier', label: 'Subscription Tier', options: tierOptions },
  ]}
  onFilter={handleFilter}
  onReset={handleReset}
/>
```

### 5.5 Admin Services Layer

**adminOwnerService.js** Pattern
```javascript
export const adminOwnerService = {
  // List owners with filters
  listOwners: (filters = {}) => {
    const params = new URLSearchParams()
    if (filters.search) params.append('search', filters.search)
    if (filters.status) params.append('status', filters.status)
    if (filters.tier) params.append('tier', filters.tier)
    params.append('page', filters.page || 1)
    params.append('pageSize', filters.pageSize || 20)
    return apiClient.get(`/admin/owners?${params.toString()}`)
  },

  // Get owner details
  getOwner: (ownerId) => apiClient.get(`/admin/owners/${ownerId}`),

  // Get owner statistics
  getOwnerStats: (ownerId) => apiClient.get(`/admin/owners/${ownerId}/statistics`),

  // Manage subscriptions
  updateSubscription: (ownerId, data) => 
    apiClient.put(`/admin/owners/${ownerId}/subscription`, data),

  // Suspend/Reactivate
  suspendOwner: (ownerId, reason) => 
    apiClient.post(`/admin/owners/${ownerId}/suspend`, { reason }),

  reactivateOwner: (ownerId) => 
    apiClient.post(`/admin/owners/${ownerId}/reactivate`),

  // Audit log
  getAuditLog: (ownerId) => apiClient.get(`/admin/owners/${ownerId}/audit-log`),
}
```

---

## 6. INTEGRATION POINTS

### 6.1 Integration with Existing Systems

#### User Authentication Flow (Extended)
```
1. User logs in: POST /users/login
2. Backend returns JWT with user role (OWNER, TENANT, ADMIN)
3. Frontend stores: localStorage.authToken, localStorage.userRole
4. apiClient interceptor attaches token to all requests
5. For ADMIN role: Routes to /admin/* instead of /owner/* or /tenant-portal/*
```

#### Audit Logging Integration
```
Every admin action triggers automatic audit log:
@RequireAdmin annotation → interceptor creates AuditLog entry
- Action: HTTP method + endpoint
- Entity: Resource type + ID
- Changes: Before/after values
- Admin: Current user ID
- Timestamp: Auto-recorded
```

#### Notification System Integration
```
Admin notifications via AdminNotification entity:
- System alerts: Failed payments, suspicious activity
- Action required: Pending tickets, expiring subscriptions
- Information: Settlement completed, payment received
- WebSocket support: Real-time notifications (future enhancement)
```

### 6.2 Data Flow Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                    Admin Dashboard                          │
│                                                             │
│  ┌─────────────┬──────────────┬────────────┬────────────┐  │
│  │ Dashboard   │ Owners       │ Payments   │ Reports    │  │
│  └─────────────┴──────────────┴────────────┴────────────┘  │
│           │              │                │                 │
└───────────┼──────────────┼────────────────┼────────────────┘
            │              │                │
       [API Calls with JWT + ADMIN role check]
            │              │                │
      ┌─────▼──────────────▼────────────────▼────────┐
      │          Backend Spring Boot                 │
      │                                              │
      │  ┌──────────────────────────────────────┐   │
      │  │  AdminDashboardController            │   │
      │  │  AdminOwnerController                │   │
      │  │  AdminPaymentController              │   │
      │  │  AdminReportController               │   │
      │  └──────────────────────────────────────┘   │
      │           ↓                                  │
      │  ┌──────────────────────────────────────┐   │
      │  │  Services (Business Logic)           │   │
      │  │  AdminDashboardService               │   │
      │  │  AdminOwnerService                   │   │
      │  │  AdminPaymentService                 │   │
      │  │  AdminAuditService (auto-logs)       │   │
      │  └──────────────────────────────────────┘   │
      │           ↓                                  │
      │  ┌──────────────────────────────────────┐   │
      │  │  Repositories (Data Access)          │   │
      │  │  UserRepository                      │   │
      │  │  TransactionRepository               │   │
      │  │  AdminAuditLogRepository (new)       │   │
      │  │  AdminNotificationRepository (new)   │   │
      │  └──────────────────────────────────────┘   │
      └──────────────────────────────────────────────┘
            │
      ┌─────▼────────────────────────────┐
      │    PostgreSQL Database            │
      │                                   │
      │  ├─ users (+ is_admin flag)      │
      │  ├─ transactions                 │
      │  ├─ settlements                  │
      │  ├─ owner_subscriptions          │
      │  ├─ admin_audit_logs (NEW)       │
      │  ├─ admin_notifications (NEW)    │
      │  ├─ support_tickets (NEW)        │
      │  └─ platform_metrics (NEW)       │
      └───────────────────────────────────┘
```

### 6.3 Real-Time Updates Strategy

**Notifications (Phase 2)**
- Use existing NotificationService for system-wide alerts
- Create AdminNotificationService for admin-specific alerts
- Optional WebSocket for real-time dashboard updates (future)

---

## 7. ACCESS CONTROL MATRIX

### 7.1 Role-Based Permissions

| Resource | Owner | Tenant | Admin | Notes |
|----------|-------|--------|-------|-------|
| **Dashboard** | Own data | Own data | Platform data | Admin sees system-wide KPIs |
| **User List** | N/A | N/A | View all | Admin can search and filter |
| **User Details** | Self only | Self only | Any user | Audit trail visible to admin |
| **Edit User** | Self profile | Self profile | User status/tier | Limited edit (no password override) |
| **Delete User** | N/A | N/A | Soft delete only | Archive, don't hard delete |
| **Hostels** | Own hostels | View current | View all | Admin has read-only access |
| **Rooms** | Own hostels | Own stay | View all | Admin sees occupancy patterns |
| **Agreements** | Own agreements | Own agreements | View all | Admin sees full lifecycle |
| **Payments** | Own collections | Own payments | Audit/reconcile | Admin can reconcile failed payments |
| **Settlements** | Own settlements | Own settlements | Monitor only | Admin cannot override settlement amounts |
| **Subscriptions** | View own | N/A | Manage all | Admin upgrades/downgrades tiers |
| **Support Tickets** | Create/reply | Create/reply | Assign/resolve | Admin moderates and resolves |
| **Reports** | Own reports | N/A | Platform reports | Admin generates system-wide reports |
| **Settings** | Own config | N/A | System settings | Admin controls global configuration |
| **Audit Logs** | N/A | N/A | View all | Admin reviews all activities |

### 7.2 HTTP Method Permissions

| Method | Owner | Tenant | Admin | Endpoint |
|--------|-------|--------|-------|----------|
| GET | ✓ (own) | ✓ (own) | ✓ (all) | List/View |
| POST | ✓ (own) | ✓ (own) | ✓ (limited) | Create (mostly read-only) |
| PUT | ✓ (own) | ✓ (own) | ✓ (tier/status) | Update (limited changes) |
| DELETE | ✗ | ✗ | ✓ (soft) | Soft delete only |
| PATCH | ✓ (own) | ✓ (own) | ✓ (limited) | Partial updates |

---

## 8. IMPLEMENTATION ROADMAP

### Phase 1: Foundation & Setup (Week 1)
- [ ] Add `is_admin` and `admin_permissions` columns to `users` table
- [ ] Create 6 new database tables (AuditLog, Notification, SupportTicket, etc.)
- [ ] Add database indexes for performance
- [ ] Create ADMIN role in database with master permissions
- [ ] Update SecurityConfig to recognize `/admin/*` routes
- [ ] Create AdminLayout component (frontend)
- [ ] Set up admin service layer skeleton

**Output**: Foundation ready, tables exist, no functionality yet

### Phase 2: Admin Authentication & Audit (Week 2)
- [ ] Create custom @RequireAdmin annotation
- [ ] Implement AuditLogAspect for automatic logging
- [ ] Create AdminAuditLogService + AdminAuditLogRepository
- [ ] Create AdminSecurityService (login attempts, locked accounts)
- [ ] AdminSecurityController endpoints
- [ ] Frontend AdminSecurityPage & LoginLogsPage
- [ ] Test audit logging on all admin actions

**Output**: Admin role secured, all actions audited and logged

### Phase 3: Dashboard & Analytics (Week 2-3)
- [ ] Create PlatformMetricsService (compute KPIs)
- [ ] Schedule daily metrics computation (cron job)
- [ ] AdminDashboardService with KPI queries
- [ ] AdminDashboardController endpoints
- [ ] Frontend AdminDashboard page with stat cards
- [ ] Create RevenueChart, UserGrowthChart components
- [ ] CollectionStatusChart pie chart

**Output**: Admin dashboard functional with KPIs and charts

### Phase 4: Owner Management (Week 3)
- [ ] AdminOwnerService (list, search, statistics)
- [ ] AdminOwnerController (list, get, suspend, reactivate)
- [ ] OwnerDataTable component
- [ ] Frontend OwnerList & OwnerDetail pages
- [ ] OwnerActionModal for suspend/reactivate
- [ ] SubscriptionManagementModal for tier changes
- [ ] Test all owner management flows

**Output**: Full owner management interface

### Phase 5: Tenant & Hostel Management (Week 3-4)
- [ ] AdminTenantService (list, search, status updates)
- [ ] AdminHostelService (list, occupancy stats)
- [ ] AdminTenantController & AdminHostelController
- [ ] TenantDataTable, HostelDataTable components
- [ ] Frontend TenantList, TenantDetail, HostelList pages
- [ ] OverdueTenantsList specialized page
- [ ] TenantActionModal for suspend/warn

**Output**: Tenant & Hostel management complete

### Phase 6: Payment & Subscription Monitoring (Week 4)
- [ ] AdminPaymentService (list, filter, reconcile)
- [ ] AdminSubscriptionService (manage tiers, billing)
- [ ] PaymentDataTable, SubscriptionDataTable components
- [ ] Frontend PaymentList, SubscriptionList pages
- [ ] PaymentReconciliationModal
- [ ] Failed payments filtering & recovery flow
- [ ] Subscription expiry warnings

**Output**: Payment & subscription monitoring functional

### Phase 7: Support & Notifications (Week 4-5)
- [ ] AdminSupportService (CRUD tickets)
- [ ] AdminNotificationService
- [ ] SupportTicketRepository + AdminNotificationRepository
- [ ] SupportTicketController endpoints
- [ ] AdminNotificationController endpoints
- [ ] Frontend TicketList, TicketDetail pages
- [ ] NotificationCenter component
- [ ] Ticket assignment & reply functionality

**Output**: Support ticket system functional

### Phase 8: Reports & Export (Week 5)
- [ ] AdminReportService (generate reports)
- [ ] Report generation logic (revenue, payment, collection, user, settlement)
- [ ] CSV/PDF export functionality
- [ ] AdminReportController endpoints
- [ ] Frontend ReportPage with filters
- [ ] Chart components for reports
- [ ] Export button + download

**Output**: Full reporting system with export

### Phase 9: System Settings & Polish (Week 5-6)
- [ ] AdminSystemSettingRepository + Service
- [ ] SystemSettingsPage (frontend)
- [ ] AdminSystemController
- [ ] Health check endpoint
- [ ] Database statistics endpoint
- [ ] Backup/restore functionality
- [ ] Documentation
- [ ] E2E testing

**Output**: Complete system, fully tested, documented

---

## 9. KEY DESIGN DECISIONS

### 9.1 Admin as Platform-Level Role

✓ **Single ADMIN role** vs multiple admin levels: Simpler initial implementation  
✓ **No admin can be owner/tenant**: Prevents conflicts of interest  
✓ **Read + limited modify**: Admin audits and manages, doesn't override owner operations  
✓ **All actions logged**: Complete auditability for compliance  

### 9.2 Data Reuse Strategy

✓ **No new payment tables**: Use existing Transaction entity  
✓ **No new agreement tables**: Use existing Agreement entity  
✓ **Minimal new entities**: Only AuditLog, Notification, SupportTicket, Settings  
✓ **Extend User model**: Add `is_admin` flag instead of separate AdminUser table  

### 9.3 Frontend Reuse Strategy

✓ **Same UI components**: PageHeader, StatCard, Button, etc.  
✓ **Same API client**: JWT interceptor handles ADMIN role  
✓ **Same auth flow**: Extended with `/admin` route protection  
✓ **New components only for admin-specific UI**: Tables, filters, charts  

### 9.4 Security Approach

✓ **JWT with ADMIN role**: Existing auth system extended  
✓ **Method-level security**: @PreAuthorize on each endpoint  
✓ **Audit logging aspect**: Automatic logging without boilerplate  
✓ **No super-user backdoors**: All actions validated and logged  

---

## 10. DEPENDENCIES & REQUIREMENTS

### Backend Dependencies (Already Exist)
- Spring Boot 3.x
- Spring Security 6.x
- Spring Data JPA
- PostgreSQL driver
- Lombok
- Jackson (JSON)

### New Dependencies (To Add)
- Spring Aspects (for @RequireAdmin annotation)
- Apache POI (for Excel export)
- iText (for PDF export)
- Quartz Scheduler (for metrics cron job)

### Frontend Dependencies (Already Exist)
- React 18+
- React Router v6
- Axios
- Tailwind CSS

### New Frontend Dependencies (Optional)
- Chart.js / Recharts (for dashboard charts)
- React Table (for complex data tables)
- DateFns (for date range picking)

---

## 11. DEPLOYMENT CONSIDERATIONS

### Database Migrations
```sql
-- Run these scripts in order:
1. Add columns to users table
2. Create 6 new tables
3. Create indexes
4. Insert ADMIN role record
5. Create admin user (initial)
```

### Environment Variables (Add to application.properties)
```properties
# Admin Configuration
admin.audit.enabled=true
admin.audit.retention-days=365
admin.notifications.enabled=true
admin.report.max-export-size=50000
```

### Backward Compatibility
✓ All changes are additive (new columns, new tables)  
✓ Existing Owner/Tenant functionality untouched  
✓ No breaking API changes  
✓ Existing frontends continue to work  

---

## 12. TESTING STRATEGY

### Unit Tests
- AdminDashboardService (KPI calculations)
- AdminOwnerService (filters, searches)
- AdminAuditService (logging)
- AdminReportService (report generation)

### Integration Tests
- Admin authentication flow
- Admin creating/modifying subscriptions
- Audit logging on all admin actions
- Report generation with sample data

### E2E Tests
- Admin login → Dashboard → Owner management → Actions → Verify logs
- Payment reconciliation flow
- Support ticket assignment and resolution
- Report generation and export

---

## CONCLUSION

This architecture provides:

1. **Platform-Level Management**: Admin operates at system level, not individual property level
2. **Non-Invasive**: Primarily read + audit, limited modifications
3. **Fully Reusable**: Leverages existing entities, services, and frontend components
4. **Audit Trail**: Every admin action logged for compliance
5. **Scalable**: Clean separation of concerns, extensible design
6. **Secure**: Role-based access control, JWT authentication

**Total Implementation Effort**: 5-6 weeks with phased approach

**Team Size**: 1-2 backend engineers + 1-2 frontend engineers

**Testing Coverage**: Unit + Integration + E2E tests for all modules


