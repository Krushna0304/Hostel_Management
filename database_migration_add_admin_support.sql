-- Migration: Add Admin Support to Users Table
-- Version: 1.0
-- Date: 2026-09-15
-- Description: Add is_admin column to support admin role

ALTER TABLE users ADD COLUMN IF NOT EXISTS is_admin BOOLEAN DEFAULT FALSE;

-- Create index for admin user queries
CREATE INDEX IF NOT EXISTS idx_users_is_admin ON users(is_admin);

-- Optional: Insert initial admin user (commented out, run manually if needed)
-- INSERT INTO users (user_id, display_name, username, password_hash, phone_number, role_id, is_admin, is_active, created_at)
-- VALUES (
--   'admin-user-uuid',
--   'Admin User',
--   'admin',
--   'hashed-password-here',  -- Use BCrypt hashed password
--   '0000000000',
--   (SELECT role_id FROM roles WHERE name = 'ADMIN'),
--   TRUE,
--   TRUE,
--   CURRENT_TIMESTAMP
-- );
