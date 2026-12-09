-- Notification-management foundation. Apply once to PostgreSQL before enabling the new admin module.
-- This is additive: legacy SMS, OTP, reminder and plan-expiry tables remain authoritative during migration.
CREATE TABLE IF NOT EXISTS notification_global_settings (
    settings_id INTEGER PRIMARY KEY CHECK (settings_id = 1),
    sms_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    whatsapp_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_by VARCHAR(100), updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT INTO notification_global_settings (settings_id) VALUES (1) ON CONFLICT (settings_id) DO NOTHING;

CREATE TABLE IF NOT EXISTS notification_type_channel_policies (
    policy_id UUID PRIMARY KEY, notification_type VARCHAR(100) NOT NULL, channel VARCHAR(20) NOT NULL,
    template_key VARCHAR(100),
    enabled BOOLEAN NOT NULL DEFAULT FALSE, delivery_mode VARCHAR(32) NOT NULL DEFAULT 'SINGLE_CHANNEL',
    priority INTEGER NOT NULL DEFAULT 1, max_attempts INTEGER NOT NULL DEFAULT 3,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notification_type_channel UNIQUE (notification_type, channel)
);
ALTER TABLE notification_type_channel_policies ADD COLUMN IF NOT EXISTS template_key VARCHAR(100);

CREATE TABLE IF NOT EXISTS event_master (
    event_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_name VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS notification_templates (
    template_id UUID PRIMARY KEY, template_key VARCHAR(100) NOT NULL, notification_type VARCHAR(100) NOT NULL,
    channel VARCHAR(20) NOT NULL, locale VARCHAR(16) NOT NULL DEFAULT 'en', version INTEGER NOT NULL,
    variable_type VARCHAR(16) NOT NULL DEFAULT 'NUMBER',
    approval_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', body TEXT NOT NULL, allowed_variables TEXT NOT NULL DEFAULT '[]',
    provider_template_id VARCHAR(150), dlt_entity_id VARCHAR(64), dlt_header_id VARCHAR(64),
    approved_by VARCHAR(100), approved_at TIMESTAMP, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notification_template_version UNIQUE (template_key, channel, version)
);
ALTER TABLE notification_templates ADD COLUMN IF NOT EXISTS variable_type VARCHAR(16) NOT NULL DEFAULT 'NUMBER';

UPDATE notification_type_channel_policies p
SET template_key = candidates.template_key
FROM (
    SELECT notification_type, channel, MIN(template_key) AS template_key
    FROM notification_templates
    GROUP BY notification_type, channel
    HAVING COUNT(DISTINCT template_key) = 1
) candidates
WHERE p.notification_type = candidates.notification_type
  AND p.channel = candidates.channel
  AND p.template_key IS NULL;

CREATE TABLE IF NOT EXISTS notification_outbox (
    outbox_id UUID PRIMARY KEY, idempotency_key VARCHAR(160) NOT NULL UNIQUE, notification_type VARCHAR(100) NOT NULL,
    channel VARCHAR(20) NOT NULL, recipient_phone VARCHAR(32) NOT NULL, template_id UUID NOT NULL REFERENCES notification_templates(template_id),
    variables_json TEXT NOT NULL DEFAULT '{}', status VARCHAR(20) NOT NULL DEFAULT 'PENDING', attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 3, next_attempt_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error VARCHAR(1000), provider_reference VARCHAR(160), submitted_at TIMESTAMP, delivered_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
ALTER TABLE notification_outbox ADD COLUMN IF NOT EXISTS provider_reference VARCHAR(160);
ALTER TABLE notification_outbox ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP;
ALTER TABLE notification_outbox ADD COLUMN IF NOT EXISTS delivered_at TIMESTAMP;
CREATE INDEX IF NOT EXISTS idx_notification_outbox_ready ON notification_outbox(status, next_attempt_at);
CREATE INDEX IF NOT EXISTS idx_notification_outbox_provider_reference ON notification_outbox(provider_reference);

INSERT INTO event_master
    (event_id, event_name, created_at, created_by, updated_at, updated_by, is_active)
SELECT gen_random_uuid(), event_name, CURRENT_TIMESTAMP, 'SYSTEM', CURRENT_TIMESTAMP, 'SYSTEM', TRUE
FROM (
    SELECT DISTINCT UPPER(TRIM(notification_type)) AS event_name
    FROM notification_type_channel_policies
    WHERE notification_type IS NOT NULL AND TRIM(notification_type) <> ''
    UNION
    SELECT DISTINCT UPPER(TRIM(notification_type)) AS event_name
    FROM notification_templates
    WHERE notification_type IS NOT NULL AND TRIM(notification_type) <> ''
) existing_events
WHERE event_name NOT IN ('MSG91_IMPORTED', 'TEMPLATE_TEST')
ON CONFLICT (event_name) DO NOTHING;

-- Configure the two managed event types through the admin screen after this migration.
-- Template variables must exactly match the placeholders used in body and are sent
-- to MSG91 in placeholder order as VAR1, VAR2, and so on.
