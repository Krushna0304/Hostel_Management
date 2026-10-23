# Admin Audit & Security Module

## Findings

The admin navigation already had an Audit & Security entry, but `/admin/audit` rendered the Owners page. The API reference described centralized audit, login, locked-account, and suspicious-activity endpoints that were not implemented. Existing audit data is split across dedicated stores for MFA events, subscription transitions, tenant account changes, and system maintenance.

## Purpose and scope

Provide administrators a restricted, searchable record of authentication activity so they can investigate failed sign-ins and review access patterns. The module is read-only. It must never display passwords, MFA secrets, recovery codes, or access tokens. Account unlock and other security-changing controls need explicit audited workflows and are outside this first monitoring slice.

## Industry-aligned plan

1. Persist successful and failed login attempts, including unknown usernames, timestamp, source IP, and bounded user-agent. Never persist credentials or tokens.
2. Expose a paginated admin-only API with outcome, username, event type, and time-range filters.
3. Build a focused admin page with filters, pagination, clear outcomes, and event details useful for investigation.
4. Consolidate existing MFA, subscription, tenant-account, and maintenance audit stores into a unified event timeline in a follow-up, retaining their source context and permissions.
5. Add retention/archival policy, monitored alert thresholds, and audit integrity controls before claiming compliance-grade or tamper-evident coverage.

## Implemented in this slice

- `POST /users/login` records the authentication outcome. The audit writer is best-effort and does not change authentication behavior if persistence fails.
- `GET /admin/audit/security-events` is restricted to `ADMIN`. It supports pagination, username search, success/failure, event type, and a half-open time range (`from` inclusive, `to` exclusive).
- `/admin/audit` now provides a read-only sign-in event table, filters, failure indicators, and pagination.
- Migration `V2_0__create_security_audit_events.sql` creates the event table and query indexes.

## Known gaps

The current feed records login attempts; MFA events and admin mutations remain in their existing audit stores and are not yet unified. The event table has no retention job or tamper-evident storage. Failed attempts do not currently trigger alerts or account lockouts. IP uses the servlet remote address; proxy deployments should configure trusted-proxy handling before treating it as the client IP.
