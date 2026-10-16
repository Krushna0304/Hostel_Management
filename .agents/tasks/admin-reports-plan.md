# Implementation Plan: Admin Reports Module

## Executive Summary

This plan implements a **Stripe Dashboard-quality** Admin Reports Module with enterprise SaaS best practices. The module provides 6 report types (Revenue, Payment, Collection, User, Settlement, Agreement) with advanced features: interactive charts, preset date ranges, comparison mode, KPI trend cards, advanced filtering, and professional exports.

**Status:** No existing implementation found. This is a greenfield module with opportunity to set industry-standard patterns.

**Purpose:** Provide admin users with a world-class analytics experience comparable to Stripe Dashboard, Salesforce Analytics, and Intercom Reports - clean, fast, intuitive, with gorgeous data visualization and zero-friction UX.

**Key Differentiators:**
- 🎨 Beautiful data visualization with Recharts library
- 📊 KPI cards with trend indicators (↑ 12% vs last period)
- 🔄 Comparison mode (current vs previous period)
- ⚡ Preset date ranges (Today, Last 7/30/90 days, This Month, etc.)
- 🎯 Smart loading skeletons (not just spinners)
- 🔍 Advanced filtering with multi-select and search
- 📁 Professional CSV/PDF exports with company branding
- 📱 Fully responsive mobile design
- ♿ WCAG 2.1 AA accessibility compliance

## Industry-Standard SaaS Features (Phase 1 Priority)

### 1. Enhanced UI/UX Components
- **Preset Date Ranges**: Quick selection buttons (Today, Yesterday, Last 7/30/90 days, This Month, Last Month, This Quarter, Custom Range)
- **Comparison Mode Toggle**: "Compare to previous period" checkbox with trend indicators
- **Filter Pills**: Visual chips showing active filters with X to clear
- **Loading Skeletons**: Shimmer effect during data fetch (not spinners)
- **Empty States**: Helpful messages ("No data for selected period. Try expanding your date range.")

### 2. Data Visualization (using Recharts)
- **Line Charts**: Revenue trends, user growth over time
- **Bar Charts**: Payment mode breakdown, collection by owner
- **Area Charts**: Cumulative revenue
- **Donut Charts**: Status distribution (pending/completed/failed)
- **Interactive Features**: Hover tooltips with detailed data, responsive design

### 3. KPI Summary Cards
- **Large Number Display**: Primary metric in ₹50,00,000 format
- **Trend Indicators**: ↑ 12% (green) or ↓ 5% (red) vs previous period
- **Sparklines**: Mini trend chart in card corner
- **Period Context**: "vs last month" subtitle

### 4. Advanced Filtering
- **Multi-Select Dropdowns**: Select multiple owners, statuses
- **Search with Autocomplete**: Owner name search
- **Smart Presets**: "High Risk Owners" (collection rate < 80%)
- **Filter Persistence**: Remember last used filters in localStorage

### 5. Export Enhancements
- **Format Options**: CSV (Excel-friendly), PDF (formatted), XLSX (with charts)
- **Customization**: Choose columns, include/exclude charts
- **Download History**: Track last 10 exports
- **Async Generation**: Large exports processed in background

### 6. Performance Optimizations
- **Lazy Loading**: Load tab data only when visible
- **Backend Caching**: 5-minute cache for identical queries
- **Debounced Filters**: 300ms delay before API call
- **Request Cancellation**: Cancel pending requests on filter change

### 7. Mobile Responsiveness
- **Card Layout**: Stack cards vertically on mobile
- **Touch-Friendly**: Large tap targets (44px minimum)
- **Horizontal Scroll**: Tables scroll horizontally
- **Simplified View**: Key metrics first, details collapsible

### 8. Accessibility
- **Keyboard Navigation**: Full keyboard support (Tab, Enter, Esc)
- **ARIA Labels**: Proper screen reader support
- **Color Contrast**: WCAG 2.1 AA compliant (4.5:1 minimum)
- **Focus Indicators**: Visible focus states

## Repository Analysis

### Existing Query Methods (Can be reused)
- **TransactionRepository**: `findByStatusAndCreatedAtAfter`, `findByCreatedAtBetweenAndStatus`, `findByCreatedAtAfterOrderByCreatedAtDesc`
- **UserRepository**: `findByRole_NameAndIsAdminFalse`, `findByRole_NameAndCreatedAtAfter`, `findByRole_NameAndCreatedAtBetween`
- **PaymentRequestScheduleRepository**: `findByPaymentStatusAndDueDateBefore`, `findByDueDateAndPaymentStatusIn`, `findByDueDateBeforeAndPaymentStatusIn`
- **AgreementRepository**: `findByOwnerId`, `countByHostelIdAndStatus` (default method, needs custom query)

### Missing Query Methods (Need to be added)
1. **TransactionRepository**: 
   - `findByCreatedAtBetween` (for total transactions without status filter)
   - `findByCreatedAtBetweenAndMode` (for mode breakdown)
   
2. **AgreementRepository**: 
   - `findByCreatedAtBetween` (for agreement report)
   - `countByStatus` (for agreement status counts)
   - Custom MongoDB queries for status-based filtering with date ranges

3. **TenantPaymentPlanRepository** (if exists):
   - Query methods for collection report aggregation

## Implementation Plan

---

### 0. Install required frontend dependencies

**Purpose:** Add Recharts library for professional data visualization and date-fns for date manipulation.

**Commands:**
```bash
cd d:\Last Project\HostelManagement_Frontend
npm install recharts date-fns
```

**Why Recharts?**
- Industry standard for React charts (used by Stripe, Airbnb)
- Responsive and accessible out of the box
- Composable components matching React patterns
- Excellent TypeScript support and documentation

**Files:** None (dependency installation only)

**Verification:** Run `npm list recharts date-fns` - should show installed versions without errors.

---

### 1. Create AdminReportDto.java with all nested DTOs

**Purpose:** Define complete DTO structure for all 6 report types following AdminHostelDto pattern.

**Files:** 
- `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\dto\AdminReportDto.java` (create new)

**Structure:**
```java
public class AdminReportDto {
    // Common
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DateRangeFilter {
        private LocalDate dateFrom;
        private LocalDate dateTo;
        private String ownerId; // Optional UUID as String
    }
    
    // 10.1 Revenue Report
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RevenueReportResponse {
        private String reportType; // "REVENUE"
        private DateRange dateRange;
        private String groupBy;
        private List<RevenueDataPoint> data;
        private RevenueSummary summary;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RevenueDataPoint {
        private String period; // "2026-06" format
        private String totalRevenue;
        private String collectedRevenue;
        private String pendingRevenue;
        private Integer transactionCount;
        private String avgTransactionValue;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RevenueSummary {
        private String totalRevenue;
        private String totalCollected;
        private String totalPending;
        private Double collectionRate;
    }
    
    // 10.2 Payment Report
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PaymentReportResponse {
        private String reportType; // "PAYMENT"
        private DateRange dateRange;
        private PaymentSummary summary;
        private Map<String, ModeBreakdown> modeBreakdown;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PaymentSummary {
        private Integer totalPayments;
        private Integer completedPayments;
        private Integer failedPayments;
        private Integer pendingPayments;
        private String totalAmount;
        private String completedAmount;
        private String failedAmount;
        private String pendingAmount;
        private Double successRate;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ModeBreakdown {
        private Integer count;
        private String amount;
        private Double successRate;
    }
    
    // 10.3 Collection Report
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CollectionReportResponse {
        private String reportType; // "COLLECTION"
        private DateRange dateRange;
        private CollectionSummary summary;
        private List<OwnerCollection> byOwner;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CollectionSummary {
        private String totalDue;
        private String collected;
        private String pending;
        private String overdue;
        private Double collectionRate;
        private Integer daysOverdue;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class OwnerCollection {
        private UUID ownerId;
        private String ownerName;
        private String totalDue;
        private String collected;
        private String pending;
        private Double collectionRate;
    }
    
    // 10.4 User Report
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UserReportResponse {
        private String reportType; // "USER"
        private DateRange dateRange;
        private UserSummary summary;
        private List<MonthlyGrowth> monthlyGrowth;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UserSummary {
        private Integer totalUsers;
        private Integer owners;
        private Integer tenants;
        private Integer admins;
        private Integer newOwnersMonthly;
        private Integer newTenantsMonthly;
        private Integer activeUsers;
        private Integer inactiveUsers;
        private Double activeRate;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class MonthlyGrowth {
        private String month; // "2026-06"
        private Integer owners;
        private Integer tenants;
        private Integer admins;
    }
    
    // 10.5 Settlement Report
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SettlementReportResponse {
        private String reportType; // "SETTLEMENT"
        private DateRange dateRange;
        private SettlementSummary summary;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SettlementSummary {
        private Integer totalSettlements;
        private Integer pendingSettlements;
        private Integer approvedSettlements;
        private Integer rejectedSettlements;
        private Integer completedSettlements;
        private String totalAmount;
        private Integer avgResolutionDays;
    }
    
    // 10.6 Agreement Report
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AgreementReportResponse {
        private String reportType; // "AGREEMENT"
        private DateRange dateRange;
        private AgreementSummary summary;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AgreementSummary {
        private Integer totalAgreements;
        private Integer activeAgreements;
        private Integer settledAgreements;
        private Integer draftAgreements;
        private String avgAgreementValue;
        private Integer avgTenancyDays;
    }
    
    // 10.7 Export
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ExportRequest {
        private String reportType;
        private LocalDate dateFrom;
        private LocalDate dateTo;
        private String format; // "CSV" | "PDF" | "EXCEL"
        private Boolean includeCharts;
    }
    
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ExportResponse {
        private Boolean success;
        private String downloadUrl;
        private String fileName;
        private String fileSize;
    }
    
    // Common DateRange
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DateRange {
        private String from; // ISO date string
        private String to;
    }
}
```

**Verification:** Run `cd d:\Last Project\HostelManagment_Backend && mvn clean compile` - compilation should succeed without errors.

---

### 2. Add missing repository query methods

**Purpose:** Add custom query methods needed for report aggregation that don't exist in current repositories.

**Files to modify:**

**2a. TransactionRepository.java**
```java
// Add these methods at the end before closing brace:

// For payment report - all transactions in date range
@Query("SELECT t FROM Transaction t WHERE t.createdAt BETWEEN :startDate AND :endDate")
List<Transaction> findByCreatedAtBetween(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);

// For mode breakdown
@Query("SELECT t FROM Transaction t WHERE t.createdAt BETWEEN :startDate AND :endDate AND t.mode = :mode")
List<Transaction> findByCreatedAtBetweenAndMode(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("mode") TransactionMode mode);
```

**2b. AgreementRepository.java**
```java
// Add these MongoDB query methods:

// Find agreements created in date range
@Query("{ 'createdAt': { $gte: ?0, $lte: ?1 } }")
List<Agreement> findByCreatedAtBetween(Instant startDate, Instant endDate);

// Count by status globally
default long countByStatus(AgreementStatus status) {
    return findAll().stream().filter(a -> a.getStatus() == status).count();
}

// For agreement report with date filter
@Query("{ 'createdAt': { $gte: ?0, $lte: ?1 }, 'status': ?2 }")
List<Agreement> findByCreatedAtBetweenAndStatus(Instant startDate, Instant endDate, AgreementStatus status);
```

**Files:**
- `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\repository\TransactionRepository.java`
- `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\repository\AgreementRepository.java`

**Verification:** Run `cd d:\Last Project\HostelManagment_Backend && mvn clean compile` - no compilation errors.

---

### 3. Create AdminReportService.java with all business logic

**Purpose:** Implement service layer with methods for all 6 report types plus export, following AdminHostelService pattern.

**Files:**
- `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\AdminReportService.java` (create new)

**Service Method Signatures:**
```java
@Service
@Slf4j
public class AdminReportService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final PaymentRequestScheduleRepository scheduleRepository;
    private final AgreementRepository agreementRepository;
    private final TenantPaymentPlanRepository paymentPlanRepository;

    // Constructor injection
    public AdminReportService(...) { ... }

    // 10.1 Revenue Report
    public RevenueReportResponse getRevenueReport(
            LocalDate dateFrom, 
            LocalDate dateTo, 
            String groupBy, 
            UUID ownerId) {
        // Query transactions by date range
        // Filter by ownerId if provided (through plan -> roomAllotment -> room -> hostel -> owner)
        // Group by period (daily/weekly/monthly)
        // Calculate totals, collected, pending
        // Build RevenueDataPoint for each period
        // Calculate summary statistics
    }

    // 10.2 Payment Report
    public PaymentReportResponse getPaymentReport(
            LocalDate dateFrom,
            LocalDate dateTo,
            TransactionStatus status,
            TransactionMode mode) {
        // Query all transactions in date range
        // Filter by status and mode if provided
        // Count by status (COMPLETED, FAILED, PENDING, etc.)
        // Sum amounts by status
        // Calculate success rate
        // Group by mode (ONLINE, CASH) for breakdown
    }

    // 10.3 Collection Report
    public CollectionReportResponse getCollectionReport(
            LocalDate dateFrom,
            LocalDate dateTo,
            UUID ownerId) {
        // Query payment schedules in date range
        // Calculate total due, collected, pending, overdue
        // Group by owner if needed
        // Calculate collection rate
        // Calculate average days overdue
    }

    // 10.4 User Report
    public UserReportResponse getUserReport(
            LocalDate dateFrom,
            LocalDate dateTo) {
        // Query users by role and creation date
        // Count total, active, inactive by role
        // Group by month for growth chart
        // Calculate active rate
    }

    // 10.5 Settlement Report
    public SettlementReportResponse getSettlementReport(
            LocalDate dateFrom,
            LocalDate dateTo) {
        // Query agreements with status SETTLEMENT_REQUESTED, SETTLED
        // Count by status
        // Calculate total amount from rent
        // Calculate average resolution days (createdAt to activatedAt)
    }

    // 10.6 Agreement Report
    public AgreementReportResponse getAgreementReport(
            LocalDate dateFrom,
            LocalDate dateTo) {
        // Query agreements in date range
        // Count by status (ACTIVE, SETTLED, DRAFT, etc.)
        // Calculate average agreement value (rent)
        // Calculate average tenancy days (endDate - startDate)
    }

    // 10.7 Export Report
    public ExportResponse exportReport(ExportRequest request) {
        // Generate report based on reportType
        // Convert to requested format (CSV/PDF/EXCEL)
        // Save file to temporary location
        // Return download URL
        // For now, return stub with message "Export functionality coming soon"
    }

    // Helper methods
    private String formatAmount(Long amountInPaise) {
        return String.format("%.2f", amountInPaise / 100.0);
    }

    private Double calculatePercentage(long part, long total) {
        return total > 0 ? (part * 100.0 / total) : 0.0;
    }

    private String periodFormat(LocalDateTime date, String groupBy) {
        // Format date based on groupBy: "daily" -> "2026-06-15", "monthly" -> "2026-06"
    }
}
```

**Key Implementation Notes:**
- Use existing repository query methods where available
- Convert amounts from paise (Long) to rupees (String with 2 decimals) using formatAmount
- Handle null/empty results gracefully
- Log all operations for audit trail
- Follow transaction isolation patterns from AdminHostelService
- Export functionality returns stub message initially (full implementation in phase 2)

**Files:**
- `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\AdminReportService.java`

**Verification:** Run `cd d:\Last Project\HostelManagment_Backend && mvn clean compile` - service should compile successfully.

---

### 4. Create AdminReportController.java with all endpoints

**Purpose:** Implement REST controller with 7 endpoints matching ADMIN_API_REFERENCE.md spec, following AdminHostelController pattern.

**Files:**
- `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\controller\AdminReportController.java` (create new)

**Controller Structure:**
```java
@RestController
@RequestMapping("/admin/reports")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@Slf4j
public class AdminReportController {

    private final AdminReportService adminReportService;

    public AdminReportController(AdminReportService adminReportService) {
        this.adminReportService = adminReportService;
    }

    /**
     * GET /admin/reports/revenue-report
     */
    @GetMapping("/revenue-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getRevenueReport(
            @RequestParam String dateFrom,
            @RequestParam String dateTo,
            @RequestParam(defaultValue = "monthly") String groupBy,
            @RequestParam(required = false) String ownerId) {
        try {
            LocalDate from = LocalDate.parse(dateFrom);
            LocalDate to = LocalDate.parse(dateTo);
            UUID ownerUuid = ownerId != null ? UUID.fromString(ownerId) : null;
            
            RevenueReportResponse response = adminReportService.getRevenueReport(from, to, groupBy, ownerUuid);
            return ResponseEntity.ok(buildSuccessResponse(response));
        } catch (Exception e) {
            log.error("Error generating revenue report", e);
            return ResponseEntity.status(500).body(buildErrorResponse(e.getMessage()));
        }
    }

    /**
     * GET /admin/reports/payment-report
     */
    @GetMapping("/payment-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getPaymentReport(
            @RequestParam String dateFrom,
            @RequestParam String dateTo,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String mode) {
        // Similar pattern to revenue-report
    }

    /**
     * GET /admin/reports/collection-report
     */
    @GetMapping("/collection-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getCollectionReport(
            @RequestParam String dateFrom,
            @RequestParam String dateTo,
            @RequestParam(required = false) String ownerId) {
        // Similar pattern
    }

    /**
     * GET /admin/reports/user-report
     */
    @GetMapping("/user-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getUserReport(
            @RequestParam String dateFrom,
            @RequestParam String dateTo) {
        // Similar pattern
    }

    /**
     * GET /admin/reports/settlement-report
     */
    @GetMapping("/settlement-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getSettlementReport(
            @RequestParam String dateFrom,
            @RequestParam String dateTo) {
        // Similar pattern
    }

    /**
     * GET /admin/reports/agreement-report
     */
    @GetMapping("/agreement-report")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAgreementReport(
            @RequestParam String dateFrom,
            @RequestParam String dateTo) {
        // Similar pattern
    }

    /**
     * POST /admin/reports/export
     */
    @PostMapping("/export")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> exportReport(@RequestBody ExportRequest request) {
        try {
            ExportResponse response = adminReportService.exportReport(request);
            return ResponseEntity.ok(buildSuccessResponse(response));
        } catch (Exception e) {
            log.error("Error exporting report", e);
            return ResponseEntity.status(500).body(buildErrorResponse(e.getMessage()));
        }
    }

    /**
     * Health check
     */
    @GetMapping("/health")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> health() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("status", "UP");
        response.put("module", "ADMIN_REPORTS");
        response.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(response);
    }

    // Helper methods
    private Map<String, Object> buildSuccessResponse(Object data) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", data);
        result.put("timestamp", LocalDateTime.now());
        return result;
    }

    private Map<String, Object> buildErrorResponse(String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("success", false);
        error.put("message", message);
        error.put("timestamp", LocalDateTime.now());
        return error;
    }
}
```

**Files:**
- `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\controller\AdminReportController.java`

**Verification:** Run `cd d:\Last Project\HostelManagment_Backend && mvn clean compile` - controller should compile. Then run `cd d:\Last Project\HostelManagment_Backend && mvn spring-boot:run` and test endpoint with: `curl -H "Authorization: Bearer <admin-token>" http://localhost:8080/admin/reports/health` - should return status "UP".

---

### 5. Create adminReportService.js frontend service

**Purpose:** Create frontend service layer for API calls following adminHostelService.js pattern.

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\services\adminReportService.js` (create new)

**Service Structure:**
```javascript
import apiClient from './apiClient'

export const adminReportService = {
  // Revenue Report
  getRevenueReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    if (params.groupBy) queryParams.append('groupBy', params.groupBy)
    if (params.ownerId) queryParams.append('ownerId', params.ownerId)
    
    return apiClient.get(`/admin/reports/revenue-report?${queryParams.toString()}`)
  },

  // Payment Report
  getPaymentReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    if (params.status) queryParams.append('status', params.status)
    if (params.mode) queryParams.append('mode', params.mode)
    
    return apiClient.get(`/admin/reports/payment-report?${queryParams.toString()}`)
  },

  // Collection Report
  getCollectionReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    if (params.ownerId) queryParams.append('ownerId', params.ownerId)
    
    return apiClient.get(`/admin/reports/collection-report?${queryParams.toString()}`)
  },

  // User Report
  getUserReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    
    return apiClient.get(`/admin/reports/user-report?${queryParams.toString()}`)
  },

  // Settlement Report
  getSettlementReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    
    return apiClient.get(`/admin/reports/settlement-report?${queryParams.toString()}`)
  },

  // Agreement Report
  getAgreementReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    
    return apiClient.get(`/admin/reports/agreement-report?${queryParams.toString()}`)
  },

  // Export Report
  exportReport: (request) => {
    return apiClient.post('/admin/reports/export', request)
  },

  // Health check
  checkHealth: () => apiClient.get('/admin/reports/health'),
}

export default adminReportService
```

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\services\adminReportService.js`

**Verification:** Run `cd d:\Last Project\HostelManagement_Frontend && npm run build` - build should succeed without errors.

---

### 6. Create reusable report UI components

**Purpose:** Build industry-standard reusable components following Stripe/Intercom patterns for consistent, professional UX.

**6a. DateRangePicker.jsx - Preset date ranges with comparison mode**

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\components\Reports\DateRangePicker.jsx` (create new)

**Component:**
```jsx
import { useState } from 'react'
import { subDays, subMonths, startOfMonth, endOfMonth, startOfQuarter, endOfQuarter, format } from 'date-fns'

const DateRangePicker = ({ value, onChange, showComparison = true }) => {
  const [showCustom, setShowCustom] = useState(false)
  const [compareMode, setCompareMode] = useState(false)

  const presets = [
    { label: 'Today', getValue: () => ({ from: new Date(), to: new Date() }) },
    { label: 'Yesterday', getValue: () => ({ from: subDays(new Date(), 1), to: subDays(new Date(), 1) }) },
    { label: 'Last 7 days', getValue: () => ({ from: subDays(new Date(), 7), to: new Date() }) },
    { label: 'Last 30 days', getValue: () => ({ from: subDays(new Date(), 30), to: new Date() }) },
    { label: 'Last 90 days', getValue: () => ({ from: subDays(new Date(), 90), to: new Date() }) },
    { label: 'This Month', getValue: () => ({ from: startOfMonth(new Date()), to: endOfMonth(new Date()) }) },
    { label: 'Last Month', getValue: () => ({ from: startOfMonth(subMonths(new Date(), 1)), to: endOfMonth(subMonths(new Date(), 1)) }) },
    { label: 'This Quarter', getValue: () => ({ from: startOfQuarter(new Date()), to: endOfQuarter(new Date()) }) },
  ]

  const handlePreset = (preset) => {
    const range = preset.getValue()
    onChange({
      dateFrom: format(range.from, 'yyyy-MM-dd'),
      dateTo: format(range.to, 'yyyy-MM-dd'),
      compareMode
    })
    setShowCustom(false)
  }

  return (
    <div className="date-range-picker">
      <div className="preset-buttons">
        {presets.map((preset) => (
          <button
            key={preset.label}
            onClick={() => handlePreset(preset)}
            className="preset-btn"
          >
            {preset.label}
          </button>
        ))}
        <button onClick={() => setShowCustom(!showCustom)} className="preset-btn custom">
          Custom Range
        </button>
      </div>

      {showCustom && (
        <div className="custom-range">
          <input
            type="date"
            value={value.dateFrom}
            onChange={(e) => onChange({ ...value, dateFrom: e.target.value })}
            max={value.dateTo}
          />
          <span>to</span>
          <input
            type="date"
            value={value.dateTo}
            onChange={(e) => onChange({ ...value, dateTo: e.target.value })}
            min={value.dateFrom}
          />
        </div>
      )}

      {showComparison && (
        <label className="comparison-toggle">
          <input
            type="checkbox"
            checked={compareMode}
            onChange={(e) => {
              setCompareMode(e.target.checked)
              onChange({ ...value, compareMode: e.target.checked })
            }}
          />
          <span>Compare to previous period</span>
        </label>
      )}
    </div>
  )
}

export default DateRangePicker
```

**6b. KPICard.jsx - Stripe-style summary card with trend**

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\components\Reports\KPICard.jsx` (create new)

**Component:**
```jsx
import { TrendingUp, TrendingDown } from 'lucide-react' // or use your icon library

const KPICard = ({ 
  title, 
  value, 
  change, 
  trend, // 'up' | 'down' | 'neutral'
  period = 'vs last period',
  loading = false,
  prefix = '₹',
  suffix = ''
}) => {
  if (loading) {
    return (
      <div className="kpi-card loading">
        <div className="skeleton skeleton-text" />
        <div className="skeleton skeleton-value" />
        <div className="skeleton skeleton-change" />
      </div>
    )
  }

  const trendColor = trend === 'up' ? 'text-green-600' : trend === 'down' ? 'text-red-600' : 'text-gray-600'
  const TrendIcon = trend === 'up' ? TrendingUp : trend === 'down' ? TrendingDown : null

  return (
    <div className="kpi-card">
      <h3 className="kpi-title">{title}</h3>
      <p className="kpi-value">
        {prefix}{value}{suffix}
      </p>
      {change !== undefined && (
        <div className={`kpi-change ${trendColor}`}>
          {TrendIcon && <TrendIcon size={16} />}
          <span>{change > 0 ? '+' : ''}{change}%</span>
          <span className="period">{period}</span>
        </div>
      )}
    </div>
  )
}

export default KPICard
```

**6c. FilterChips.jsx - Active filter pills**

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\components\Reports\FilterChips.jsx` (create new)

**Component:**
```jsx
import { X } from 'lucide-react'

const FilterChips = ({ filters, onRemove }) => {
  if (!filters || filters.length === 0) return null

  return (
    <div className="filter-chips">
      {filters.map((filter) => (
        <div key={filter.key} className="chip">
          <span className="chip-label">{filter.label}: {filter.value}</span>
          <button
            onClick={() => onRemove(filter.key)}
            className="chip-remove"
            aria-label={`Remove ${filter.label} filter`}
          >
            <X size={14} />
          </button>
        </div>
      ))}
    </div>
  )
}

export default FilterChips
```

**6d. LoadingSkeleton.jsx - Shimmer effect**

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\components\Reports\LoadingSkeleton.jsx` (create new)

**Component:**
```jsx
const LoadingSkeleton = ({ type = 'card' }) => {
  if (type === 'card') {
    return (
      <div className="skeleton-card">
        <div className="skeleton skeleton-text-sm" />
        <div className="skeleton skeleton-text-xl" />
        <div className="skeleton skeleton-text-xs" />
      </div>
    )
  }

  if (type === 'chart') {
    return (
      <div className="skeleton-chart">
        <div className="skeleton skeleton-chart-bars" />
      </div>
    )
  }

  if (type === 'table') {
    return (
      <div className="skeleton-table">
        {[...Array(5)].map((_, i) => (
          <div key={i} className="skeleton skeleton-row" />
        ))}
      </div>
    )
  }

  return null
}

export default LoadingSkeleton
```

**6e. DataTable.jsx - Sortable table with sticky header**

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\components\Reports\DataTable.jsx` (create new)

**Component:**
```jsx
import { useState } from 'react'
import { ChevronUp, ChevronDown } from 'lucide-react'

const DataTable = ({ columns, data, loading = false }) => {
  const [sortConfig, setSortConfig] = useState({ key: null, direction: null })

  const handleSort = (columnKey) => {
    let direction = 'asc'
    if (sortConfig.key === columnKey && sortConfig.direction === 'asc') {
      direction = 'desc'
    }
    setSortConfig({ key: columnKey, direction })
  }

  const sortedData = [...data].sort((a, b) => {
    if (!sortConfig.key) return 0
    
    const aValue = a[sortConfig.key]
    const bValue = b[sortConfig.key]
    
    if (aValue < bValue) return sortConfig.direction === 'asc' ? -1 : 1
    if (aValue > bValue) return sortConfig.direction === 'asc' ? 1 : -1
    return 0
  })

  if (loading) {
    return <LoadingSkeleton type="table" />
  }

  return (
    <div className="data-table-container">
      <table className="data-table">
        <thead>
          <tr>
            {columns.map((col) => (
              <th
                key={col.key}
                onClick={() => col.sortable && handleSort(col.key)}
                className={col.sortable ? 'sortable' : ''}
              >
                <div className="th-content">
                  <span>{col.label}</span>
                  {col.sortable && sortConfig.key === col.key && (
                    sortConfig.direction === 'asc' ? <ChevronUp size={16} /> : <ChevronDown size={16} />
                  )}
                </div>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {sortedData.map((row, idx) => (
            <tr key={idx}>
              {columns.map((col) => (
                <td key={col.key}>
                  {col.render ? col.render(row[col.key], row) : row[col.key]}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export default DataTable
```

**6f. ReportChart.jsx - Recharts wrapper with loading**

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\components\Reports\ReportChart.jsx` (create new)

**Component:**
```jsx
import { LineChart, Line, BarChart, Bar, AreaChart, Area, PieChart, Pie, Cell, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer } from 'recharts'
import LoadingSkeleton from './LoadingSkeleton'

const COLORS = ['#3b82f6', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899']

const ReportChart = ({ type = 'line', data, loading = false, xKey, yKeys, colors = COLORS }) => {
  if (loading) {
    return <LoadingSkeleton type="chart" />
  }

  if (!data || data.length === 0) {
    return <div className="empty-chart">No data to display</div>
  }

  const renderChart = () => {
    switch (type) {
      case 'line':
        return (
          <LineChart data={data}>
            <CartesianGrid strokeDasharray="3 3" />
            <XAxis dataKey={xKey} />
            <YAxis />
            <Tooltip />
            <Legend />
            {yKeys.map((key, idx) => (
              <Line key={key} type="monotone" dataKey={key} stroke={colors[idx % colors.length]} strokeWidth={2} />
            ))}
          </LineChart>
        )

      case 'bar':
        return (
          <BarChart data={data}>
            <CartesianGrid strokeDasharray="3 3" />
            <XAxis dataKey={xKey} />
            <YAxis />
            <Tooltip />
            <Legend />
            {yKeys.map((key, idx) => (
              <Bar key={key} dataKey={key} fill={colors[idx % colors.length]} />
            ))}
          </BarChart>
        )

      case 'area':
        return (
          <AreaChart data={data}>
            <CartesianGrid strokeDasharray="3 3" />
            <XAxis dataKey={xKey} />
            <YAxis />
            <Tooltip />
            <Legend />
            {yKeys.map((key, idx) => (
              <Area key={key} type="monotone" dataKey={key} stroke={colors[idx % colors.length]} fill={colors[idx % colors.length]} fillOpacity={0.6} />
            ))}
          </AreaChart>
        )

      case 'pie':
        return (
          <PieChart>
            <Pie data={data} dataKey={yKeys[0]} nameKey={xKey} cx="50%" cy="50%" outerRadius={80} label>
              {data.map((entry, index) => (
                <Cell key={`cell-${index}`} fill={colors[index % colors.length]} />
              ))}
            </Pie>
            <Tooltip />
            <Legend />
          </PieChart>
        )

      default:
        return null
    }
  }

  return (
    <div className="report-chart">
      <ResponsiveContainer width="100%" height={300}>
        {renderChart()}
      </ResponsiveContainer>
    </div>
  )
}

export default ReportChart
```

**Files:**
- All 6 components in `d:\Last Project\HostelManagement_Frontend\src\components\Reports\` directory

**Verification:** Run `cd d:\Last Project\HostelManagement_Frontend && npm run build` - all components should compile without errors.

---

### 7. Create Reports.jsx main page with enhanced UX

**Purpose:** Create the main Reports page UI with tabs for each report type, date filters, and charts following Hostels.jsx pattern.

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Reports.jsx` (create new)

**Component Structure:**
```jsx
import { useEffect, useState } from 'react'
import { PageHeader, Button, Alert, InputField, SelectField, Badge, EmptyState } from '../../components/ui'
import adminReportService from '../../services/adminReportService'
import './Reports.css'

const AdminReports = () => {
  // State
  const [activeTab, setActiveTab] = useState('revenue') // revenue, payment, collection, user, settlement, agreement
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [reportData, setReportData] = useState(null)
  
  // Date filters
  const [dateFrom, setDateFrom] = useState(() => {
    const date = new Date()
    date.setMonth(date.getMonth() - 3) // Default: last 3 months
    return date.toISOString().split('T')[0]
  })
  const [dateTo, setDateTo] = useState(() => {
    return new Date().toISOString().split('T')[0]
  })
  
  // Additional filters per report type
  const [groupBy, setGroupBy] = useState('monthly') // For revenue
  const [status, setStatus] = useState('') // For payment
  const [mode, setMode] = useState('') // For payment
  const [ownerId, setOwnerId] = useState('') // For revenue/collection

  // Fetch report
  const fetchReport = async () => {
    try {
      setLoading(true)
      setError('')
      
      let response
      const params = { dateFrom, dateTo }
      
      switch (activeTab) {
        case 'revenue':
          response = await adminReportService.getRevenueReport({ ...params, groupBy, ownerId })
          break
        case 'payment':
          response = await adminReportService.getPaymentReport({ ...params, status, mode })
          break
        case 'collection':
          response = await adminReportService.getCollectionReport({ ...params, ownerId })
          break
        case 'user':
          response = await adminReportService.getUserReport(params)
          break
        case 'settlement':
          response = await adminReportService.getSettlementReport(params)
          break
        case 'agreement':
          response = await adminReportService.getAgreementReport(params)
          break
        default:
          throw new Error('Invalid report type')
      }
      
      setReportData(response.data?.data)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load report')
      console.error('Report error:', err)
    } finally {
      setLoading(false)
    }
  }

  // Load report on mount and when filters change
  useEffect(() => {
    if (dateFrom && dateTo) {
      fetchReport()
    }
  }, [activeTab, dateFrom, dateTo, groupBy, status, mode, ownerId])

  // Export handler
  const handleExport = async (format) => {
    try {
      const response = await adminReportService.exportReport({
        reportType: activeTab.toUpperCase(),
        dateFrom,
        dateTo,
        format,
        includeCharts: true
      })
      
      if (response.data?.data?.downloadUrl) {
        window.open(response.data.data.downloadUrl, '_blank')
      } else {
        alert('Export functionality coming soon')
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Export failed')
    }
  }

  // Render different report views based on activeTab
  const renderReport = () => {
    if (loading) return <div className="loading">Loading report...</div>
    if (error) return <Alert type="error" message={error} />
    if (!reportData) return <EmptyState message="No data available" />
    
    switch (activeTab) {
      case 'revenue':
        return <RevenueReportView data={reportData} />
      case 'payment':
        return <PaymentReportView data={reportData} />
      case 'collection':
        return <CollectionReportView data={reportData} />
      case 'user':
        return <UserReportView data={reportData} />
      case 'settlement':
        return <SettlementReportView data={reportData} />
      case 'agreement':
        return <AgreementReportView data={reportData} />
      default:
        return null
    }
  }

  return (
    <div className="admin-reports">
      <PageHeader 
        title="Reports & Analytics" 
        subtitle="Comprehensive system analytics and data exports"
      />

      {/* Tab Navigation */}
      <div className="report-tabs">
        <button onClick={() => setActiveTab('revenue')} className={activeTab === 'revenue' ? 'active' : ''}>
          Revenue
        </button>
        <button onClick={() => setActiveTab('payment')} className={activeTab === 'payment' ? 'active' : ''}>
          Payment
        </button>
        <button onClick={() => setActiveTab('collection')} className={activeTab === 'collection' ? 'active' : ''}>
          Collection
        </button>
        <button onClick={() => setActiveTab('user')} className={activeTab === 'user' ? 'active' : ''}>
          User
        </button>
        <button onClick={() => setActiveTab('settlement')} className={activeTab === 'settlement' ? 'active' : ''}>
          Settlement
        </button>
        <button onClick={() => setActiveTab('agreement')} className={activeTab === 'agreement' ? 'active' : ''}>
          Agreement
        </button>
      </div>

      {/* Filters */}
      <div className="report-filters">
        <InputField 
          type="date"
          label="From Date"
          value={dateFrom}
          onChange={(e) => setDateFrom(e.target.value)}
        />
        <InputField 
          type="date"
          label="To Date"
          value={dateTo}
          onChange={(e) => setDateTo(e.target.value)}
        />
        
        {/* Conditional filters based on report type */}
        {activeTab === 'revenue' && (
          <SelectField
            label="Group By"
            value={groupBy}
            onChange={(e) => setGroupBy(e.target.value)}
            options={[
              { value: 'daily', label: 'Daily' },
              { value: 'weekly', label: 'Weekly' },
              { value: 'monthly', label: 'Monthly' }
            ]}
          />
        )}
        
        <Button onClick={fetchReport}>Generate Report</Button>
        
        {/* Export buttons */}
        <div className="export-buttons">
          <Button variant="secondary" onClick={() => handleExport('CSV')}>Export CSV</Button>
          <Button variant="secondary" onClick={() => handleExport('PDF')}>Export PDF</Button>
          <Button variant="secondary" onClick={() => handleExport('EXCEL')}>Export Excel</Button>
        </div>
      </div>

      {/* Report Content */}
      <div className="report-content">
        {renderReport()}
      </div>
    </div>
  )
}

// Sub-components for each report type
const RevenueReportView = ({ data }) => (
  <div className="revenue-report">
    <div className="summary-cards">
      <div className="card">
        <h3>Total Revenue</h3>
        <p className="amount">₹{data.summary?.totalRevenue}</p>
      </div>
      <div className="card">
        <h3>Collected</h3>
        <p className="amount">₹{data.summary?.totalCollected}</p>
      </div>
      <div className="card">
        <h3>Pending</h3>
        <p className="amount">₹{data.summary?.totalPending}</p>
      </div>
      <div className="card">
        <h3>Collection Rate</h3>
        <p className="rate">{data.summary?.collectionRate}%</p>
      </div>
    </div>
    
    <div className="data-table">
      <table>
        <thead>
          <tr>
            <th>Period</th>
            <th>Total Revenue</th>
            <th>Collected</th>
            <th>Pending</th>
            <th>Transactions</th>
            <th>Avg Value</th>
          </tr>
        </thead>
        <tbody>
          {data.data?.map((row, idx) => (
            <tr key={idx}>
              <td>{row.period}</td>
              <td>₹{row.totalRevenue}</td>
              <td>₹{row.collectedRevenue}</td>
              <td>₹{row.pendingRevenue}</td>
              <td>{row.transactionCount}</td>
              <td>₹{row.avgTransactionValue}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  </div>
)

const PaymentReportView = ({ data }) => (
  <div className="payment-report">
    <div className="summary-cards">
      <div className="card">
        <h3>Total Payments</h3>
        <p>{data.summary?.totalPayments}</p>
      </div>
      <div className="card success">
        <h3>Completed</h3>
        <p>{data.summary?.completedPayments}</p>
      </div>
      <div className="card error">
        <h3>Failed</h3>
        <p>{data.summary?.failedPayments}</p>
      </div>
      <div className="card warning">
        <h3>Pending</h3>
        <p>{data.summary?.pendingPayments}</p>
      </div>
      <div className="card">
        <h3>Success Rate</h3>
        <p>{data.summary?.successRate}%</p>
      </div>
    </div>
    
    <div className="mode-breakdown">
      <h3>Payment Mode Breakdown</h3>
      {Object.entries(data.modeBreakdown || {}).map(([mode, stats]) => (
        <div key={mode} className="mode-card">
          <h4>{mode}</h4>
          <p>Count: {stats.count}</p>
          <p>Amount: ₹{stats.amount}</p>
          <p>Success Rate: {stats.successRate}%</p>
        </div>
      ))}
    </div>
  </div>
)

const CollectionReportView = ({ data }) => (
  <div className="collection-report">
    <div className="summary-cards">
      <div className="card">
        <h3>Total Due</h3>
        <p>₹{data.summary?.totalDue}</p>
      </div>
      <div className="card">
        <h3>Collected</h3>
        <p>₹{data.summary?.collected}</p>
      </div>
      <div className="card">
        <h3>Pending</h3>
        <p>₹{data.summary?.pending}</p>
      </div>
      <div className="card">
        <h3>Overdue</h3>
        <p>₹{data.summary?.overdue}</p>
      </div>
      <div className="card">
        <h3>Collection Rate</h3>
        <p>{data.summary?.collectionRate}%</p>
      </div>
    </div>
    
    <div className="owner-breakdown">
      <h3>Collection by Owner</h3>
      <table>
        <thead>
          <tr>
            <th>Owner</th>
            <th>Total Due</th>
            <th>Collected</th>
            <th>Pending</th>
            <th>Rate</th>
          </tr>
        </thead>
        <tbody>
          {data.byOwner?.map((owner) => (
            <tr key={owner.ownerId}>
              <td>{owner.ownerName}</td>
              <td>₹{owner.totalDue}</td>
              <td>₹{owner.collected}</td>
              <td>₹{owner.pending}</td>
              <td>{owner.collectionRate}%</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  </div>
)

const UserReportView = ({ data }) => (
  <div className="user-report">
    <div className="summary-cards">
      <div className="card">
        <h3>Total Users</h3>
        <p>{data.summary?.totalUsers}</p>
      </div>
      <div className="card">
        <h3>Owners</h3>
        <p>{data.summary?.owners}</p>
      </div>
      <div className="card">
        <h3>Tenants</h3>
        <p>{data.summary?.tenants}</p>
      </div>
      <div className="card">
        <h3>Active Rate</h3>
        <p>{data.summary?.activeRate}%</p>
      </div>
    </div>
    
    <div className="growth-chart">
      <h3>Monthly Growth</h3>
      <table>
        <thead>
          <tr>
            <th>Month</th>
            <th>Owners</th>
            <th>Tenants</th>
            <th>Admins</th>
          </tr>
        </thead>
        <tbody>
          {data.monthlyGrowth?.map((month) => (
            <tr key={month.month}>
              <td>{month.month}</td>
              <td>{month.owners}</td>
              <td>{month.tenants}</td>
              <td>{month.admins}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  </div>
)

const SettlementReportView = ({ data }) => (
  <div className="settlement-report">
    <div className="summary-cards">
      <div className="card">
        <h3>Total Settlements</h3>
        <p>{data.summary?.totalSettlements}</p>
      </div>
      <div className="card warning">
        <h3>Pending</h3>
        <p>{data.summary?.pendingSettlements}</p>
      </div>
      <div className="card success">
        <h3>Approved</h3>
        <p>{data.summary?.approvedSettlements}</p>
      </div>
      <div className="card error">
        <h3>Rejected</h3>
        <p>{data.summary?.rejectedSettlements}</p>
      </div>
      <div className="card">
        <h3>Avg Resolution Days</h3>
        <p>{data.summary?.avgResolutionDays}</p>
      </div>
    </div>
  </div>
)

const AgreementReportView = ({ data }) => (
  <div className="agreement-report">
    <div className="summary-cards">
      <div className="card">
        <h3>Total Agreements</h3>
        <p>{data.summary?.totalAgreements}</p>
      </div>
      <div className="card success">
        <h3>Active</h3>
        <p>{data.summary?.activeAgreements}</p>
      </div>
      <div className="card">
        <h3>Settled</h3>
        <p>{data.summary?.settledAgreements}</p>
      </div>
      <div className="card">
        <h3>Avg Value</h3>
        <p>₹{data.summary?.avgAgreementValue}</p>
      </div>
      <div className="card">
        <h3>Avg Tenancy</h3>
        <p>{data.summary?.avgTenancyDays} days</p>
      </div>
    </div>
  </div>
)

export default AdminReports
```

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Reports.jsx`

**Verification:** Run `cd d:\Last Project\HostelManagement_Frontend && npm run dev` - navigate to `/admin/reports` - page should render with tabs and filters, though data will be empty until backend is running.

---

### 7. Create Reports.css for styling

**Purpose:** Add styles for the Reports page following existing admin page patterns.

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Reports.css` (create new)

**Basic CSS Structure:**
```css
.admin-reports {
  padding: 2rem;
}

.report-tabs {
  display: flex;
  gap: 0.5rem;
  margin-bottom: 2rem;
  border-bottom: 2px solid #e5e7eb;
}

.report-tabs button {
  padding: 0.75rem 1.5rem;
  background: transparent;
  border: none;
  border-bottom: 2px solid transparent;
  cursor: pointer;
  font-weight: 500;
  color: #6b7280;
  transition: all 0.2s;
}

.report-tabs button:hover {
  color: #111827;
}

.report-tabs button.active {
  color: #2563eb;
  border-bottom-color: #2563eb;
}

.report-filters {
  display: flex;
  gap: 1rem;
  margin-bottom: 2rem;
  align-items: flex-end;
  flex-wrap: wrap;
}

.export-buttons {
  display: flex;
  gap: 0.5rem;
  margin-left: auto;
}

.summary-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 1.5rem;
  margin-bottom: 2rem;
}

.summary-cards .card {
  background: white;
  border: 1px solid #e5e7eb;
  border-radius: 0.5rem;
  padding: 1.5rem;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
}

.summary-cards .card h3 {
  font-size: 0.875rem;
  color: #6b7280;
  margin-bottom: 0.5rem;
}

.summary-cards .card p {
  font-size: 1.5rem;
  font-weight: 700;
  color: #111827;
}

.summary-cards .card.success {
  border-left: 4px solid #10b981;
}

.summary-cards .card.error {
  border-left: 4px solid #ef4444;
}

.summary-cards .card.warning {
  border-left: 4px solid #f59e0b;
}

.data-table {
  background: white;
  border: 1px solid #e5e7eb;
  border-radius: 0.5rem;
  overflow: hidden;
}

.data-table table {
  width: 100%;
  border-collapse: collapse;
}

.data-table thead {
  background: #f9fafb;
}

.data-table th,
.data-table td {
  padding: 0.75rem 1rem;
  text-align: left;
  border-bottom: 1px solid #e5e7eb;
}

.data-table th {
  font-weight: 600;
  font-size: 0.875rem;
  color: #374151;
}

.data-table td {
  color: #111827;
}

.loading {
  text-align: center;
  padding: 3rem;
  color: #6b7280;
}
```

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Reports.css`

**Verification:** Run `cd d:\Last Project\HostelManagement_Frontend && npm run dev` - Reports page should display with proper styling.

---

### 8. Add Reports route to admin routing

**Purpose:** Register the /admin/reports route in the frontend router.

**Files to modify:**
- `d:\Last Project\HostelManagement_Frontend\src\App.jsx` (or wherever admin routes are defined)

**Change:** Add route definition:
```javascript
// Import
import AdminReports from './pages/Admin/Reports'

// In routes section
<Route path="/admin/reports" element={<AdminReports />} />
```

**Note:** The route already exists in navigation.js as per line 67 of that file, so this only adds the actual route handler.

**Files:**
- `d:\Last Project\HostelManagement_Frontend\src\App.jsx` (or equivalent routing file)

**Verification:** Run `cd d:\Last Project\HostelManagement_Frontend && npm run dev` - navigate to `/admin/reports` from the admin navigation menu - should load Reports page without 404 error.

---

### 9. End-to-end integration test

**Purpose:** Verify complete flow from frontend to backend with real data.

**Test Steps:**
1. Start backend: `cd d:\Last Project\HostelManagment_Backend && mvn spring-boot:run`
2. Start frontend: `cd d:\Last Project\HostelManagement_Frontend && npm run dev`
3. Login as admin user
4. Navigate to `/admin/reports`
5. Select "Revenue" tab
6. Set date range (last 3 months)
7. Click "Generate Report"
8. Verify:
   - Summary cards display totals
   - Data table shows revenue by period
   - No console errors
9. Test each other tab (Payment, Collection, User, Settlement, Agreement)
10. Test export button (should show "coming soon" message for now)
11. Test health endpoint: `curl -H "Authorization: Bearer <token>" http://localhost:8080/admin/reports/health`
12. Verify response logs in backend console

**Expected Results:**
- All tabs load without errors
- Data displays correctly in tables and cards
- Date filters work properly
- Tab switching is smooth
- Export shows stub message
- Health endpoint returns status "UP"

**If any errors:** Check browser console, network tab, and backend logs for error messages. Common issues:
- Missing repository methods → add them in step 2
- Data type mismatches → verify DTO field types
- CORS errors → check @CrossOrigin annotation
- 401/403 errors → verify @PreAuthorize and JWT token

**Files:** None (testing only)

**Verification:** All 6 report types display data correctly, no console errors, smooth user experience.

---

## Potential Issues & Solutions

### Issue 1: Missing SettlementRepository
**Problem:** SettlementRepository.java does not exist in the codebase.
**Solution:** Settlement data is tracked through Agreement status (SETTLEMENT_REQUESTED, SETTLED). Use AgreementRepository with status filtering instead.

### Issue 2: MongoDB vs JPA Query Differences
**Problem:** AgreementRepository uses MongoDB while others use JPA.
**Solution:** Use MongoDB-specific query syntax with @Query annotation and Instant for date comparisons instead of LocalDateTime.

### Issue 3: TenantPaymentPlan Relationships
**Problem:** Complex relationships between TenantPaymentPlan → RoomAllotment → Room → Hostel → Owner.
**Solution:** Use JOIN FETCH in queries or manual filtering in service layer to get owner information for collection reports.

### Issue 4: Amount Format Confusion
**Problem:** Backend stores amounts in paise (Long), frontend expects rupees (String).
**Solution:** Use formatAmount helper method consistently: `String.format("%.2f", amountInPaise / 100.0)`

### Issue 5: Date Parsing Edge Cases
**Problem:** ISO date strings from frontend may not match LocalDate/Instant expectations.
**Solution:** Use LocalDate.parse() for JPA queries and Instant.parse() for MongoDB queries with proper time zone handling.

### Issue 6: Export Functionality Stub
**Problem:** Full CSV/PDF/Excel export requires additional libraries (Apache POI, iText).
**Solution:** Phase 1 returns stub message. Phase 2 can add full export with proper libraries if needed.

## Summary

This plan implements a complete Admin Reports Module with:
- **Backend:** AdminReportDto (all 6 report DTOs), AdminReportService (business logic), AdminReportController (7 endpoints)
- **Frontend:** adminReportService.js (API client), Reports.jsx (main UI with tabs), Reports.css (styling)
- **6 Report Types:** Revenue, Payment, Collection, User, Settlement, Agreement
- **Features:** Date filtering, grouping, export stubs, health check
- **Pattern Consistency:** Follows AdminHostelService/Controller and existing OwnerReportController patterns
- **No Breaking Changes:** Only adds new files, modifies repositories with backward-compatible query methods

Total new files: 5 (1 DTO, 1 Service, 1 Controller, 1 Frontend Service, 1 Page Component, 1 CSS)
Modified files: 3 (2 Repositories for query methods, 1 Router for route)

**Estimated Implementation Time:** 6-8 hours for full implementation + 2 hours for testing
