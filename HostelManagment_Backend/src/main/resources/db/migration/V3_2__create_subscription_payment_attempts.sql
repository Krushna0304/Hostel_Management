CREATE TABLE IF NOT EXISTS subscription_payment_attempts (
    attempt_id UUID PRIMARY KEY,
    subscription_payment_id UUID NOT NULL REFERENCES subscription_payments(payment_id),
    provider_payment_id VARCHAR(100),
    status VARCHAR(50) NOT NULL,
    failure_reason TEXT,
    source VARCHAR(20) NOT NULL,
    provider_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    occurred_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_subscription_payment_attempt_payment
    ON subscription_payment_attempts(subscription_payment_id, occurred_at);

CREATE INDEX IF NOT EXISTS idx_subscription_payment_attempt_provider_payment
    ON subscription_payment_attempts(provider_payment_id);

-- Earlier releases stored a gateway attempt failure on the order itself. Keep
-- that evidence as one historical attempt and reopen the order for a valid
-- Razorpay retry. A successful verification remains the only way to complete it.
INSERT INTO subscription_payment_attempts (
    attempt_id,
    subscription_payment_id,
    status,
    failure_reason,
    source,
    provider_confirmed,
    occurred_at,
    created_at
)
SELECT
    payment_id,
    payment_id,
    'FAILED',
    COALESCE(failure_reason, 'Payment was not completed'),
    'LEGACY',
    FALSE,
    COALESCE(failed_at, created_at),
    created_at
FROM subscription_payments
WHERE status = 'FAILED'
  AND payment_reference IS NULL
ON CONFLICT (attempt_id) DO NOTHING;

UPDATE subscription_payments
SET status = 'PENDING'
WHERE status = 'FAILED'
  AND payment_reference IS NULL;
