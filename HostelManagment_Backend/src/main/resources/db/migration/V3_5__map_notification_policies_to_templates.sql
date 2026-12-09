ALTER TABLE notification_type_channel_policies
    ADD COLUMN IF NOT EXISTS template_key VARCHAR(100);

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
