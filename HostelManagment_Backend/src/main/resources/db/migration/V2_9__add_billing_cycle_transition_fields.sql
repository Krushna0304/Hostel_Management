ALTER TABLE subscription_pending_transitions
    ADD COLUMN IF NOT EXISTS from_billing_cycle VARCHAR(20),
    ADD COLUMN IF NOT EXISTS to_billing_cycle VARCHAR(20);
