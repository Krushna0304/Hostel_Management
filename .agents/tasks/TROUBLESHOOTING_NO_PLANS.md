# Troubleshooting: "No subscription plans available"

## Problem
When navigating to `/register-owner`, the page shows "No subscription plans available at the moment" even though the API request succeeds (200 OK).

## Root Cause Analysis

The API is working correctly (`GET /api/subscriptions/plans` returns 200), but the response might contain an empty array if there are no active subscription plans in the database.

## Solution Steps

### Step 1: Check if Plans Exist in Database

Run this query to check for active plans:

```sql
SELECT * FROM subscription_plan WHERE is_active = true;
```

**Expected**: At least 1-4 plans (Standard, Trial, Pro, Custom)

**If empty**: You need to create plans first!

### Step 2: Create Subscription Plans (if missing)

You need to create plans through the Admin panel or directly in database:

#### Option A: Via Admin Panel (Recommended)
1. Login as ADMIN user
2. Navigate to `/admin/subscription-plans`
3. Create plans:
   - **Standard Plan**: ₹100/month, basic features
   - **Trial Plan**: ₹1000/month, trial available
   - **Pro Plan**: ₹1999/month, full features
   - **Custom Plan**: ₹0/month (or custom pricing)

4. For each plan, create at least ONE version:
   - Set `isCurrent = true`
   - Set pricing (priceMonthly, priceAnnually)
   - Set trial days (if applicable)

#### Option B: Via SQL (Quick Fix)

```sql
-- Insert Standard Plan
INSERT INTO subscription_plan (plan_id, plan_name, description, is_active, created_at)
VALUES 
  (gen_random_uuid(), 'Standard Plan', 'This is the standard plan', true, NOW());

-- Get the plan_id from above
-- Then insert a version:
INSERT INTO subscription_plan_version (
  version_id, plan_id, version_number, price_monthly, price_annually, 
  trial_days, is_current, created_at
)
VALUES (
  gen_random_uuid(), 
  '<plan_id_from_above>',
  1,
  100.00,
  1200.00,
  0,
  true,
  NOW()
);
```

### Step 3: Verify API Response

After creating plans, test the API:

```bash
curl http://localhost:8080/api/subscriptions/plans
```

**Expected Response:**
```json
{
  "success": true,
  "data": [
    {
      "planId": "uuid",
      "planName": "Standard Plan",
      "description": "...",
      "priceMonthly": 100.00,
      "priceAnnually": 1200.00,
      "isActive": true,
      "currentVersionId": "uuid",
      "trialDays": 0,
      "features": [...]
    }
  ],
  "count": 1,
  "timestamp": "2026-10-07T..."
}
```

### Step 4: Check Frontend Console

Open browser console (F12) and check for logs:

```
Fetching subscription plans...
Plans API response: { data: { success: true, data: [...] } }
Plans data: [...]
Plans count: 4
Plans set successfully: [...]
```

**If you see "Plans count: 0"** → Database has no plans
**If you see "Plans data is not an array"** → API response structure issue

### Step 5: Verify SecurityConfig

Ensure the endpoint is public:

```java
.requestMatchers("/api/subscriptions/**").permitAll()
```

**Location**: `src/main/java/.../security/SecurityConfig.java`

This should already be fixed in the latest commit.

## Current Implementation Status

### ✅ Fixed Issues:
1. API endpoint corrected: `/api/subscriptions/plans` (was calling wrong endpoint)
2. SecurityConfig updated: All `/api/subscriptions/**` are public
3. Added comprehensive console logging for debugging
4. Handles multiple response structures
5. Plan pre-selection from Landing page works

### ⚠️ Remaining Issue:
**Database likely has no subscription plans**

This is NOT a code issue - it's a data issue!

## Quick Test

### Test 1: Check API Response
```bash
curl -X GET http://localhost:8080/api/subscriptions/plans
```

Should return JSON with plans array.

### Test 2: Check Database
```sql
SELECT 
  p.plan_name, 
  p.is_active,
  v.version_number,
  v.is_current,
  v.price_monthly
FROM subscription_plan p
LEFT JOIN subscription_plan_version v ON p.plan_id = v.plan_id
WHERE p.is_active = true;
```

Should return at least 1 row.

### Test 3: Check Frontend
1. Open http://localhost:3000/register-owner
2. Open browser console (F12)
3. Look for log: "Plans count: X"
4. If X = 0 → Database has no plans
5. If X > 0 → Plans loaded successfully!

## How to Populate Test Data

### Quick Script (Run in psql or pgAdmin):

```sql
-- Create Standard Plan
DO $$
DECLARE
  v_plan_id UUID;
BEGIN
  -- Insert plan
  INSERT INTO subscription_plan (plan_id, plan_name, description, is_active, created_at)
  VALUES (gen_random_uuid(), 'Standard Plan', 'Basic hostel management', true, NOW())
  RETURNING plan_id INTO v_plan_id;
  
  -- Insert version
  INSERT INTO subscription_plan_version (
    version_id, plan_id, version_number, price_monthly, price_annually,
    trial_days, is_current, created_at
  ) VALUES (
    gen_random_uuid(), v_plan_id, 1, 100.00, 999.00, 0, true, NOW()
  );
END $$;

-- Create Trial Plan
DO $$
DECLARE
  v_plan_id UUID;
BEGIN
  INSERT INTO subscription_plan (plan_id, plan_name, description, is_active, created_at)
  VALUES (gen_random_uuid(), 'Trial Plan', 'Manage your hostels efficiently', true, NOW())
  RETURNING plan_id INTO v_plan_id;
  
  INSERT INTO subscription_plan_version (
    version_id, plan_id, version_number, price_monthly, price_annually,
    trial_days, is_current, created_at
  ) VALUES (
    gen_random_uuid(), v_plan_id, 1, 1000.00, 12000.00, 30, true, NOW()
  );
END $$;

-- Create Pro Plan
DO $$
DECLARE
  v_plan_id UUID;
BEGIN
  INSERT INTO subscription_plan (plan_id, plan_name, description, is_active, created_at)
  VALUES (gen_random_uuid(), 'Pro Plan', 'Manage Your Pro plan', true, NOW())
  RETURNING plan_id INTO v_plan_id;
  
  INSERT INTO subscription_plan_version (
    version_id, plan_id, version_number, price_monthly, price_annually,
    trial_days, is_current, created_at
  ) VALUES (
    gen_random_uuid(), v_plan_id, 1, 1999.00, 10950.00, 0, true, NOW()
  );
END $$;

-- Create Custom Plan (Free)
DO $$
DECLARE
  v_plan_id UUID;
BEGIN
  INSERT INTO subscription_plan (plan_id, plan_name, description, is_active, created_at)
  VALUES (gen_random_uuid(), 'Custom PLan', 'This is the custom Plan', true, NOW())
  RETURNING plan_id INTO v_plan_id;
  
  INSERT INTO subscription_plan_version (
    version_id, plan_id, version_number, price_monthly, price_annually,
    trial_days, is_current, created_at
  ) VALUES (
    gen_random_uuid(), v_plan_id, 1, 0.00, 0.00, 0, true, NOW()
  );
END $$;
```

## Expected Result After Fix

After running the SQL script:

1. Refresh `/register-owner` page
2. Should see 4 plans displayed:
   - Standard Plan (₹100/month)
   - Trial Plan (₹1000/month, 30 days trial)
   - Pro Plan (₹1999/month)
   - Custom Plan (₹0/month)

3. Console logs should show:
   ```
   Plans count: 4
   Plans set successfully: [...]
   ```

4. Clicking "Choose Pro Plan" from Landing should pre-select Pro Plan

## Additional Debugging

If plans still don't show after adding data:

### Check 1: API endpoint accessibility
```bash
curl -v http://localhost:8080/api/subscriptions/plans
```

Look for:
- Status: 200 OK ✅
- Status: 403 Forbidden ❌ (SecurityConfig issue)
- Status: 404 Not Found ❌ (Wrong endpoint)

### Check 2: CORS issues
Check browser console for CORS errors. Should see:
```
Access-Control-Allow-Origin: http://localhost:3000
```

### Check 3: Frontend API base URL
Check `src/services/apiClient.js`:
```javascript
baseURL: process.env.REACT_APP_API_BASE_URL || 'http://localhost:8080'
```

### Check 4: Response structure
Add this to OwnerRegistration.jsx:
```javascript
console.log('Full response:', JSON.stringify(response, null, 2))
```

## Summary

**The API code is correct.** The issue is likely:
1. ❌ No plans in database
2. ✅ API endpoint working
3. ✅ SecurityConfig correct
4. ✅ Frontend code correct

**Solution**: Run the SQL script above to populate test data, then refresh the page.

**After fix**: Plans will load and display correctly!
