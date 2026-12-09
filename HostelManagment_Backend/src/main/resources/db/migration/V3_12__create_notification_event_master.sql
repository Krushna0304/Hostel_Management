CREATE TABLE IF NOT EXISTS event_master (
    event_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_event_master_event_name UNIQUE (event_name)
);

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
