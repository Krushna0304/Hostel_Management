CREATE TABLE IF NOT EXISTS cash_payment_intents (
    intent_id UUID PRIMARY KEY,
    payer_id UUID NOT NULL,
    payee_id UUID NOT NULL,
    payment_method VARCHAR(40) NOT NULL,
    expected_amount NUMERIC(19, 2) NOT NULL CHECK (expected_amount > 0),
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(20) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    confirmed_at TIMESTAMP WITH TIME ZONE,
    posted_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS cash_payment_allocations (
    allocation_id UUID PRIMARY KEY,
    intent_id UUID NOT NULL REFERENCES cash_payment_intents(intent_id),
    subject_type VARCHAR(40) NOT NULL,
    subject_id UUID NOT NULL,
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    CONSTRAINT uk_cash_payment_allocation UNIQUE (intent_id, subject_type, subject_id)
);

ALTER TABLE cash_payment_otps
    ADD COLUMN IF NOT EXISTS payment_intent_id UUID;

CREATE INDEX IF NOT EXISTS idx_cash_payment_allocations_intent_id
    ON cash_payment_allocations(intent_id);
