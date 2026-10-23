# ADMIN DASHBOARD - FILE STRUCTURE & LOCATION GUIDE

This document shows exactly where each new file should be created in your project.

---

## BACKEND FILE STRUCTURE

### New Package: `com.krunity.HostelManagment.admin`

```
src/main/java/com/krunity/HostelManagment/
├── admin/                                (NEW)
│   ├── controller/                       (NEW - 14 controllers)
│   │   ├── AdminDashboardController.java
│   │   ├── AdminOwnerController.java
│   │   ├── AdminTenantController.java
│   │   ├── AdminHostelController.java
│   │   ├── AdminPaymentController.java
│   │   ├── AdminAgreementController.java
│   │   ├── AdminSettlementController.java
│   │   ├── AdminSubscriptionController.java
│   │   ├── AdminSupportController.java
│   │   ├── AdminNotificationController.java
│   │   ├── AdminReportController.java
│   │   ├── AdminAuditController.java
│   │   ├── AdminSecurityController.java
│   │   └── AdminSystemController.java
│   │
│   ├── service/                          (NEW - 14 services)
│   │   ├── AdminDashboardService.java
│   │   ├── AdminOwnerService.java
│   │   ├── AdminTenantService.java
│   │   ├── AdminHostelService.java
│   │   ├── AdminPaymentService.java
│   │   ├── AdminAgreementService.java
│   │   ├── AdminSettlementService.java
│   │   ├── AdminSubscriptionService.java
│   │   ├── AdminSupportService.java
│   │   ├── AdminNotificationService.java
│   │   ├── AdminReportService.java
│   │   ├── AdminAuditService.java
│   │   ├── AdminSecurityService.java
│   │   └── AdminSystemService.java
│   │
│   ├── repository/                       (NEW - 6 repositories)
│   │   ├── AdminAuditLogRepository.java
│   │   ├── AdminNotificationRepository.java
│   │   ├── SupportTicketRepository.java
│   │   ├── AdminPaymentReconciliationRepository.java
│   │   ├── AdminSystemSettingRepository.java
│   │   └── PlatformMetricsRepository.java
│   │
│   ├── dto/                              (NEW - 30+ DTOs)
│   │   ├── dashboard/
│   │   │   ├── AdminDashboardMetricsDto.java
│   │   │   ├── RevenueChartDataDto.java
│   │   │   ├── UserGrowthChartDataDto.java
│   │   │   └── CollectionStatusDto.java
│   │   │
│   │   ├── owner/
│   │   │   ├── OwnerProfileAdminDto.java
│   │   │   ├── OwnerStatisticsDto.java
│   │   │   └── OwnerFilterCriteriaDto.java
│   │   │
│   │   ├── tenant/
│   │   │   ├── TenantProfileAdminDto.java
│   │   │   ├── OverdueTenantDto.java
│   │   │   └── TenantFilterCriteriaDto.java
│   │   │
│   │   ├── payment/
│   │   │   ├── AdminPaymentDto.java
│   │   │   ├── PaymentReconciliationDto.java
│   │   │   └── PaymentReportDto.java
│   │   │
│   │   ├── support/
│   │   │   ├── SupportTicketDto.java
│   │   │   ├── SupportTicketReplyDto.java
│   │   │   └── TicketFilterCriteriaDto.java
│   │   │
│   │   ├── report/
│   │   │   ├── RevenueReportDto.java
│   │   │   ├── PaymentReportDto.java
│   │   │   ├── CollectionReportDto.java
│   │   │   ├── UserReportDto.java
│   │   │   ├── AgreementReportDto.java
│   │   │   └── SettlementReportDto.java
│   │   │
│   │   ├── audit/
│   │   │   ├── AdminAuditLogDto.java
│   │   │   └── AuditFilterCriteriaDto.java
│   │   │
│   │   ├── common/
│   │   │   ├── PaginatedAdminResponse.java
│   │   │   ├── AdminFilterCriteria.java
│   │   │   └── AdminErrorResponse.java
│   │   │
│   │   ├── subscription/
│   │   │   ├── AdminSubscriptionDto.java
│   │   │   └── SubscriptionFilterCriteriaDto.java
│   │   │
│   │   ├── agreement/
│   │   │   └── AgreementMonitoringDto.java
│   │   │
│   │   ├── hostel/
│   │   │   ├── HostelMonitoringDto.java
│   │   │   └── OccupancyStatisticsDto.java
│   │   │
│   │   ├── notification/
│   │   │   ├── AdminNotificationDto.java
│   │   │   └── NotificationPreferencesDto.java
│   │   │
│   │   └── system/
│   │       ├── AdminSystemSettingDto.java
│   │       └── SystemHealthDto.java
│   │
│   ├── mapper/                           (NEW - Optional, if using MapStruct)
│   │   ├── AdminOwnerMapper.java
│   │   ├── AdminTenantMapper.java
│   │   ├── AdminPaymentMapper.java
│   │   └── AdminAuditMapper.java
│   │
│   ├── model/                            (NEW - 6 models)
│   │   ├── AdminAuditLog.java
│   │   ├── AdminNotification.java
│   │   ├── SupportTicket.java
│   │   ├── AdminPaymentReconciliation.java
│   │   ├── AdminSystemSetting.java
│   │   └── PlatformMetrics.java
│   │
│   ├── util/                             (NEW - Helper utilities)
│   │   ├── AdminReportGenerator.java
│   │   ├── AdminExportService.java
│   │   ├── AdminSecurityHelper.java
│   │   ├── AdminMetricsCalculator.java
│   │   └── AdminDateRangeValidator.java
│   │
│   └── aspect/                           (NEW - AOP for logging/security)
│       ├── AdminAuditAspect.java
│       ├── AdminSecurityAspect.java
│       └── AdminErrorHandlingAspect.java
│
├── model/                                (EXISTING - MODIFY)
│   └── User.java                         (Add: is_admin, admin_permissions)
│
├── exception/                            (EXISTING - No changes needed)
│   └── GlobalExceptionHandler.java       (Will handle admin errors too)
│
└── config/                               (EXISTING - MODIFY)
    ├── SecurityConfig.java               (Update: Add /admin/* routes)
    └── (New config if needed for admin)
```

### New Database Migration Files

```
database/
├── migrations/
│   ├── V01__Create_Admin_Audit_Logs_Table.sql
│   ├── V02__Create_Admin_Notifications_Table.sql
│   ├── V03__Create_Support_Tickets_Table.sql
│   ├── V04__Create_Admin_Payment_Reconciliation_Table.sql
│   ├── V05__Create_Admin_System_Settings_Table.sql
│   ├── V06__Create_Platform_Metrics_Table.sql
│   ├── V07__Modify_Users_Table_Add_Admin_Columns.sql
│   ├── V08__Modify_Owner_Subscriptions_Add_Suspension_Columns.sql
│   ├── V09__Modify_Transactions_Add_Reconciliation_Columns.sql
│   ├── V10__Create_Admin_Indexes.sql
│   ├── V11__Create_Admin_Views.sql
│   └── V12__Insert_Initial_Admin_Data.sql
```

---

## FRONTEND FILE STRUCTURE

### New Directories in `src/`

```
src/pages/
├── Admin/                                (NEW - 12 pages)
│   ├── Dashboard/
│   │   └── AdminDashboard.jsx
│   │
│   ├── Owners/
│   │   ├── OwnerList.jsx
│   │   └── OwnerDetail.jsx
│   │
│   ├── Tenants/
│   │   ├── TenantList.jsx
│   │   ├── TenantDetail.jsx
│   │   └── OverdueTenantsList.jsx
│   │
│   ├── Hostels/
│   │   ├── HostelList.jsx
│   │   └── HostelDetail.jsx
│   │
│   ├── Subscriptions/
│   │   ├── SubscriptionList.jsx
│   │   └── SubscriptionDetail.jsx
│   │
│   ├── Payments/
│   │   └── PaymentList.jsx
│   │
│   ├── Agreements/
│   │   └── AgreementList.jsx
│   │
│   ├── Support/
│   │   ├── TicketList.jsx
│   │   └── TicketDetail.jsx
│   │
│   ├── Reports/
│   │   └── ReportList.jsx
│   │
│   ├── AuditLogs/
│   │   └── AuditLogList.jsx
│   │
│   ├── Security/
│   │   └── SecurityDashboard.jsx
│   │
│   ├── Settings/
│   │   └── SystemSettings.jsx
│   │
│   └── AdminLayout.jsx

src/components/
├── admin/                                (NEW - 20+ components)
│   ├── tables/
│   │   ├── OwnerDataTable.jsx
│   │   ├── TenantDataTable.jsx
│   │   ├── PaymentDataTable.jsx
│   │   ├── AgreementDataTable.jsx
│   │   ├── TicketDataTable.jsx
│   │   └── AuditLogDataTable.jsx
│   │
│   ├── charts/
│   │   ├── RevenueChart.jsx
│   │   ├── UserGrowthChart.jsx
│   │   ├── CollectionStatusChart.jsx
│   │   ├── OccupancyChart.jsx
│   │   ├── OverdueBreakdownChart.jsx
│   │   └── SubscriptionChart.jsx
│   │
│   ├── modals/
│   │   ├── OwnerActionModal.jsx
│   │   ├── TenantActionModal.jsx
│   │   ├── PaymentReconciliationModal.jsx
│   │   ├── SuspendReasonModal.jsx
│   │   └── TicketReplyModal.jsx
│   │
│   ├── filters/
│   │   ├── AdminFilterBar.jsx
│   │   ├── DateRangePicker.jsx
│   │   ├── StatusFilter.jsx
│   │   └── TierFilter.jsx
│   │
│   ├── cards/
│   │   ├── KPICard.jsx
│   │   ├── OwnerSummaryCard.jsx
│   │   ├── TenantSummaryCard.jsx
│   │   └── AlertCard.jsx
│   │
│   └── sidebar/
│       └── AdminNavigation.jsx

src/services/
├── admin/                                (NEW - 12 services)
│   ├── adminDashboardService.js
│   ├── adminOwnerService.js
│   ├── adminTenantService.js
│   ├── adminHostelService.js
│   ├── adminPaymentService.js
│   ├── adminAgreementService.js
│   ├── adminSubscriptionService.js
│   ├── adminSupportService.js
│   ├── adminNotificationService.js
│   ├── adminReportService.js
│   ├── adminAuditService.js
│   └── adminSecurityService.js

src/hooks/
├── admin/                                (NEW - 4 hooks)
│   ├── useAdminAuth.js
│   ├── useAdminFilters.js
│   ├── useAdminNotifications.js
│   └── useAdminData.js

src/contexts/
├── AdminContext.jsx                      (NEW - Admin-specific context)

src/constants/
├── admin/                                (NEW)
│   ├── adminNavigation.js
│   ├── adminPermissions.js
│   ├── adminFilters.js
│   └── adminValidation.js
```

### Modified Frontend Files

```
src/App.jsx                               (MODIFY - Add admin routes)
src/layouts/DashboardLayout.jsx          (MODIFY - Add admin layout option)
src/constants/navigation.js              (MODIFY - Add admin menu)
src/hooks/useAuthState.js                (MODIFY - Add admin role check)
```

---

## FILE SUMMARY

### Backend Files to Create

**Models**: 6 files (AuditLog, Notification, Ticket, Reconciliation, Setting, Metrics)
**Repositories**: 6 files
**Services**: 14 files
**Controllers**: 14 files
**DTOs**: 30+ files (organized in 11 subdirectories)
**Utilities**: 5 files
**Aspects**: 3 files
**Mappers**: 4 files (optional)

**Total Backend Files**: ~80-90 new Java files

### Frontend Files to Create

**Pages**: 12 files
**Components**: 20+ files (organized in 5 subdirectories)
**Services**: 12 files
**Hooks**: 4 files
**Contexts**: 1 file
**Constants**: 4 files

**Total Frontend Files**: ~55-60 new JSX/JS files

### Configuration Files

**Database Migrations**: 12 SQL migration files
**Application Config**: Updates to existing properties files

---

## NAMING CONVENTIONS

### Backend Naming

**Services**
- Format: `Admin{Module}Service.java`
- Example: `AdminOwnerService.java`, `AdminPaymentService.java`

**Controllers**
- Format: `Admin{Module}Controller.java`
- Example: `AdminOwnerController.java`, `AdminPaymentController.java`

**Repositories**
- Format: `Admin{Entity}Repository.java` or `{Entity}Repository.java`
- Example: `AdminAuditLogRepository.java`, `SupportTicketRepository.java`

**DTOs**
- Format: `{Resource}{Dto}.java` (Input DTOs: `{Resource}RequestDto.java`)
- Example: `OwnerProfileAdminDto.java`, `PaymentReconciliationDto.java`

**Models**
- Format: `{Entity}.java`
- Example: `AdminAuditLog.java`, `SupportTicket.java`

### Frontend Naming

**Pages**
- Format: `{Module}Page.jsx` or `{Module}.jsx`
- Example: `AdminOwnerList.jsx`, `AdminDashboard.jsx`

**Components**
- Format: `{Component}Component.jsx` or just `{Component}.jsx`
- Example: `OwnerDataTable.jsx`, `RevenueChart.jsx`

**Services**
- Format: `admin{Module}Service.js`
- Example: `adminOwnerService.js`, `adminDashboardService.js`

**Hooks**
- Format: `use{HookName}.js`
- Example: `useAdminAuth.js`, `useAdminFilters.js`

---

## PACKAGE ORGANIZATION (Backend)

```
com.krunity.HostelManagment
├── admin
│   ├── controller         ← HTTP endpoints
│   ├── service            ← Business logic
│   ├── repository          ← Database queries
│   ├── dto                 ← Request/Response objects
│   ├── model               ← JPA entities
│   ├── mapper              ← DTO mappers (optional)
│   ├── util                ← Utility classes
│   └── aspect              ← AOP aspects (logging, security)
├── controller              (existing)
├── service                 (existing)
├── repository              (existing)
├── model                   (existing)
├── dto                     (existing)
├── exception               (existing)
├── security                (existing)
└── config                  (existing)
```

---

## IMPORT STATEMENTS (Common)

### Backend

**Service Classes**
```java
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.UUID;
```

**Controller Classes**
```java
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.List;
import org.springframework.data.domain.Page;
```

**Model Classes**
```java
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;
import java.util.UUID;
```

**DTO Classes**
```java
import lombok.*;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonProperty;
```

### Frontend

**Page Components**
```jsx
import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { PageHeader, Button, EmptyState } from '../components/ui'
```

**Service Files**
```javascript
import apiClient from '../apiClient'

export const admin{Module}Service = {
  // API methods
}
```

**Hook Files**
```javascript
import { useEffect, useState } from 'react'
import apiClient from '../services/apiClient'
```

---

## EXECUTION ORDER FOR FILE CREATION

### Phase 1: Backend Models & Repositories
1. Create model classes (6 files)
2. Create repositories (6 files)
3. Create migration scripts (12 files)

### Phase 2: Backend Services
4. Create service interfaces/classes (14 files)
5. Create utility classes (5 files)
6. Create AOP aspects (3 files)

### Phase 3: Backend DTOs
7. Create DTO classes (30+ files)
8. Create mappers (4 files, optional)

### Phase 4: Backend Controllers
9. Create controller classes (14 files)
10. Update SecurityConfig for admin routes

### Phase 5: Frontend Services
11. Create frontend services (12 files)
12. Create hooks (4 files)
13. Create constants (4 files)

### Phase 6: Frontend Components
14. Create components (20+ files)
15. Create pages (12 files)
16. Create layout (1 file)

### Phase 7: Configuration
17. Update App.jsx with routes
18. Update DashboardLayout.jsx
19. Update navigation.js

---

## FILE SIZE ESTIMATES

### Typical File Sizes

**Service Class**: 400-800 lines
**Controller Class**: 300-500 lines
**DTO Class**: 50-150 lines
**Model Class**: 100-200 lines
**Repository Interface**: 30-80 lines
**Frontend Page**: 200-500 lines
**Frontend Component**: 100-400 lines
**Frontend Service**: 150-300 lines
**Hook**: 30-100 lines

### Total Code Estimate

**Backend**: ~15,000-20,000 lines of Java
**Frontend**: ~8,000-12,000 lines of JSX/JS
**Tests**: ~5,000-10,000 lines
**SQL**: ~1,000-1,500 lines

**Grand Total**: ~30,000-45,000 lines of code

---

**Last Updated**: September 2026


