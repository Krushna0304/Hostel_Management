# Monthly Revenue Card Investigation Report

## Summary Answer

The "Monthly Revenue" card on the Admin Dashboard **always shows ₹0.0L because it queries the wrong table**. The revenue calculation in `AdminAnalyticsService.java` queries the `transactions` table filtered by `status = COMPLETED`. However, when an owner pays for a subscription via Razorpay (the test-mode payment described in the bug), the payment is stored in the `subscription_payments` table via `SubscriptionPaymentService`. **No `Transaction` record is created** during the subscription payment flow. The two tables are entirely separate, so the revenue query finds nothing, returns `BigDecimal.ZERO`, and the dashboard displays ₹0.0L.

There is a secondary display issue: the frontend divides the raw rupee value by 100,000 (i.e., converts to "lakhs"). Even if a single ₹999 payment were found in the `transactions` table, it would display as ₹0.0L (since 999 / 100,000 = 0.00999 → rounds to 0.0). So there are **two independent bugs** stacked on each other.

---

## Evidence

### Bug 1 — Wrong table queried for subscription revenue

**File:** `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\AdminAnalyticsService.java`

The `calculateMetrics()` method (line ~110) computes monthly revenue as:

```java
// Monthly revenue
LocalDateTime monthStart = LocalDateTime.now()
        .withDayOfMonth(1)
        .withHour(0).withMinute(0).withSecond(0);
BigDecimal monthlyRevenue = transactionRepository
        .findByStatusAndCreatedAtAfter(TransactionStatus.COMPLETED, monthStart)
        .stream()
        .map(t -> BigDecimal.valueOf(t.getAmount()))
        .reduce(BigDecimal.ZERO, BigDecimal::add);
```

This queries the `transactions` table (`Transaction` entity, `@Table(name = "transactions")`).

**File:** `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\model\Transaction.java`

The `Transaction` entity has `@Table(name = "transactions")`. It is used for **tenant-to-owner rent payments** (agreement payments, electricity bills, other charges). The `Transaction` records are created in:
- `AgreementService.java` — rent payment transactions
- `PaymentScheduleService.java` — installment payment transactions
- `ElectricityBillService.java` — electricity payment transactions
- `OtherChargePaymentService.java` — other charge payment transactions

**No service in the subscription payment flow creates a `Transaction` record.**

---

### Bug 2 — Subscription payments go to a separate table that is never queried for revenue

**File:** `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\SubscriptionPaymentService.java`

When an owner pays for a subscription (via Razorpay), the flow is:

1. `createPaymentAttempt()` — creates a `SubscriptionPayment` record with `status = PENDING`.
2. `completeRecordedPayment()` (called by `completePayment()` / `completePaymentFromWebhook()`) — updates `SubscriptionPayment.status` to `PaymentStatus.COMPLETED` and saves to `subscriptionPaymentRepository`.

The entity is `SubscriptionPayment` → `@Table(name = "subscription_payments")`.

At no point in this entire method chain is `transactionRepository.save(...)` called. A search of all `transactionRepository.save` and `Transaction.builder()` occurrences in the codebase confirms there is **zero call** inside `SubscriptionPaymentService`.

**File:** `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\model\SubscriptionPayment.java`

The `SubscriptionPayment.amount` field is `BigDecimal` and stores the price in **rupees** (e.g. `₹999.00`). The `OwnerSubscription.pricePaid` is also `BigDecimal` in rupees. This is confirmed by the test case `BigDecimal.valueOf(999.99)` in `SubscriptionPaymentIntegrationTest.java`.

---

### Bug 3 (secondary display bug) — Frontend divides by 100,000 (lakhs)

**File:** `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Dashboard.jsx` (line ~129)
**File:** `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\DashboardHome.jsx` (line ~129)

Both files render the card as:

```jsx
value={`₹${(metrics.monthlySubscriptionRevenue / 100000)?.toFixed(1)}L`}
```

This converts the backend value to "lakhs" (divides by 100,000). The backend returns `monthlySubscriptionRevenue` as `BigDecimal` in **rupees** (e.g. `999.00` for a ₹999 subscription). After dividing by 100,000:

```
999 / 100000 = 0.00999 → toFixed(1) → "0.0"
```

So even if the `transactions` table were fixed to return subscription payments, a single ₹999 payment would still display as **₹0.0L**. The display would only become non-zero at revenues of ₹50,000+ (which rounds to 0.5L and above).

**Note:** The sample API response in `ADMIN_DASHBOARD_HOMEPAGE_IMPLEMENTATION.md` shows `"monthlySubscriptionRevenue": 450000` (a large value in rupees) — which is what the `/100000` formula is designed for when there are many subscriptions. For a single ₹999 test payment the formula breaks down.

---

### Bug 4 — `AdminReportService` uses a different data path (not directly related to the dashboard card)

**File:** `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\AdminReportService.java`

The Revenue Report (`getRevenueReport()`) queries `PaymentRequestScheduleRepository.findByPaidAtBetween()` — which queries the `payment_request_schedules` table (tenant installment payments). This is a separate, third data path — also unrelated to subscription payments in `subscription_payments`.

The Payment Report (`getPaymentReport()`) queries `PaymentRequestScheduleRepository.findByDateRange()` — same table. None of the `AdminReportService` methods query `subscription_payments`.

This means the Reports section of the admin panel has the same blind spot, but it is a separate page from the Dashboard card.

---

### What data does exist after Suresh's payment?

After Suresh's test-mode payment of ₹999 (payment ID `pay_ToZyNu2SMSKNsO`):

1. A row in `subscription_payments` table with `status = COMPLETED`, `payment_reference = 'pay_ToZyNu2SMSKNsO'`, `amount = 999.00` (BigDecimal, rupees).
2. A row in `owner_subscriptions` with `status = ACTIVE`, `is_active = true`, `price_paid = 999.00`.
3. An audit trail entry in the subscription audit trail table with transition type `ACTIVATED_AFTER_PAYMENT`.
4. A row in `subscription_invoices` (created by `createPaidInvoice()` in `SubscriptionPaymentService`).

**Nothing** in the `transactions` table for this payment. This is why the dashboard shows ₹0.0L.

The payment being in **test mode** is not the direct cause of the zero — it just means the payment was processed against Razorpay's test environment. The real cause is a missing join between the `subscription_payments` data source and the revenue aggregation query.

---

## Root Cause Summary

| # | Bug | Location | Effect |
|---|-----|----------|--------|
| 1 | Revenue query reads `transactions` table, not `subscription_payments` | `AdminAnalyticsService.calculateMetrics()` | Subscription revenue is always 0 |
| 2 | No `Transaction` record is written during subscription payment | `SubscriptionPaymentService.completeRecordedPayment()` | The queried table never has subscription data |
| 3 | Display divides by 100,000 (lakhs format) | `Dashboard.jsx` and `DashboardHome.jsx` | Any amount under ₹50,000 displays as ₹0.0L |

Bugs 1 and 2 are the **root cause** (wrong data source). Bug 3 is a compounding display issue that would mask small revenues even after fixing bugs 1 and 2.

---

## Recommended Fixes (do not implement — investigation only)

### Fix A — Correct the revenue source in `AdminAnalyticsService`

Replace the `transactions` query in `calculateMetrics()` with a query against `SubscriptionPaymentRepository` filtered by `status = COMPLETED` and `paidAt >= monthStart`:

```java
// Needs a new repository method:
// List<SubscriptionPayment> findByStatusAndPaidAtAfter(PaymentStatus status, LocalDateTime from);

BigDecimal monthlyRevenue = subscriptionPaymentRepository
    .findByStatusAndPaidAtAfter(PaymentStatus.COMPLETED, monthStart)
    .stream()
    .map(SubscriptionPayment::getAmount)
    .reduce(BigDecimal.ZERO, BigDecimal::add);
```

This requires injecting `SubscriptionPaymentRepository` into `AdminAnalyticsService` and adding the query method.

### Fix B — Fix the frontend lakhs display

The display formula `/ 100000` is correct only when revenues are in the lakhs range. For small test payments (₹999), the result rounds to 0.0L. Two options:

**Option B1 — Keep lakhs display, just fix the zero edge case:** Display a minimum precision or switch to "₹999" format when the value is below ₹1,000.

**Option B2 — Display raw rupees:** Change the card to `₹${Number(metrics.monthlySubscriptionRevenue).toLocaleString('en-IN')}` instead of dividing by 100,000 and appending "L".

### Fix C (optional) — Cross-check AdminReportService

The Revenue and Payment report types in `AdminReportService` also only read `payment_request_schedules` (tenant rent payments). If the admin wants subscription revenue in those reports too, a second query against `subscription_payments` must be added there as well.

---

*Report generated by read-only code investigation. No code was modified.*
