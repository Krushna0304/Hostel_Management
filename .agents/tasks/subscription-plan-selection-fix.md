# Subscription Plan Selection Fix

## Problem

When navigating to the owner registration page (`/register-owner`), all subscription plans were showing as "Selected" instead of none, or only the pre-selected plan when coming from the landing page.

### Expected Behavior:
1. From landing page → Click "Choose Paid Plan" → Only that plan should be selected on registration page
2. Direct navigation to `/register-owner` → No plan should be selected initially

### Actual Behavior:
- All plans showed "✓ Selected" badge
- User couldn't tell which plan they had chosen

## Root Cause

Two issues identified:

1. **Incorrect URL in landing page**: The landing page (`landing.js`) was generating links like `/register?plan=...` but the actual route is `/register-owner?plan=...`

2. **Missing explicit null initialization**: When no plan was pre-selected (direct navigation), the `selectedPlan` state wasn't explicitly set to `null` in the useEffect, potentially causing stale state or comparison issues.

## The Fix

### File 1: `landing.js`

**Changed:**
```javascript
// BEFORE
<a href="/register?plan=${planSlug}" class="btn-primary">Choose ${plan.name}</a>

// AFTER
<a href="/register-owner?plan=${planSlug}" class="btn-primary">Choose ${plan.name}</a>
```

**Impact**: Plan selection from landing page now correctly navigates to owner registration with query parameter.

### File 2: `OwnerRegistration.jsx`

**Changed:**
Added explicit `setSelectedPlan(null)` when no plan is pre-selected:

```javascript
// After checking for state and query params
if (state) {
  // ... find and select plan from state
} else if (planSlug) {
  // ... find and select plan from query
} else {
  console.log('No plan pre-selected, user must choose')
  // Explicitly set to null when no plan is passed
  setSelectedPlan(null)
}
```

**Impact**: Ensures clean state when navigating directly to registration page without pre-selection.

## How Plan Selection Works Now

### Scenario 1: From Landing Page

```
User Flow:
1. User on localhost:3000/landing
2. Clicks "Choose Paid Plan" button
3. Navigates to /register-owner (with state: { selectedPlan: plan })
   OR
   Navigates to /register-owner?plan=paid-plan (from static landing.html)
4. OwnerRegistration loads plans from API
5. Searches for matching plan using:
   - plan.planId (from state)
   - plan.slug or plan.planName (from query param)
6. Sets selectedPlan to the matched plan
7. Only that plan shows "✓ Selected" badge
```

### Scenario 2: Direct Navigation

```
User Flow:
1. User navigates directly to localhost:3000/register-owner
2. OwnerRegistration loads plans from API
3. No state or query param found
4. selectedPlan explicitly set to null
5. No plan shows "✓ Selected" badge
6. User must click a plan card to select it
```

## Testing

### Test Case 1: Pre-selected plan from landing
1. Navigate to `/landing`
2. Click any "Choose Plan" button
3. Verify: Registration page loads with only that plan selected
4. Verify: Selected plan shows "✓ Selected" badge
5. Verify: Other plans don't have the badge

### Test Case 2: Direct navigation
1. Navigate directly to `/register-owner`
2. Verify: No plan is selected initially
3. Verify: No "✓ Selected" badges visible
4. Click a plan card
5. Verify: Only the clicked plan shows selected

### Test Case 3: Query parameter navigation
1. Navigate to `/register-owner?plan=pro-plan`
2. Verify: Pro plan is auto-selected
3. Verify: Only Pro plan shows "✓ Selected"

## Related Files

- `d:\Last Project\HostelManagement_Frontend\public\landing.js` - Static landing page
- `d:\Last Project\HostelManagement_Frontend\src\pages\Public\Landing.jsx` - React landing page
- `d:\Last Project\HostelManagement_Frontend\src\pages\Auth\OwnerRegistration.jsx` - Registration component
- `d:\Last Project\HostelManagement_Frontend\src\pages\Auth\OwnerRegistration.css` - Styling (no changes)

## Status

✅ Fixed  
✅ Ready for testing  
⏳ Awaiting user verification
