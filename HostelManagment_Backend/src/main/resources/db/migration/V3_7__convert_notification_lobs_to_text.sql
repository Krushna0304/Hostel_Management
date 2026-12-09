-- Hibernate @Lob maps PostgreSQL String values to OID Large Objects.
-- Convert legacy OID columns to inline text without unlinking or deleting the
-- referenced large objects; an object may be shared by another column.
DO $migration$
DECLARE
    body_type TEXT;
    allowed_variables_type TEXT;
    variables_json_type TEXT;
BEGIN
    SELECT data_type INTO body_type
    FROM information_schema.columns
    WHERE table_schema = current_schema()
      AND table_name = 'notification_templates'
      AND column_name = 'body';

    SELECT data_type INTO allowed_variables_type
    FROM information_schema.columns
    WHERE table_schema = current_schema()
      AND table_name = 'notification_templates'
      AND column_name = 'allowed_variables';

    SELECT data_type INTO variables_json_type
    FROM information_schema.columns
    WHERE table_schema = current_schema()
      AND table_name = 'notification_outbox'
      AND column_name = 'variables_json';

    IF body_type IS NULL OR allowed_variables_type IS NULL OR variables_json_type IS NULL THEN
        RAISE EXCEPTION 'Notification text columns are missing; apply the notification foundation migration first';
    END IF;

    IF body_type = 'oid' THEN
        ALTER TABLE notification_templates
            ALTER COLUMN body TYPE TEXT
            USING convert_from(lo_get(body::oid), 'UTF8');
    ELSIF body_type NOT IN ('text', 'character varying', 'character') THEN
        RAISE EXCEPTION 'Unsupported notification_templates.body type: %', body_type;
    END IF;

    IF allowed_variables_type = 'oid' THEN
        ALTER TABLE notification_templates
            ALTER COLUMN allowed_variables TYPE TEXT
            USING convert_from(lo_get(allowed_variables::oid), 'UTF8');
    ELSIF allowed_variables_type NOT IN ('text', 'character varying', 'character') THEN
        RAISE EXCEPTION 'Unsupported notification_templates.allowed_variables type: %', allowed_variables_type;
    END IF;

    IF variables_json_type = 'oid' THEN
        ALTER TABLE notification_outbox
            ALTER COLUMN variables_json TYPE TEXT
            USING convert_from(lo_get(variables_json::oid), 'UTF8');
    ELSIF variables_json_type NOT IN ('text', 'character varying', 'character') THEN
        RAISE EXCEPTION 'Unsupported notification_outbox.variables_json type: %', variables_json_type;
    END IF;
END
$migration$;
