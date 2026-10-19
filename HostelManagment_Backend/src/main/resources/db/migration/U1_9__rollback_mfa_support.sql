-- Rollback script for V1_9__add_mfa_support.sql
-- WARNING: This will delete all MFA configuration and audit data

-- Drop indexes
DROP INDEX IF EXISTS idx_mfa_audit_events_user_id_created;
DROP INDEX IF EXISTS idx_mfa_otp_challenges_user_id_expiry;
DROP INDEX IF EXISTS idx_mfa_recovery_codes_user_id;

-- Drop tables (foreign keys will be dropped automatically)
DROP TABLE IF EXISTS mfa_audit_events;
DROP TABLE IF EXISTS mfa_otp_challenges;
DROP TABLE IF EXISTS mfa_recovery_codes;
DROP TABLE IF EXISTS mfa_totp_secrets;

-- Remove columns from users table
ALTER TABLE users DROP COLUMN IF EXISTS mfa_method;
ALTER TABLE users DROP COLUMN IF EXISTS mfa_enabled;
