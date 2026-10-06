-- Flyway Migration: V1_8__initialize_subscription_system.sql
-- Initialize subscription system with plans and owner assignments
-- Execution: Automatic via Flyway on application startup

-- ============================================================
-- 1. Create Default Subscription Plans
-- ============================================================

-- FREE Plan (default for existing owners)
INSERT INTO subscription_plans (plan_id, plan_name, plan_slug, description, is_default_plan, is_active)
VALUES (
    'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
    'Free',
    'free',
    'Free plan for individual hostel owners. Limited features and quotas.',
    true,
    true
)
ON CONFLICT (plan_slug) DO NOTHING;

-- TRIAL Plan (14-day trial for new owners)
INSERT INTO subscription_plans (plan_id, plan_name, plan_slug, description, is_default_plan, is_active)
VALUES (
    'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb',
    'Trial',
    'trial',
    '14-day trial period with full features. Converts to Free after trial ends.',
    false,
    true
)
ON CONFLICT (plan_slug) DO NOTHING;

-- BASIC Plan (paid tier)
INSERT INTO subscription_plans (plan_id, plan_name, plan_slug, description, is_default_plan, is_active)
VALUES (
    'cccccccc-cccc-cccc-cccc-cccccccccccc',
    'Basic',
    'basic',
    'Basic paid plan with essential features for growing hostels.',
    false,
    true
)
ON CONFLICT (plan_slug) DO NOTHING;

-- PROFESSIONAL Plan (paid tier)
INSERT INTO subscription_plans (plan_id, plan_name, plan_slug, description, is_default_plan, is_active)
VALUES (
    'dddddddd-dddd-dddd-dddd-dddddddddddd',
    'Professional',
    'professional',
    'Professional plan with advanced features and higher quotas.',
    false,
    true
)
ON CONFLICT (plan_slug) DO NOTHING;

-- ENTERPRISE Plan (premium tier)
INSERT INTO subscription_plans (plan_id, plan_name, plan_slug, description, is_default_plan, is_active)
VALUES (
    'eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee',
    'Enterprise',
    'enterprise',
    'Enterprise plan with unlimited features and premium support.',
    false,
    true
)
ON CONFLICT (plan_slug) DO NOTHING;

-- ============================================================
-- 2. Create Plan Versions with Pricing
-- ============================================================

-- FREE Plan Version 1 (no cost)
INSERT INTO subscription_plan_versions (
    version_id, plan_id, version_number, price_monthly, price_annually, 
    billing_cycle, trial_days, grace_period_days, is_current, is_locked
)
SELECT 
    'fa000000-0000-0000-0000-000000000001',
    p.plan_id,
    1,
    0.00,
    0.00,
    'MONTHLY',
    0,
    0,
    true,
    false
FROM subscription_plans p
WHERE p.plan_slug = 'free'
AND NOT EXISTS (
    SELECT 1 FROM subscription_plan_versions 
    WHERE plan_id = p.plan_id AND version_number = 1
);

-- TRIAL Plan Version 1 (14-day trial, then converts to free)
INSERT INTO subscription_plan_versions (
    version_id, plan_id, version_number, price_monthly, price_annually, 
    billing_cycle, trial_days, grace_period_days, is_current, is_locked
)
SELECT 
    'fb000000-0000-0000-0000-000000000001',
    p.plan_id,
    1,
    0.00,
    0.00,
    'MONTHLY',
    14,
    7,
    true,
    false
FROM subscription_plans p
WHERE p.plan_slug = 'trial'
AND NOT EXISTS (
    SELECT 1 FROM subscription_plan_versions 
    WHERE plan_id = p.plan_id AND version_number = 1
);

-- BASIC Plan Version 1 ($9.99/month)
INSERT INTO subscription_plan_versions (
    version_id, plan_id, version_number, price_monthly, price_annually, 
    billing_cycle, trial_days, grace_period_days, is_current, is_locked
)
SELECT 
    'fc000000-0000-0000-0000-000000000001',
    p.plan_id,
    1,
    9.99,
    99.99,
    'MONTHLY',
    0,
    7,
    true,
    false
FROM subscription_plans p
WHERE p.plan_slug = 'basic'
AND NOT EXISTS (
    SELECT 1 FROM subscription_plan_versions 
    WHERE plan_id = p.plan_id AND version_number = 1
);

-- PROFESSIONAL Plan Version 1 ($29.99/month)
INSERT INTO subscription_plan_versions (
    version_id, plan_id, version_number, price_monthly, price_annually, 
    billing_cycle, trial_days, grace_period_days, is_current, is_locked
)
SELECT 
    'fd000000-0000-0000-0000-000000000001',
    p.plan_id,
    1,
    29.99,
    299.99,
    'MONTHLY',
    0,
    7,
    true,
    false
FROM subscription_plans p
WHERE p.plan_slug = 'professional'
AND NOT EXISTS (
    SELECT 1 FROM subscription_plan_versions 
    WHERE plan_id = p.plan_id AND version_number = 1
);

-- ENTERPRISE Plan Version 1 (Custom pricing)
INSERT INTO subscription_plan_versions (
    version_id, plan_id, version_number, price_monthly, price_annually, 
    billing_cycle, trial_days, grace_period_days, is_current, is_locked
)
SELECT 
    'fe000000-0000-0000-0000-000000000001',
    p.plan_id,
    1,
    99.99,
    999.99,
    'MONTHLY',
    0,
    7,
    true,
    false
FROM subscription_plans p
WHERE p.plan_slug = 'enterprise'
AND NOT EXISTS (
    SELECT 1 FROM subscription_plan_versions 
    WHERE plan_id = p.plan_id AND version_number = 1
);

-- ============================================================
-- 3. Define Features for Each Plan
-- ============================================================

-- Helper: Get plan version IDs
WITH plan_versions AS (
    SELECT 
        p.plan_slug,
        pv.version_id
    FROM subscription_plans p
    JOIN subscription_plan_versions pv ON p.plan_id = pv.plan_id
    WHERE pv.is_current = true
)

-- FREE Plan Features
INSERT INTO plan_version_features (
    feature_id, version_id, feature_code, feature_name, limit_value, is_included, is_customizable
)
SELECT 
    gen_random_uuid(),
    pv.version_id,
    fc.code,
    fc.name,
    fc.free_limit,
    true,
    false
FROM plan_versions pv
JOIN (
    VALUES 
    ('HOSTELS', 'Hostels', 1),
    ('ROOMS', 'Rooms per Hostel', 5),
    ('FLOORS', 'Floors per Hostel', 2),
    ('TENANTS', 'Tenants', 10),
    ('USERS', 'Team Members', 2),
    ('API_CALLS_DAILY', 'Daily API Calls', 1000),
    ('STORAGE_GB', 'Storage (GB)', 1)
) AS fc(code, name, free_limit)
WHERE pv.plan_slug = 'free'
AND NOT EXISTS (
    SELECT 1 FROM plan_version_features 
    WHERE version_id = pv.version_id AND feature_code = fc.code
);

-- TRIAL Plan Features (same as Free but with trial period)
INSERT INTO plan_version_features (
    feature_id, version_id, feature_code, feature_name, limit_value, is_included, is_customizable
)
SELECT 
    gen_random_uuid(),
    pv.version_id,
    fc.code,
    fc.name,
    fc.trial_limit,
    true,
    false
FROM plan_versions pv
JOIN (
    VALUES 
    ('HOSTELS', 'Hostels', 1),
    ('ROOMS', 'Rooms per Hostel', 10),
    ('FLOORS', 'Floors per Hostel', 5),
    ('TENANTS', 'Tenants', 50),
    ('USERS', 'Team Members', 5),
    ('API_CALLS_DAILY', 'Daily API Calls', 5000),
    ('STORAGE_GB', 'Storage (GB)', 5)
) AS fc(code, name, trial_limit)
WHERE pv.plan_slug = 'trial'
AND NOT EXISTS (
    SELECT 1 FROM plan_version_features 
    WHERE version_id = pv.version_id AND feature_code = fc.code
);

-- BASIC Plan Features
INSERT INTO plan_version_features (
    feature_id, version_id, feature_code, feature_name, limit_value, is_included, is_customizable
)
SELECT 
    gen_random_uuid(),
    pv.version_id,
    fc.code,
    fc.name,
    fc.basic_limit,
    true,
    true
FROM plan_versions pv
JOIN (
    VALUES 
    ('HOSTELS', 'Hostels', 3),
    ('ROOMS', 'Rooms per Hostel', 20),
    ('FLOORS', 'Floors per Hostel', 10),
    ('TENANTS', 'Tenants', 100),
    ('USERS', 'Team Members', 10),
    ('API_CALLS_DAILY', 'Daily API Calls', 10000),
    ('STORAGE_GB', 'Storage (GB)', 10)
) AS fc(code, name, basic_limit)
WHERE pv.plan_slug = 'basic'
AND NOT EXISTS (
    SELECT 1 FROM plan_version_features 
    WHERE version_id = pv.version_id AND feature_code = fc.code
);

-- PROFESSIONAL Plan Features
INSERT INTO plan_version_features (
    feature_id, version_id, feature_code, feature_name, limit_value, is_included, is_customizable
)
SELECT 
    gen_random_uuid(),
    pv.version_id,
    fc.code,
    fc.name,
    fc.pro_limit,
    true,
    true
FROM plan_versions pv
JOIN (
    VALUES 
    ('HOSTELS', 'Hostels', 10),
    ('ROOMS', 'Rooms per Hostel', 50),
    ('FLOORS', 'Floors per Hostel', 20),
    ('TENANTS', 'Tenants', 500),
    ('USERS', 'Team Members', 25),
    ('API_CALLS_DAILY', 'Daily API Calls', 50000),
    ('STORAGE_GB', 'Storage (GB)', 50)
) AS fc(code, name, pro_limit)
WHERE pv.plan_slug = 'professional'
AND NOT EXISTS (
    SELECT 1 FROM plan_version_features 
    WHERE version_id = pv.version_id AND feature_code = fc.code
);

-- ENTERPRISE Plan Features (unlimited)
INSERT INTO plan_version_features (
    feature_id, version_id, feature_code, feature_name, limit_value, is_included, is_customizable
)
SELECT 
    gen_random_uuid(),
    pv.version_id,
    fc.code,
    fc.name,
    fc.enterprise_limit,
    true,
    true
FROM plan_versions pv
JOIN (
    VALUES 
    ('HOSTELS', 'Hostels', 0),
    ('ROOMS', 'Rooms per Hostel', 0),
    ('FLOORS', 'Floors per Hostel', 0),
    ('TENANTS', 'Tenants', 0),
    ('USERS', 'Team Members', 0),
    ('API_CALLS_DAILY', 'Daily API Calls', 0),
    ('STORAGE_GB', 'Storage (GB)', 0)
) AS fc(code, name, enterprise_limit)
WHERE pv.plan_slug = 'enterprise'
AND NOT EXISTS (
    SELECT 1 FROM plan_version_features 
    WHERE version_id = pv.version_id AND feature_code = fc.code
);

-- ============================================================
-- 4. Assign Existing Owners to Free Plan
-- ============================================================

-- Get the Free plan version
WITH free_plan_version AS (
    SELECT pv.version_id, pv.plan_id
    FROM subscription_plan_versions pv
    JOIN subscription_plans p ON pv.plan_id = p.plan_id
    WHERE p.plan_slug = 'free' AND pv.is_current = true
    LIMIT 1
)

-- Insert subscriptions for all existing owners without a subscription
INSERT INTO owner_subscriptions (
    owner_subscription_id, owner_id, version_id, status, is_active, price_paid, 
    billing_cycle, auto_renew, next_renewal_date, created_at, updated_at
)
SELECT 
    gen_random_uuid(),
    u.user_id,
    fpv.version_id,
    'ACTIVE',
    true,
    0.00,
    'MONTHLY',
    false,
    CURRENT_DATE + INTERVAL '1 month',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM users u
JOIN free_plan_version fpv ON 1=1
WHERE u.is_admin = false 
    AND u.is_active = true
    AND NOT EXISTS (
        SELECT 1 FROM owner_subscriptions os
        WHERE os.owner_id = u.user_id AND os.status = 'ACTIVE'
    )
ON CONFLICT DO NOTHING;

-- ============================================================
-- 5. Initialize Feature Usage Counters for New Subscriptions
-- ============================================================

-- Create usage counters for each owner's subscription
INSERT INTO owner_feature_usages (
    usage_id, owner_id, feature_code, used_value, created_at, updated_at
)
SELECT DISTINCT
    gen_random_uuid(),
    u.user_id,
    fc.feature_code,
    0,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM users u
JOIN owner_subscriptions os ON u.user_id = os.owner_id
JOIN owner_subscription_features osf ON os.owner_subscription_id = osf.owner_subscription_id
JOIN (
    VALUES 
    ('HOSTELS'),
    ('ROOMS'),
    ('FLOORS'),
    ('TENANTS'),
    ('USERS'),
    ('API_CALLS_DAILY'),
    ('STORAGE_GB')
) fc(feature_code) ON 1=1
WHERE u.is_admin = false
    AND u.is_active = true
    AND os.status = 'ACTIVE'
ON CONFLICT DO NOTHING;

-- ============================================================
-- 6. Log Migration Completion
-- ============================================================

-- Create audit trail entries for subscription initialization
INSERT INTO subscription_audit_trails (
    audit_id, owner_subscription_id, owner_id, transition_type, from_version_id, 
    to_version_id, from_price, to_price, prorated_amount, reason, actor, 
    created_at, updated_at
)
SELECT DISTINCT
    gen_random_uuid(),
    os.owner_subscription_id,
    os.owner_id,
    'CREATED',
    NULL,
    os.version_id,
    NULL,
    0.00,
    NULL,
    'Initial subscription assignment via migration V1_8',
    'SYSTEM',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM users u
JOIN owner_subscriptions os ON u.user_id = os.owner_id
WHERE u.is_admin = false
    AND u.is_active = true
    AND os.status = 'ACTIVE'
    AND NOT EXISTS (
        SELECT 1 FROM subscription_audit_trails sat
        WHERE sat.owner_subscription_id = os.owner_subscription_id
            AND sat.transition_type = 'CREATED'
            AND sat.reason LIKE '%V1_8%'
    )
ON CONFLICT DO NOTHING;
