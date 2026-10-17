# Operational alerts View button navigation fix

The dashboard's "View" button on operational alerts did nothing because the backend was returning `actionUrl` values that were relative paths (`/admin/owner-subscriptions?status=EXPIRING_SOON`), and both dashboard components were navigating with `window.location.href` — a full-page reload that breaks out of the React Router context, causing the SPA to lose its auth state and land on a blank or login screen. The fix replaces `window.location.href` with React Router's `useNavigate` in both dashboard components and updates the backend to emit the correct relative path format. The `OwnerSubscriptions` page is extended to read the `?status=` query param on mount and pre-populate the lifecycle status filter so users arrive on a pre-filtered view.

Watch for: **(confirmed)** `Dashboard.jsx` and `DashboardHome.jsx` are near-identical components rendering the same dashboard — the response shape they expect differs (`dashboard.data?.metrics` vs `dashboard.metrics`), which is a pre-existing asymmetry, not introduced here. The alert navigation fix applies correctly to both.

**Verdict**: APPROVED

---

## High-level view

Both dashboard components now call `navigate(alert.actionUrl)` instead of `window.location.href = alert.actionUrl`, keeping navigation inside the React Router context and preserving auth state. The backend emits `/admin/owner-subscriptions?status=EXPIRING_SOON` and `/admin/owner-subscriptions?status=EXPIRED`, which are valid paths for this router.

`OwnerSubscriptions` reads `searchParams.get('status')` once on mount and maps `EXPIRING_SOON` → `EXPIRING` (the enum value the filter `<SelectField>` and the API both understand). A user arriving from the dashboard alert lands with the filter pre-applied; manually changing the filter works exactly as before because the mapping only runs once.

No API endpoints, response DTOs, or App.jsx routing were touched. The `FAILED_PAYMENTS` alert still points to `/admin/payments?filter=failed` — that path exists in the router, so it will navigate correctly, though the payments page's handling of the `?filter=failed` param was not part of this change and may or may not pre-populate a filter.

---

<details>
<summary>Issues (1)</summary>

1. **`/admin/payments?filter=failed` param may be silently ignored** — The backend emits `actionUrl: "/admin/payments?filter=failed"` for the FAILED_PAYMENTS alert and the navigation will now correctly route to that page. Whether the Payments page reads and acts on `?filter=failed` is unverified. If it doesn't, the View button for failed-payment alerts will navigate without pre-filtering, giving users a worse experience than the subscription alerts. Verify `AdminPayments` reads this param, or accept it as a known gap.

</details>

---

<details>
<summary>Details</summary>

### `window.location.href` → `useNavigate` in both dashboards

Both `Dashboard.jsx` and `DashboardHome.jsx` now import `useNavigate` from `react-router-dom` and call `navigate(alert.actionUrl)` inside the alert card's View button `onClick`. The previous `window.location.href` assignment caused a full-page reload, which clears the in-memory React Router context and causes the SPA to re-initialize — usually landing the user at the login screen or the root redirect rather than the target page. This is confirmed as the root cause of "nothing happens."

### Query-param pre-population in `OwnerSubscriptions`

The `useEffect` that reads `searchParams.get('status')` runs once on mount with an empty dependency array. The mapping is explicit:

```
EXPIRING_SOON → EXPIRING   (matches the SelectField option and API enum)
EXPIRED       → EXPIRED    (matches directly)
```

`EXPIRING_SOON` is the value the backend places in the URL to describe the alert type; `EXPIRING` is what the subscription list API and the `<SelectField>` option list both expect. Any param value not in the map is silently ignored and the page renders with no filter pre-applied. Manual filter changes go through `updateFilter(setStatus)` and are entirely independent of the mount-time path.

### `FAILED_PAYMENTS` action URL (possible gap)

The backend emits `/admin/payments?filter=failed`. Navigation will succeed — `AdminPayments` is registered in App.jsx at that path. Whether `AdminPayments` reads and applies the `?filter=failed` param was not part of this change and is not verified here. If it doesn't, users clicking View on a failed-payment alert will land on the unfiltered payments page. This is *possible* rather than *confirmed* because `AdminPayments` was not read.


</details>

---

<details>
<summary>File map</summary>

| File | What changed |
|---|---|
| `AdminAnalyticsService.java` | `actionUrl` values in `generateAlerts()` updated to use query-param paths |
| `Dashboard.jsx` | `useNavigate` added; alert View button uses `navigate(alert.actionUrl)` |
| `DashboardHome.jsx` | Same `useNavigate` fix as Dashboard.jsx |
| `OwnerSubscriptions.jsx` | Mount effect reads `?status=` param and maps to filter state via `statusMap` |

Full diff: `git diff main -- HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/service/AdminAnalyticsService.java HostelManagement_Frontend/src/pages/Admin/Dashboard.jsx HostelManagement_Frontend/src/pages/Admin/DashboardHome.jsx HostelManagement_Frontend/src/pages/Admin/OwnerSubscriptions.jsx`

</details>
