CREATE TABLE IF NOT EXISTS security_audit_events (
    event_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NULL REFERENCES users(user_id) ON DELETE SET NULL,
    username VARCHAR(100),
    event_type VARCHAR(40) NOT NULL,
    success BOOLEAN NOT NULL,
    ip_address VARCHAR(45),
    user_agent VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_security_audit_created
    ON security_audit_events(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_security_audit_user_created
    ON security_audit_events(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_security_audit_success_created
    ON security_audit_events(success, created_at DESC);
