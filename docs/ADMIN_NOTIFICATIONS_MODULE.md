# Admin Notifications Module

## Findings

Older admin architecture and API documents describe an `admin_notifications` inbox, read/unread state, preferences, and user actions. Those features are not present in the current codebase. The backend does have a scheduled plan-expiry notification system with persisted tenant notifications, delivery states (`PENDING`, `SENT`, `DELIVERED`, `FAILED`, `CANCELLED`), retry tracking, delivery callbacks, and delivery statistics. The admin navigation route existed but rendered the Owners page.

## Purpose

Provide administrators a platform-wide, read-only operational view of scheduled tenant notification delivery. It helps identify delivery backlog and failures and inspect status, type, schedule, retry count, tenant, and agreement. Message bodies and recipient contact information are not needed for this monitoring task and are excluded.

## Industry-aligned plan

1. Reuse the persisted delivery queue and expose admin-only, paginated list and aggregate endpoints.
2. Support search, delivery status, notification type, and scheduled-date filters.
3. Build a delivery dashboard with status totals, clear failure states, pagination, loading, error, and empty states.
4. Keep initial operations read-only; retry and manual status correction should be a later audited workflow with role checks and reason capture.
5. If the product needs an admin alert inbox, implement it as a separate durable domain with read state, preference management, deduplication, and event ownership rather than conflating it with tenant delivery records.

## Implemented

- `/admin/notifications` is now an admin-only delivery monitor using `/admin/notifications` and `/admin/notifications/summary`.
- List filters are applied server-side and results are paginated. Summary totals cover all delivery records.
- The admin page replaces the Owners placeholder and displays queue totals, status, type, scheduled/sent timestamps, and retry progress.
- The API returns no actual message text, phone number, variables, or provider credentials.

## Current limitations

This is delivery monitoring for plan-expiry notifications; it is not the admin inbox described by older plans. Delivery retries and manual status corrections remain outside this page. Delivery statistics currently summarize all stored records and do not honor list filters.
