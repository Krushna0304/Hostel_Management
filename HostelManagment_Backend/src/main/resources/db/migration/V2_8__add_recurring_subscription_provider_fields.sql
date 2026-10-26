ALTER TABLE owner_subscriptions
    ADD COLUMN IF NOT EXISTS provider_subscription_id VARCHAR(100),
    ADD COLUMN IF NOT EXISTS provider_subscription_status VARCHAR(50);

CREATE UNIQUE INDEX IF NOT EXISTS uk_owner_subscriptions_provider_subscription
    ON owner_subscriptions(provider_subscription_id)
    WHERE provider_subscription_id IS NOT NULL;

ALTER TABLE subscription_plan_versions
    ADD COLUMN IF NOT EXISTS razorpay_monthly_plan_id VARCHAR(100),
    ADD COLUMN IF NOT EXISTS razorpay_quarterly_plan_id VARCHAR(100),
    ADD COLUMN IF NOT EXISTS razorpay_annual_plan_id VARCHAR(100);
