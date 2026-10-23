# Admin Agreement Workflow Monitoring

## Purpose

Give platform administrators a read-only view of tenant agreement progress across hostels. The operational questions are: how many agreements are awaiting tenant action, which agreements are active or settled, and what are the recorded tenant, property, room, dates, and financial terms?

## Existing implementation found

- The admin navigation already advertised `/admin/agreements`, but the route rendered the Owners page.
- `AgreementController` supports listing all agreements and detailed agreement records under `/api/agreements`; `AgreementService` stores workflow state in MongoDB. Agreement records use statuses such as `PENDING_TENANT_ACTION`, `ACTIVE`, `SETTLED`, `REJECTED`, and `EXPIRED`.
- `AgreementMapper` enriches results with tenant and location names, and `AgreementResponse` includes agreement dates and financial fields.
- `ADMIN_API_REFERENCE.md` describes a paginated `/admin/agreements` API family. The dedicated admin endpoint is now implemented at `GET /admin/agreements`; it returns all matching owner agreements in a monitoring DTO without QR activation secrets.

## Industry-aligned scope

The monitoring view is read-only and prioritizes workflow visibility over administering legal agreement contents. It provides status totals, search across tenant/contact/property/room/agreement ID, a status filter, a scan-friendly table, and a detail view. Errors, loading, and empty states are explicit. Administrative actions that alter or terminate an agreement are excluded because the current agreement API does not define a safe admin action/audit workflow.

## Implementation plan

1. Add a dedicated admin-only read endpoint and monitoring DTO with owner identity and no activation secrets.
2. Add status summaries, search and status filtering, a responsive table, and a read-only detail dialog.
3. Route the existing admin navigation item to that page.
4. For larger deployments, replace the all-records endpoint with a dedicated admin-only paginated/filterable API and add owner identity to the response. The API reference's pagination and owner/tenant filters are a target contract, not currently available behavior.

## Current limitation

The endpoint currently loads all agreements without pagination or server-side filters. Add indexed pagination and filters before the collection grows substantially. The module does not change agreements or their lifecycle.
