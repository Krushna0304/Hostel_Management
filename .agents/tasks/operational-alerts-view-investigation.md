# Operational Alerts "View" Button — Investigation Report

## Summary Answer

The "View" buttons do nothing because the `actionUrl` values sent by the backend (`/admin/subscriptions?filter=expiring` and `/admin/subscriptions?filter=expired`) **do not match any registered route in `App.jsx`**. The app navigates to a dead path, which React Router catches with the `path="*"` catch-all and immediately redirects to `/` (root), which then redirects back to `/admin/dashboard` — so the user sees no visible change at all.

There is a secondary issue: the button uses `window.location.href` (a full-page reload navigation) instead of React Router's `navigate()`. This causes a full page reload even when the path _is_ correct.

---

## Evidence

### 1. The `actionUrl` values from the backend

**File:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/service/AdminAnalyticsService.java`, lines ~169–185

```java
.actionUrl("/admin/subscriptions?filter=expiring")   // Expiring soon alert
.actionUrl("/admin/subscriptions?filter=expired")     // Expired alert
.actionUrl("/admin/payments?filter=failed")           // Failed payments alert
```

The backend hardcodes the path as `/admin/subscriptions`.

### 2. The route does not exist in App.jsx

**File:** `HostelManagement_Frontend/src/App.jsx`

The admin routes registered are:
```
/admin/dashboard
/admin/profile
/admin/owners
/admin/owner-subscriptions        ← closest match, but different path
/admin/subscription-activity
/admin/hostels
/admin/tenants
/admin/payments
/admin/subscription-plans
/admin/subscription-plans/:planId/versions
/admin/subscription-plans/:planId/versions/create
/admin/subscription-plans/:planId/versions/:versionId/edit
/admin/features
/admin/agreements
/admin/support
/admin/notifications
/admin/reports
/admin/audit
/admin/system
/admin/settings
```

**`/admin/subscriptions` is not registered.** The page that shows owner subscriptions is at `/admin/owner-subscriptions`, served by `AdminOwnerSubscriptions` (`OwnerSubscriptions.jsx`).

### 3. What happens when the View button is clicked

**File:** `HostelManagement_Frontend/src/pages/Admin/Dashboard.jsx` (and `DashboardHome.jsx`), lines ~177–185

```jsx
{alert.actionUrl && (
  <Button
    label="View"
    size="sm"
    className="ml-4"
    onClick={() => window.location.href = alert.actionUrl}
  />
)}
```

The `onClick` calls `window.location.href = "/admin/subscriptions?filter=expiring"`. This triggers a full page reload and navigates to `/admin/subscriptions`. React Router has no route for that path, so the `path="*"` catch-all fires:

```jsx
<Route path="*" element={<Navigate to="/" replace />} />
```

Which redirects to `/`, which then redirects to `/admin/dashboard` (since the user is an ADMIN). The user ends up back on the dashboard — visually nothing happened.

### 4. The `actionUrl` condition gates button visibility

The button only renders `if (alert.actionUrl)`. The backend does set `actionUrl` for both subscription alerts, so the button is visible. The problem is entirely in the path mismatch.

---

## Root Causes (Two Issues)

| # | Issue | Location | Impact |
|---|-------|----------|--------|
| 1 | Backend sends `/admin/subscriptions` which has no matching React route | `AdminAnalyticsService.java` | Navigates to a non-existent route → caught by `*` catch-all → redirected back to dashboard |
| 2 | Frontend uses `window.location.href` instead of React Router's `navigate()` | `Dashboard.jsx` / `DashboardHome.jsx` | Causes full page reload; also means relative paths behave differently inside a SPA |

---

## Recommendations (do not implement — investigation only)

### Fix 1 — Correct the backend `actionUrl` paths

In `AdminAnalyticsService.java`, change:
```java
// Before
.actionUrl("/admin/subscriptions?filter=expiring")
.actionUrl("/admin/subscriptions?filter=expired")

// After
.actionUrl("/admin/owner-subscriptions?status=EXPIRING")
.actionUrl("/admin/owner-subscriptions?status=EXPIRED")
```

The `OwnerSubscriptions.jsx` page already has a `status` filter field. Passing `status=EXPIRING` or `status=EXPIRED` as a query param would pre-filter the list — but the page would need to read the query param on mount to apply the filter automatically (currently it does not).

Alternatively use simpler paths that just navigate to the correct page without a filter:
```java
.actionUrl("/admin/owner-subscriptions")
```

### Fix 2 — Use React Router `navigate()` in the frontend

Both `Dashboard.jsx` and `DashboardHome.jsx` should import `useNavigate` and replace `window.location.href`:

```jsx
// Add import
import { useNavigate } from 'react-router-dom'

// Inside the component
const navigate = useNavigate()

// In the button onClick
onClick={() => navigate(alert.actionUrl)}
```

This avoids the full-page reload and lets React Router handle the navigation properly within the SPA.

### Fix 3 (optional enhancement) — Pre-filter by status query param

If the intent is to land on the Owner Subscriptions page with the relevant filter already applied, `OwnerSubscriptions.jsx` would need a small addition to read `?status=EXPIRING` from the URL on mount:

```jsx
import { useSearchParams } from 'react-router-dom'

const [searchParams] = useSearchParams()
// In useEffect or initial state:
const [status, setStatus] = useState(searchParams.get('status') || '')
```

---

## Files Involved

| File | Role |
|------|------|
| `HostelManagment_Backend/.../service/AdminAnalyticsService.java` | Sets the wrong `actionUrl` path (root cause) |
| `HostelManagement_Frontend/src/App.jsx` | Has no `/admin/subscriptions` route registered |
| `HostelManagement_Frontend/src/pages/Admin/Dashboard.jsx` | Uses `window.location.href` instead of `navigate()` |
| `HostelManagement_Frontend/src/pages/Admin/DashboardHome.jsx` | Same issue as Dashboard.jsx |
| `HostelManagement_Frontend/src/pages/Admin/OwnerSubscriptions.jsx` | The correct destination page (at `/admin/owner-subscriptions`) |
