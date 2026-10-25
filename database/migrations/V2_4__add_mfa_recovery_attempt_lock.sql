ALTER TABLE public.mfa_totp_secrets
    ADD COLUMN IF NOT EXISTS recovery_failed_attempts INTEGER,
    ADD COLUMN IF NOT EXISTS recovery_locked_until TIMESTAMP;

UPDATE public.mfa_totp_secrets
SET recovery_failed_attempts = 0
WHERE recovery_failed_attempts IS NULL;

ALTER TABLE public.mfa_totp_secrets
    ALTER COLUMN recovery_failed_attempts SET DEFAULT 0,
    ALTER COLUMN recovery_failed_attempts SET NOT NULL;
