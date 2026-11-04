ALTER TABLE subscription_pending_transitions
    ADD COLUMN IF NOT EXISTS charge_amount NUMERIC(19, 2);

ALTER TABLE subscription_pending_transitions
    DROP CONSTRAINT IF EXISTS uk_pending_transition_unique;

-- Existing data may contain independently-created scheduled rows. Retain the
-- newest payment-pending row (or newest scheduled row) and preserve older rows as history.
WITH ranked_transitions AS (
    SELECT transition_id,
           ROW_NUMBER() OVER (
               PARTITION BY owner_subscription_id
               ORDER BY CASE WHEN status = 'PENDING_PAYMENT' THEN 0 ELSE 1 END, created_at DESC, transition_id DESC
           ) AS sequence_number
    FROM subscription_pending_transitions
    WHERE status IN ('PENDING', 'PENDING_PAYMENT')
)
UPDATE subscription_pending_transitions transition
SET status = 'SUPERSEDED',
    reason = COALESCE(reason || ' | ', '') || 'Superseded while enforcing one effective pending transition'
FROM ranked_transitions ranked
WHERE transition.transition_id = ranked.transition_id
  AND ranked.sequence_number > 1;

-- PostgreSQL permits full transition history but guarantees one actionable row per subscription.
CREATE UNIQUE INDEX IF NOT EXISTS uk_subscription_one_effective_transition
    ON subscription_pending_transitions(owner_subscription_id)
    WHERE status IN ('PENDING', 'PENDING_PAYMENT');
