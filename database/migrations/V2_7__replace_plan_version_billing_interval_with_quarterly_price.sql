-- A version exposes billing choices through configured prices. Owner subscriptions
-- retain their billing_cycle because it records the choice made at checkout.
ALTER TABLE subscription_plan_versions
    ADD COLUMN IF NOT EXISTS price_quarterly NUMERIC(19, 2);

ALTER TABLE subscription_plan_versions
    DROP COLUMN IF EXISTS billing_cycle;
