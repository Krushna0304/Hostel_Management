ALTER TABLE public.mfa_totp_secrets
    ADD COLUMN IF NOT EXISTS disable_failed_attempts INTEGER,
    ADD COLUMN IF NOT EXISTS disable_locked_until TIMESTAMP;

UPDATE public.mfa_totp_secrets
SET disable_failed_attempts = 0
WHERE disable_failed_attempts IS NULL;

ALTER TABLE public.mfa_totp_secrets
    ALTER COLUMN disable_failed_attempts SET DEFAULT 0,
    ALTER COLUMN disable_failed_attempts SET NOT NULL;
