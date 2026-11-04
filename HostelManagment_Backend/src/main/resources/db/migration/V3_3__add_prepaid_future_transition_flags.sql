ALTER TABLE subscription_pending_transitions
    ADD COLUMN IF NOT EXISTS is_confirmed BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE owner_subscriptions
    ADD COLUMN IF NOT EXISTS is_future_transition_exist BOOLEAN NOT NULL DEFAULT FALSE;
