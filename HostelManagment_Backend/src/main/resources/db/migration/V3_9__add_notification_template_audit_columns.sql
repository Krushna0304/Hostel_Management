ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS created_by VARCHAR(100),
    ADD COLUMN IF NOT EXISTS updated_by VARCHAR(100);

UPDATE notification_templates
SET created_by = 'SYSTEM'
WHERE created_by IS NULL;

UPDATE notification_templates
SET updated_by = COALESCE(updated_by, 'SYSTEM');

ALTER TABLE notification_templates
    ALTER COLUMN created_by SET DEFAULT 'SYSTEM',
    ALTER COLUMN created_by SET NOT NULL,
    ALTER COLUMN updated_by SET DEFAULT 'SYSTEM',
    ALTER COLUMN updated_by SET NOT NULL;

ALTER TABLE notification_templates
    ADD COLUMN IF NOT EXISTS body_examples_json TEXT;

ALTER TABLE notification_templates
    DROP COLUMN IF EXISTS button_url_enabled;

UPDATE notification_templates
SET approved_by = 'MSG91'
WHERE approval_status = 'APPROVED'
  AND channel = 'WHATSAPP';
