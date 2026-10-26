-- Default data initialization for Hostel Management System
-- This file is automatically executed by Spring Boot on application startup

-- Insert default roles (using specific UUIDs for consistency)
INSERT INTO roles (role_id, name) VALUES 
('11111111-1111-1111-1111-111111111111', 'ADMIN'),
('22222222-2222-2222-2222-222222222222', 'OWNER'), 
('33333333-3333-3333-3333-333333333333', 'TENANT')
ON CONFLICT (name) DO NOTHING;

INSERT INTO users (
    user_id,
    display_name,
    username,
    password_hash,
    phone_number,
    role_id,
    is_active,
    is_admin,
    mfa_enabled,
    mfa_method,
    created_at
)
VALUES (
    gen_random_uuid(),
    'System Admin',
    'admin',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    '9871543210',
    (SELECT role_id FROM roles WHERE name = 'ADMIN' LIMIT 1),
    TRUE,
    TRUE,
    FALSE,
    NULL,
    CURRENT_TIMESTAMP
) on conflict (username) do nothing;




