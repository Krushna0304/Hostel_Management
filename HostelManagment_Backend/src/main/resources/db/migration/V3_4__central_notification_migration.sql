CREATE TABLE IF NOT EXISTS notification_global_settings (
    settings_id INTEGER PRIMARY KEY CHECK (settings_id = 1),
    sms_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    whatsapp_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    default_delivery_mode VARCHAR(32) NOT NULL DEFAULT 'SINGLE_CHANNEL',
    email_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_by VARCHAR(100),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO notification_global_settings (settings_id)
VALUES (1)
ON CONFLICT (settings_id) DO NOTHING;

ALTER TABLE notification_global_settings
    ADD COLUMN IF NOT EXISTS email_enabled BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE notification_global_settings SET email_enabled = FALSE WHERE email_enabled IS NULL;

ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS provider_category VARCHAR(32);
ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS footer_text VARCHAR(200);
ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS button_url_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS header_text VARCHAR(200);
ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS header_example VARCHAR(500);
ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS buttons_json TEXT;
ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS provider_status VARCHAR(32);
ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS provider_status_reason VARCHAR(500);

CREATE TABLE IF NOT EXISTS notification_type_channel_policies (
    policy_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_type VARCHAR(100) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    delivery_mode VARCHAR(32) NOT NULL DEFAULT 'SINGLE_CHANNEL',
    priority INTEGER NOT NULL DEFAULT 1,
    max_attempts INTEGER NOT NULL DEFAULT 3,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notification_type_channel UNIQUE (notification_type, channel)
);

CREATE TABLE IF NOT EXISTS notification_templates (
    template_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    template_key VARCHAR(100) NOT NULL,
    notification_type VARCHAR(100) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    locale VARCHAR(16) NOT NULL DEFAULT 'en',
    version INTEGER NOT NULL,
    approval_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    body TEXT NOT NULL,
    allowed_variables TEXT NOT NULL DEFAULT '[]',
    provider_template_id VARCHAR(150),
    dlt_entity_id VARCHAR(64),
    dlt_header_id VARCHAR(64),
    provider_category VARCHAR(32),
    footer_text VARCHAR(200),
    button_url_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    approved_by VARCHAR(100),
    approved_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notification_template_version UNIQUE (template_key, channel, version)
);

CREATE TABLE IF NOT EXISTS notification_outbox (
    outbox_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    idempotency_key VARCHAR(160) NOT NULL UNIQUE,
    notification_type VARCHAR(100) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    recipient_phone VARCHAR(32) NOT NULL,
    template_id UUID NOT NULL REFERENCES notification_templates(template_id),
    variables_json TEXT NOT NULL DEFAULT '{}',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 3,
    next_attempt_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error VARCHAR(1000),
    provider_reference VARCHAR(160),
    submitted_at TIMESTAMP,
    delivered_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notification_outbox_ready
    ON notification_outbox(status, next_attempt_at);
CREATE INDEX IF NOT EXISTS idx_notification_outbox_provider_reference
    ON notification_outbox(provider_reference);

INSERT INTO notification_templates
(template_key, notification_type, channel, locale, version, approval_status, body, allowed_variables)
VALUES
('LEGACY_SMS_V1', 'LEGACY_SMS', 'SMS', 'en', 1, 'DRAFT',
 '{message}', '["message"]'),
('AGREEMENT_CREATED_SMS_V1', 'AGREEMENT_CREATED', 'SMS', 'en', 1, 'DRAFT',
 'Dear {tenantName}, your agreement for {hostelRoom} has been created. Activate it here: {activationUrl}',
 '["tenantName","hostelRoom","activationUrl"]'),
('OTHER_CHARGE_CREATED_SMS_V1', 'OTHER_CHARGE_CREATED', 'SMS', 'en', 1, 'DRAFT',
 'Dear {tenantName}, a charge of Rs {amount} for {chargeName} has been added to your account.',
 '["tenantName","chargeName","amount"]'),
('MFA_SMS_OTP_V1', 'MFA_SMS_OTP', 'SMS', 'en', 1, 'DRAFT',
 'Your GetKrunity verification code is {otp}. Valid for {expiryMinutes} minutes.',
 '["otp","expiryMinutes"]'),
('CASH_PAYMENT_SMS_OTP_V1', 'CASH_PAYMENT_SMS_OTP', 'SMS', 'en', 1, 'DRAFT',
 'Your cash payment verification OTP is {otp}. Valid for {expiryMinutes} minutes.',
 '["otp","expiryMinutes"]'),
('LEGACY_EMAIL_V1', 'LEGACY_EMAIL', 'EMAIL', 'en', 1, 'DRAFT',
 '{subject}\n\n{body}', '["subject","body"]'),
('AGREEMENT_CREATED_EMAIL_V1', 'AGREEMENT_CREATED', 'EMAIL', 'en', 1, 'DRAFT',
 'Dear {tenantName}, your agreement for {hostelRoom} has been created. Activate it here: {activationUrl}',
 '["tenantName","hostelRoom","activationUrl"]')
ON CONFLICT (template_key, channel, version) DO NOTHING;

INSERT INTO notification_type_channel_policies
(notification_type, channel, enabled, delivery_mode, priority, max_attempts)
SELECT event_type, 'SMS', FALSE, 'SINGLE_CHANNEL', priority, 3
FROM (VALUES
    ('LEGACY_SMS', 3),
    ('AGREEMENT_CREATED', 3),
    ('OTHER_CHARGE_CREATED', 3),
    ('MFA_SMS_OTP', 1),
    ('CASH_PAYMENT_SMS_OTP', 1),
    ('PLAN_EXPIRY_REMINDER', 3),
    ('SETTLEMENT_WINDOW_OPEN', 3),
    ('URGENT_ACTION_REQUIRED', 1),
    ('FINAL_NOTICE', 1),
    ('SETTLEMENT_TRANSACTION_CREATED', 2),
    ('SETTLEMENT_APPROVED', 2),
    ('SETTLEMENT_COMPLETED', 4),
    ('EARLY_SETTLEMENT_REQUESTED', 3),
    ('EXTENSION_REQUEST_CREATED', 3),
    ('EXTENSION_REQUEST_APPROVED', 3),
    ('EXTENSION_REQUEST_REJECTED', 3),
    ('EXTENSION_PAYMENT_COMPLETED', 4),
    ('EXTENSION_PAYMENT_REMINDER', 2),
    ('EXTENSION_REQUEST_EXPIRED', 2),
    ('RENT_REMINDER_BEFORE_DUE_DATE', 3),
    ('RENT_REMINDER_ON_DUE_DATE', 3),
    ('RENT_REMINDER_AFTER_DUE_DATE', 2)
) AS events(event_type, priority)
ON CONFLICT (notification_type, channel) DO NOTHING;

INSERT INTO notification_type_channel_policies
(notification_type, channel, enabled, delivery_mode, priority, max_attempts)
VALUES
('LEGACY_EMAIL', 'EMAIL', FALSE, 'SINGLE_CHANNEL', 3, 3),
('AGREEMENT_CREATED', 'EMAIL', FALSE, 'SINGLE_CHANNEL', 3, 3)
ON CONFLICT (notification_type, channel) DO NOTHING;
