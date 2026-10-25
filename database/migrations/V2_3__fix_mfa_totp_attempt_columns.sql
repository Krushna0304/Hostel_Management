ALTER TABLE public.mfa_totp_secrets
    ADD COLUMN IF NOT EXISTS enrollment_failed_attempts
        INTEGER NOT NULL DEFAULT 0;

ALTER TABLE public.mfa_totp_secrets
    ADD COLUMN IF NOT EXISTS verification_failed_attempts
        INTEGER NOT NULL DEFAULT 0;