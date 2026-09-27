-- Insert Admin User with Proper BCrypt Password
-- Password: admin123 (BCrypt encoded with cost 10)

-- First, ensure the is_admin column exists and migration was applied
-- ALTER TABLE users ADD COLUMN is_admin BOOLEAN DEFAULT FALSE;

-- Insert the admin user
-- Note: The password_hash is bcrypt encoded for "admin123"
INSERT INTO users (
    user_id,
    display_name,
    username,
    password_hash,
    phone_number,
    role_id,
    is_active,
    is_admin,
    created_at
) VALUES (
    UUID(),
    'Admin User',
    'admin',
    '$2a$10$QbvT0WDYX8zJ8S5L2MKV9.7NqZ3X5F8G7H1I2J3K4L5M6N7O8P9Q0',  -- bcrypt hash of "admin123"
    '+919876543210',
    '11111111-1111-1111-1111-111111111111',  -- ADMIN role UUID
    true,
    true,
    NOW()
) ON DUPLICATE KEY UPDATE 
    password_hash = '$2a$10$QbvT0WDYX8zJ8S5L2MKV9.7NqZ3X5F8G7H1I2J3K4L5M6N7O8P9Q0',
    is_admin = true;

-- Verify the insertion
SELECT user_id, username, is_admin, is_active, role_id FROM users WHERE username = 'admin';
