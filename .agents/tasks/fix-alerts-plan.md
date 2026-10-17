# Implementation Plan — Fix Operational Alerts "View" Button

## Context & Findings

**Route audit (App.jsx)**
| Route in App.jsx | Path |
|---|---|
| `AdminOwnerSubscriptions` | `/admin/owner-subscriptions` ✅ |
| `AdminPayments` | `/admin/payments` ✅ |
| `/admin/subscriptions` | ❌ does NOT exist |

**Backend URL bugs (AdminAnalyticsService.java)**
- Line 169: `/admin/subscriptions?filter=expiring` → broken route
- Line 183: `/admin/subscriptions?filter=expired` → broken route
- Line 199: `/admin/payments?filter=failed` → valid route, leave alone

**Frontend navigation bugs**
- `Dashboard.jsx` line 182: `window.location.href = alert.actionUrl` → causes full page reload, loses React state
- `DashboardHome.jsx` line 182: same bug, identical line number
- Neither file imports `useNavigate`

**OwnerSubscriptions.jsx filter mapping**
- Current status state options: `ACTIVE, TRIAL, EXPIRING, GRACE_PERIOD, PENDING_PAYMENT, EXPIRED, CANCELLED, SUSPENDED`
- Backend sends `EXPIRING_SOON` in URL → must map to `EXPIRING` (the filter value the page already uses)
- Backend sends `EXPIRED` in URL → maps directly to `EXPIRED` (exact match)
- `useSearchParams` is not yet imported; `useNavigate` is already imported on line 2

---

## Change Order

Apply changes in this order. Each change is independent of the others except that step 1 (backend) must be deployed before the frontend URL changes would point to a working destination — but the frontend fixes are self-contained and can be applied/committed in any order after step 1 is merged.

---

- [ ] 1. **Fix hardcoded `actionUrl` values in `AdminAnalyticsService.java`**

  The backend currently emits `/admin/subscriptions?filter=expiring` and `/admin/subscriptions?filter=expired`. Neither route exists in App.jsx. The correct route is `/admin/owner-subscriptions`. The status query param value must match what `OwnerSubscriptions.jsx` passes to the API: `EXPIRING` for expiring and `EXPIRED` for expired — but the URL param sent is `EXPIRING_SOON` because step 4 will map it. Leave the failed-payments URL (`/admin/payments?filter=failed`) alone — that route exists.

  **File:** `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\AdminAnalyticsService.java`

  **Change at line 169** — expiring subscriptions alert:
  ```diff
  - .actionUrl("/admin/subscriptions?filter=expiring")
  + .actionUrl("/admin/owner-subscriptions?status=EXPIRING_SOON")
  ```

  **Change at line 183** — expired subscriptions alert:
  ```diff
  - .actionUrl("/admin/subscriptions?filter=expired")
  + .actionUrl("/admin/owner-subscriptions?status=EXPIRED")
  ```

  Line 199 (failed payments): **no change** — `/admin/payments?filter=failed` routes to `AdminPayments` which exists.

  **Verify:** Run the Spring Boot application. Hit `GET /api/admin/dashboard` (authenticated as ADMIN). Confirm the `alerts.recentAlerts` array contains items whose `actionUrl` is `/admin/owner-subscriptions?status=EXPIRING_SOON` and `/admin/owner-subscriptions?status=EXPIRED`.

---

- [ ] 2. **Replace `window.location.href` with `useNavigate` in `Dashboard.jsx`**

  `window.location.href` causes a full browser navigation, unmounting the entire React app and re-mounting from scratch. `useNavigate` keeps the React router context intact and navigates client-side.

  `useNavigate` is not currently imported. The existing import on line 1 only pulls from `'../../components/ui'` — add a new import from `'react-router-dom'`.

  **File:** `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Dashboard.jsx`

  **Step 2a — Add import** (after line 4, before `import './Dashboard.css'`):
  ```diff
  + import { useNavigate } from 'react-router-dom'
  ```
  Insert as the 5th import line (after `adminDashboardService` import, before the CSS import).

  **Step 2b — Add hook** inside `AdminDashboard` component body, immediately after the opening line of the component (before the first `useState` call, around line 9):
  ```diff
  + const navigate = useNavigate()
  ```

  **Step 2c — Replace navigation call at line 182** (the exact current line; numbering shifts +2 after the two additions above — adjust as needed):
  ```diff
  - onClick={() => window.location.href = alert.actionUrl}
  + onClick={() => navigate(alert.actionUrl)}
  ```

  **Verify:** `cd "d:\Last Project\HostelManagement_Frontend" && npm run build` — build must complete with no errors. Manually confirm clicking View on an alert navigates without a full page reload.

---

- [ ] 3. **Replace `window.location.href` with `useNavigate` in `DashboardHome.jsx`**

  Same root cause as step 2. `DashboardHome.jsx` has an identical `window.location.href = alert.actionUrl` on line 182 and also has no `useNavigate` import.

  **File:** `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\DashboardHome.jsx`

  **Step 3a — Add import** (after the existing line 1 `import { useEffect, useState } from 'react'`):
  ```diff
  + import { useNavigate } from 'react-router-dom'
  ```
  Insert as line 2.

  **Step 3b — Add hook** inside `DashboardHome` component body, immediately after `const [dashboard, setDashboard] = useState(null)` (around line 9):
  ```diff
  + const navigate = useNavigate()
  ```

  **Step 3c — Replace navigation call at line 182** (adjust line number by +2 after additions):
  ```diff
  - onClick={() => window.location.href = alert.actionUrl}
  + onClick={() => navigate(alert.actionUrl)}
  ```

  **Verify:** `cd "d:\Last Project\HostelManagement_Frontend" && npm run build` — build must complete with no errors.

---

- [ ] 4. **Add `useSearchParams` pre-filter to `OwnerSubscriptions.jsx`**

  When the user clicks View on a subscription alert, they land on `/admin/owner-subscriptions?status=EXPIRING_SOON` or `?status=EXPIRED`. Currently the page ignores query params and shows all subscriptions. This step reads the `status` param on mount and pre-populates the status filter so the list is already filtered.

  **Mapping required:** The URL carries `EXPIRING_SOON` (from the backend) but the page's filter dropdown uses `EXPIRING` (the OwnerSubscription lifecycle enum value). Map `EXPIRING_SOON → EXPIRING`; `EXPIRED → EXPIRED` (direct match); any other value → `''` (no filter).

  The existing `useEffect` already re-runs when `status` state changes, so pre-setting `status` state on mount is sufficient — no duplicate fetch logic needed.

  **File:** `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\OwnerSubscriptions.jsx`

  **Step 4a — Add `useSearchParams` to the existing react-router-dom import** (current line 2):
  ```diff
  - import { useNavigate } from 'react-router-dom'
  + import { useNavigate, useSearchParams } from 'react-router-dom'
  ```

  **Step 4b — Declare `useSearchParams` hook** inside the component, immediately after `const navigate = useNavigate()` (currently line 11):
  ```diff
  + const [searchParams] = useSearchParams()
  ```

  **Step 4c — Add a one-time mount effect** that reads the query param and pre-populates the status filter. Insert this new `useEffect` immediately after the `const [error, setError] = useState('')` declaration (currently line 19), before the existing data-fetching `useEffect`:
  ```javascript
  // Pre-populate status filter from URL query param (e.g. from dashboard alert links)
  useEffect(() => {
    const paramStatus = searchParams.get('status')
    if (!paramStatus) return
    // Map backend URL values to the filter enum values used by this page
    const statusMap = {
      EXPIRING_SOON: 'EXPIRING',
      EXPIRED: 'EXPIRED',
    }
    const mapped = statusMap[paramStatus]
    if (mapped) setStatus(mapped)
  }, []) // intentionally empty — run only once on mount
  ```

  Do NOT add `searchParams` to the dependency array; this effect is intentionally mount-only so navigating away and back does not reset a manually changed filter.

  **Verify:** `cd "d:\Last Project\HostelManagement_Frontend" && npm run build` — build must complete with no errors. Manually navigate to `/admin/owner-subscriptions?status=EXPIRING_SOON` and confirm the Lifecycle status dropdown shows `EXPIRING` pre-selected and the table is filtered accordingly. Navigate to `?status=EXPIRED` and confirm `EXPIRED` is pre-selected. Navigate to `/admin/owner-subscriptions` (no param) and confirm no filter is applied (existing behavior preserved). Change the dropdown manually and confirm the filter responds normally.

---

## Summary of all changed lines

| File | Lines changed | What |
|---|---|---|
| `AdminAnalyticsService.java` | 169, 183 | Fix two broken `actionUrl` paths |
| `Dashboard.jsx` | +import, +hook, 182 | Replace `window.location.href` → `navigate()` |
| `DashboardHome.jsx` | +import, +hook, 182 | Replace `window.location.href` → `navigate()` |
| `OwnerSubscriptions.jsx` | 2, +hook line, +useEffect | Add URL param pre-filter |

**Files NOT touched:** `App.jsx`, any other service, controller, DTO, or component not listed above.
