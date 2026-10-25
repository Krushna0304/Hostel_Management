ALTER TABLE mfa_totp_secrets
    ADD COLUMN IF NOT EXISTS enrollment_failed_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS enrollment_locked_until TIMESTAMP;
