# ADMIN DASHBOARD - ARCHITECTURE SUMMARY

**Executive Summary**: Complete technical architecture for platform-level admin dashboard  
**Status**: Ready for Implementation  
**Created**: September 2026

---

## QUICK REFERENCE

### Three Key Documents

1. **ADMIN_ARCHITECTURE.md** - Complete technical design
   - Database design (6 new tables, 5 table modifications)
   - API structure (120+ endpoints across 12 modules)
   - Frontend architecture (12 pages, 20+ components)
   - Integration points and access control

2. **ADMIN_API_REFERENCE.md** - Detailed API specification
   - Complete endpoint reference with query parameters
   - Request/response formats for all endpoints
   - Error codes and HTTP status codes
   - Example payloads for each endpoint

3. **ADMIN_IMPLEMENTATION_CHECKLIST.md** - Step-by-step implementation guide
   - Database setup (tables, indexes, views)
   - Backend setup (14 services, 14 controllers, 30+ DTOs)
   - Frontend setup (12 pages, 20+ components, 12 services)
   - Testing strategy and deployment plan

---

## ARCHITECTURE AT A GLANCE

### Core Principle
**Admin is a platform-level role that manages the overall system without interfering with Owner/Tenant operations**

```
Platform Level (Admin)
    ├── Managers: User accounts, subscriptions, payments, support
    ├── Access: All data across all owners and tenants
    ├── Permissions: Read, audit, manage, moderate
    └── Actions: Monitored, logged, auditable

    ↓ Supervises ↓

Property Level (Owner) ← → Residence Level (Tenant)
    ├── Manages: Hostels, rooms, agreements
    │
    └── Operations: Payment collection, tenant management
```

### Key Design Decisions

1. **Single ADMIN Role**
   - No hierarchy (super-admin, moderator, etc.)
   - Simpler initial implementation
   - Can be extended later if needed

2. **Non-Destructive by Default**
   - Admin primarily reads and audits
   - Limited modifications (suspend, update tier)
   - Cannot override core operational decisions
   - All actions logged and auditable

3. **Minimal New Data**
   - Reuses existing User, Transaction, Agreement entities
   - Only 6 new tables (AuditLog, Notification, SupportTicket, etc.)
   - Extends User model with `is_admin` flag

4. **Complete Audit Trail**
   - All admin actions logged automatically
   - Before/after values captured
   - IP address and user agent recorded
   - Helps with compliance and debugging

---

## DATABASE ARCHITECTURE

### New Tables (6)

| Table | Purpose | Key Columns |
|-------|---------|-------------|
| `admin_audit_logs` | Track all admin actions | admin_id, action, entity_type, old_values, new_values, timestamp |
| `admin_notifications` | Admin in-app alerts | admin_id, title, type, priority, is_read, created_at |
| `support_tickets` | User support requests | user_id, assigned_admin_id, title, status, category, priority |
| `admin_payment_reconciliation` | Failed payment fixes | transaction_id, admin_id, reason, original_status, new_status |
| `admin_system_settings` | Platform configuration | setting_key, setting_value, setting_type, updated_by |
| `platform_metrics` | Cached daily KPIs | metric_date, total_users, revenue, collection_rate (computed daily) |

### Modified Tables (5)

| Table | Changes |
|-------|---------|
| `users` | Add: is_admin, admin_permissions, last_login_at, login_attempts, locked_until |
| `owner_subscriptions` | Add: suspension_reason, suspended_at, suspension_by_admin |
| `transactions` | Add: reconciled_by_admin, reconciliation_reason, reconciled_at |

### Key Relationships

```
users (is_admin=true)
    ├─ admin_audit_logs (logs all actions)
    ├─ admin_notifications (receives alerts)
    ├─ support_tickets (assigned tickets)
    └─ admin_system_settings (manages config)

support_tickets (user_id → users)
    ├─ Reporter: Owner or Tenant
    ├─ Assigned to: Admin
    └─ Related to: Any entity (Agreement, Hostel, etc.)
```

---

## API ARCHITECTURE

### 12 API Modules (120+ Endpoints)

| Module | Purpose | Key Endpoints |
|--------|---------|---------------|
| Dashboard | System KPIs and charts | /metrics, /revenue-chart, /user-growth, /collection-status |
| Owners | Owner account management | /list, /{id}, /{id}/subscription, /{id}/suspend, /{id}/statistics |
| Hostels | Property monitoring | /list, /{id}, /{id}/occupancy, /{id}/revenue |
| Tenants | Tenant account management | /list, /{id}, /overdue, /{id}/suspend, /{id}/payment-history |
| Subscriptions | Tier management | /list, /{id}, /upgrade, /downgrade, /billing-report |
| Payments | Payment monitoring | /list, /{id}, /failed, /{id}/reconcile, /settlement-report |
| Agreements | Agreement monitoring | /list, /{id}, /active, /settled |
| Support | Ticket management | /tickets, /{id}, /{id}/assign, /{id}/reply, /{id}/resolve |
| Notifications | Admin alerts | /list, /{id}/read, /preferences |
| Reports | Analytics and export | /revenue-report, /payment-report, /collection-report, /export |
| Audit | Activity logs | /logs, /by-admin/{id}, /by-entity |
| System | Configuration and health | /settings, /health, /database-stats, /backup |

### Response Format (Standardized)

**Paginated List Response**
```json
{
  "success": true,
  "data": [{ /* items */ }],
  "pagination": {
    "page": 1,
    "pageSize": 20,
    "totalItems": 150,
    "totalPages": 8
  },
  "timestamp": "2026-09-15T10:30:00Z"
}
```

**Single Item Response**
```json
{
  "success": true,
  "data": { /* item */ },
  "timestamp": "2026-09-15T10:30:00Z"
}
```

**Error Response**
```json
{
  "success": false,
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Invalid input",
    "details": { /* validation details */ }
  },
  "timestamp": "2026-09-15T10:30:00Z"
}
```

### Authentication & Authorization

```
1. Admin logs in → POST /users/login (existing)
2. Backend returns JWT with ADMIN role
3. All requests include: Authorization: Bearer {token}
4. SecurityConfig validates ADMIN role for /admin/* routes
5. Method-level @PreAuthorize("hasRole('ADMIN')" on each endpoint
6. All actions automatically logged to admin_audit_logs
```

---

## BACKEND IMPLEMENTATION SUMMARY

### Services (14)
```
AdminDashboardService      → KPI calculations, chart data
AdminOwnerService          → Owner list, search, statistics
AdminTenantService         → Tenant list, status management
AdminHostelService         → Hostel monitoring, occupancy
AdminPaymentService        → Payment list, reconciliation
AdminAgreementService      → Agreement monitoring
AdminSettlementService     → Settlement monitoring
AdminSubscriptionService   → Tier management, billing
AdminSupportService        → Ticket CRUD, assignment
AdminNotificationService   → Create/read notifications
AdminReportService         → Report generation, export
AdminAuditService          → Log queries
AdminSecurityService       → Login tracking, account locks
AdminSystemService         → Settings, health, backups
```

### Controllers (14)
- Each controller handles its module's endpoints
- Full CRUD operations where applicable
- Proper HTTP status codes (200, 201, 400, 403, 404, 500)
- Comprehensive error handling

### DTOs (30+)
```
Input DTOs:      AdminFilterCriteria, OwnerActionDto, PaymentReconciliationDto
Output DTOs:     AdminDashboardMetricsDto, OwnerProfileAdminDto, AdminPaymentDto
Response DTOs:   PaginatedAdminResponse<T>, AdminErrorResponse
List DTOs:       Various *ListDto classes
```

### Repositories (6)
- AdminAuditLogRepository
- AdminNotificationRepository
- SupportTicketRepository
- AdminPaymentReconciliationRepository
- AdminSystemSettingRepository
- PlatformMetricsRepository

---

## FRONTEND IMPLEMENTATION SUMMARY

### Pages (12)
```
AdminDashboard
AdminOwnerList + OwnerDetail
AdminTenantList + TenantDetail
AdminHostelList
AdminPaymentList
AdminSubscriptionList
AdminAgreementList
AdminTicketList + TicketDetail
AdminReportList
AdminAuditLog
AdminSettings
AdminLayout (main wrapper)
```

### Components (20+)
```
Tables:       OwnerDataTable, TenantDataTable, PaymentDataTable, etc. (6)
Charts:       RevenueChart, UserGrowthChart, CollectionChart, etc. (6)
Modals:       OwnerActionModal, PaymentReconciliationModal, etc. (5)
Filters:      AdminFilterBar, DateRangePicker, StatusFilter, etc. (4)
Navigation:   AdminNavigation, AdminLayout (2)
```

### Services (12)
- adminDashboardService.js
- adminOwnerService.js
- adminTenantService.js
- adminHostelService.js
- adminPaymentService.js
- adminAgreementService.js
- adminSubscriptionService.js
- adminSupportService.js
- adminNotificationService.js
- adminReportService.js
- adminAuditService.js
- adminSecurityService.js

### Hooks (4)
- useAdminAuth() - Check admin role
- useAdminFilters() - Manage filters
- useAdminNotifications() - Real-time alerts
- useAdminData() - Fetch/cache data

---

## ADMIN NAVIGATION MENU

```
Admin Dashboard (Main Overview)
│
├─ Owners
│  ├─ All Owners
│  ├─ Subscriptions
│  └─ Search
│
├─ Hostels
│  ├─ All Hostels
│  └─ Occupancy
│
├─ Tenants
│  ├─ All Tenants
│  ├─ Overdue
│  └─ Search
│
├─ Subscriptions
│  ├─ Active Plans
│  ├─ Expiring Soon
│  └─ Billing
│
├─ Payments
│  ├─ All Transactions
│  ├─ Failed Payments
│  └─ Reconciliation
│
├─ Agreements
│  ├─ All Agreements
│  ├─ Active
│  └─ Settled
│
├─ Support
│  ├─ Open Tickets
│  ├─ Assigned to Me
│  └─ Statistics
│
├─ Notifications
│
├─ Reports
│  ├─ Revenue Report
│  ├─ Payment Report
│  ├─ Collection Report
│  └─ Export
│
├─ Audit Logs
│
├─ Security
│  ├─ Login Logs
│  └─ Suspicious Activity
│
└─ Settings
   ├─ System Settings
   └─ Backup/Restore
```

---

## ACCESS CONTROL MATRIX

### Who Can Do What

| Resource | Owner | Tenant | Admin | Notes |
|----------|-------|--------|-------|-------|
| **User List** | Own | Own | All | Admin sees system-wide |
| **Hostels** | Own | View | View all | Admin read-only |
| **Payments** | Collect | Pay | Monitor/reconcile | Admin can fix failed |
| **Subscriptions** | View | N/A | Manage | Admin upgrades/downgrades |
| **Support** | Create | Create | Assign/resolve | Admin moderates |
| **Audit Logs** | N/A | N/A | View all | Complete accountability |
| **Reports** | Own reports | N/A | Platform reports | Admin sees all data |

---

## SECURITY ARCHITECTURE

### Authentication Flow
```
1. Admin login → POST /users/login
2. Username + Password validated
3. JWT token generated with role=ADMIN
4. Token stored in localStorage (same as owner/tenant)
5. All requests include: Authorization: Bearer {token}
6. SecurityFilter validates JWT + checks role
7. 401 → Logout and redirect to /login
8. 403 → Access denied (non-admin)
```

### Authorization Flow
```
1. Admin requests: GET /admin/owners
2. SecurityFilter extracts JWT and validates
3. Role check: hasRole('ADMIN') → pass
4. Method-level @PreAuthorize check → pass
5. AuditAspect logs the action
6. Service executes business logic
7. Response returned to admin
8. Action logged to admin_audit_logs
```

### Audit Logging
```
Every admin action automatically:
- Records admin user ID
- Records action type (CREATE, READ, UPDATE, DELETE, APPROVE, REJECT)
- Records entity type and ID
- Captures before/after values (for updates)
- Records timestamp
- Records IP address and user agent
- Records success/failure status
- Records error message (if failed)
→ Stored in admin_audit_logs for compliance
```

---

## IMPLEMENTATION TIMELINE

### Phase 1: Foundation (Week 1) - 5 days
- [ ] Database setup (tables, indexes, views)
- [ ] Update SecurityConfig for ADMIN role
- [ ] Create base service/controller structure
- [ ] Setup project folders

### Phase 2: Dashboard & Core (Week 2) - 5 days
- [ ] AdminDashboardService + Controller
- [ ] AdminAuditService (logging)
- [ ] Dashboard page + KPI cards
- [ ] Revenue/User Growth charts

### Phase 3: Owner Management (Week 2-3) - 4 days
- [ ] AdminOwnerService + Controller
- [ ] Owner list + filter
- [ ] Owner detail page + stats
- [ ] Subscription management modal

### Phase 4: Tenant & Hostel (Week 3) - 3 days
- [ ] AdminTenantService + Controller
- [ ] AdminHostelService + Controller
- [ ] Tenant/Hostel list pages
- [ ] Status update modals

### Phase 5: Payment & Reports (Week 4) - 5 days
- [ ] AdminPaymentService + Controller
- [ ] AdminReportService + Report generators
- [ ] Payment reconciliation modal
- [ ] Report export (CSV/PDF)

### Phase 6: Support & Finish (Week 4-5) - 4 days
- [ ] AdminSupportService + Controller
- [ ] Ticket list, detail, assignment
- [ ] AdminSystemService + Settings page
- [ ] Testing and bug fixes

**Total: 5 weeks (26 work days)**

---

## TESTING STRATEGY

### Backend Testing
```
Unit Tests:
- AdminDashboardService KPI calculations
- AdminAuditService logging
- AdminReportService report generation
- Validation logic

Integration Tests:
- Admin authentication flow
- Owner suspension workflow
- Payment reconciliation workflow
- Audit log creation

E2E Tests:
- Login → Dashboard → Owner management
- Payment reconciliation workflow
- Ticket assignment and resolution
- Report generation and export
```

### Frontend Testing
```
Component Tests:
- OwnerDataTable pagination/filtering
- Chart rendering with sample data
- Modal open/close behavior
- Form validation

Integration Tests:
- Page data loading
- Navigation between pages
- Filter application
- Action execution

E2E Tests:
- Login flow
- Navigate to admin dashboard
- Search and filter owners
- Perform admin action
- Verify result
```

---

## PERFORMANCE CONSIDERATIONS

### Database Optimization
```
✓ Indexes on:
  - admin_audit_logs(admin_id, created_at DESC)
  - admin_notifications(admin_id, is_read, created_at DESC)
  - support_tickets(status, created_at DESC)
  - transactions(status, created_at DESC)
  - users(is_admin)

✓ Views for common aggregations:
  - vw_admin_dashboard_metrics
  - vw_owner_statistics
  - vw_collection_status

✓ Caching strategy:
  - Platform metrics cached daily
  - Owner statistics cached per request
  - User counts cached hourly
```

### Frontend Optimization
```
✓ Lazy loading for pages
✓ Pagination for large lists (20-100 items per page)
✓ Debounced search queries
✓ Chart rendering optimization
✓ Table virtualization for 1000+ rows
✓ API response caching where appropriate
```

---

## MONITORING & MAINTENANCE

### Health Checks
```
Daily:
- Platform metrics computation
- Audit log archival (older than 1 year)
- Backup execution

Weekly:
- Performance review
- Error rate monitoring
- Database statistics

Monthly:
- Storage space review
- Audit log retention review
- System optimization
```

### Alerts
```
Critical:
- Database errors
- Payment gateway failures
- Admin authentication failures
- System crashes

High:
- Payment reconciliation failures
- Ticket SLA violations
- High error rates

Normal:
- Subscription expiry warnings
- Overdue payment alerts
- System capacity warnings
```

---

## WHAT'S REUSED FROM EXISTING SYSTEM

✓ **User model** - Extended with is_admin flag
✓ **Authentication** - Existing JWT system + ADMIN role
✓ **Transaction entity** - For payment monitoring
✓ **Agreement entity** - For monitoring, no changes
✓ **All existing DTOs** - Reused in responses
✓ **UI component library** - Button, PageHeader, StatCard, etc.
✓ **API client** - Existing axios wrapper with JWT interceptor
✓ **Error handling** - GlobalExceptionHandler works for admin APIs
✓ **Security patterns** - Existing SecurityConfig extended
✓ **Database conventions** - Same entity design patterns
✓ **Validation patterns** - Existing validation framework used

---

## WHAT'S NEW

✗ **6 new database tables**
✗ **14 backend services**
✗ **14 backend controllers**
✗ **30+ new DTOs**
✗ **12 new frontend pages**
✗ **20+ new frontend components**
✗ **12 new frontend services**
✗ **4 new frontend hooks**
✗ **120+ new API endpoints**
✗ **Complete audit trail system**
✗ **Support ticket system**
✗ **System configuration management**

---

## NEXT STEPS

1. **Review this architecture** - Ensure it matches your requirements
2. **Get stakeholder sign-off** - Confirm scope and timeline
3. **Setup development environment** - Database, IDE, dependencies
4. **Begin Phase 1** - Start with database setup
5. **Follow implementation checklist** - Ensure nothing is missed
6. **Test thoroughly** - Unit + Integration + E2E
7. **Deploy to staging** - Get feedback before production
8. **Deploy to production** - Monitor closely

---

## SUPPORT & FUTURE

### Future Enhancements (Phase 2+)
- Real-time WebSocket notifications
- Advanced analytics dashboards
- Bulk operations (suspend multiple users)
- Custom report builder
- Admin role hierarchy
- Two-factor authentication for admin
- IP whitelisting for admin access

### Document Updates
- This architecture is static (no code changes)
- Update as you build and discover edge cases
- Maintain version history
- Share with team regularly

---

**Architecture Version**: 1.0  
**Status**: Ready for Implementation  
**Last Updated**: September 2026  
**Next Review**: After Phase 1 Complete


