-- Plan-version billing availability is represented by configured prices.
-- Owner subscriptions retain billing_cycle because it records the selected term.
ALTER TABLE subscription_plan_versions
    ADD COLUMN IF NOT EXISTS price_quarterly NUMERIC(19, 2);

ALTER TABLE subscription_plan_versions
    DROP COLUMN IF EXISTS billing_cycle;
