# Display Active Subscription Plans on Landing Page

The implementation adds a public-facing endpoint that fetches active subscription plans with their current version features, sorted by price in ascending order. This allows the landing page to display available plans for purchase. The endpoint chains together the admin repository filter, the existing plan detail service, and returns a clean list of `PlanDetail` DTOs.

**Watch for:** No authentication check on the endpoint; confirm whether this should be truly public or restricted. The service makes N+1 queries (one per plan) to fetch plan details, which could be inefficient at scale.

**Verdict**: NEEDS_CHANGES

## High-level view

The new endpoint at `GET /owner/subscription/plans` retrieves active plans directly from the repository and enriches each with feature details via the admin service's `getPlanDetail()` method. The response is sorted by monthly price, making it suitable for a pricing comparison UI. The endpoint is publicly accessible with no auth check—if landing page visibility is intentional, this is fine; if not, it needs a guard. The service layer makes an individual service call per plan, which works for small plan counts but will become a bottleneck with dozens of plans and concurrent traffic.

## <details><summary>Issues (2)</summary>

1. **Missing authentication check** — endpoint is under `/owner/subscription` but has no security annotation or context check. Confirm whether this should be public or owner-authenticated.
2. **N+1 query pattern** — service calls `getPlanDetail()` once per plan, which loads features separately each time. Should batch-load all features in one query or add caching if plan lists grow.

</details>

<details>
<summary>Details</summary>

### Endpoint access control

The endpoint is routed under `/owner/subscription/plans` but has no `@PreAuthorize`, `@Secured`, or auth context check. The path suggests it's owner-scoped, yet any unauthenticated request will receive the plan list. This is either intentional (truly public API for discovery) or a gap. The endpoint should either require authentication via a security annotation, or be moved to a public path like `/public/subscription/plans` to make the design explicit.

### N+1 query in plan detail fetching

The `getActivePlans()` method fetches active plans once (`adminSubscriptionPlanRepository.filterPlans(null, true)`), then calls `adminSubscriptionPlanService.getPlanDetail(plan.getPlanId())` for each plan in a stream. The `getPlanDetail()` method queries the database to find the current version and its features (visible in the DTO builder in `AdminSubscriptionPlanService`). With N plans, this results in 1 + N queries instead of 1 + 1. For a small plan catalog this is acceptable, but if owners add dozens of plans or concurrent requests hit this endpoint, the N+1 becomes a bottleneck. Consider batch-loading all features in a single query, or adding caching at the service or HTTP layer.

### Price sorting and null safety

The sort applies a null check (`plan.getPriceMonthly() != null ? plan.getPriceMonthly().doubleValue() : Double.MAX_VALUE`), so plans with null monthly price sort to the end, which is sensible. This handles the edge case where a plan version has only annual pricing or no pricing set.

</details>

## File map

<details>
<summary>Changed files</summary>

- **SubscriptionController.java** — added `GET /owner/subscription/plans` endpoint that calls the service and returns the plan list.
- **SubscriptionService.java** — added `getActivePlans()` method that fetches active plans from the repository, enriches each with feature details via the admin service, sorts by price ascending, and returns the DTO list.

**Full diff:** `git diff main -- src/main/java/com/krunity/HostelManagment/controller/SubscriptionController.java src/main/java/com/krunity/HostelManagment/service/SubscriptionService.java`

</details>
