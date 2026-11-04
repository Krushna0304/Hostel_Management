-- The legacy constraint included status in its key, which retained a unique
-- (subscription, type, CANCELLED) tuple and prevented a later cancellation of
-- the same transition type. Keep history unrestricted and constrain only open
-- transitions.
ALTER TABLE subscription_pending_transitions
    DROP CONSTRAINT IF EXISTS uk_pending_transition_unique;

-- Existing installations can contain more than one open row from before the
-- filtered index was introduced. Preserve the most recent actionable row and
-- keep earlier rows as history so the index can be created safely.
WITH ranked_transitions AS (
    SELECT transition_id,
           ROW_NUMBER() OVER (
               PARTITION BY owner_subscription_id
               ORDER BY CASE WHEN status = 'PENDING_PAYMENT' THEN 0 ELSE 1 END,
                        created_at DESC,
                        transition_id DESC
           ) AS sequence_number
    FROM subscription_pending_transitions
    WHERE status IN ('PENDING', 'PENDING_PAYMENT')
)
UPDATE subscription_pending_transitions transition
SET status = 'SUPERSEDED',
    reason = COALESCE(reason || ' | ', '') || 'Superseded while replacing legacy pending-transition constraint'
FROM ranked_transitions ranked
WHERE transition.transition_id = ranked.transition_id
  AND ranked.sequence_number > 1;

CREATE UNIQUE INDEX IF NOT EXISTS uk_subscription_one_effective_transition
    ON subscription_pending_transitions(owner_subscription_id)
    WHERE status IN ('PENDING', 'PENDING_PAYMENT');
