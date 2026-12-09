WITH normalized AS (
    SELECT template.template_id,
           COALESCE((
               SELECT json_agg(variable_name ORDER BY ordinality)::text
               FROM (
                   SELECT DISTINCT ON (match_value[1])
                          match_value[1] AS variable_name,
                          ordinality
                   FROM regexp_matches(template.body, '\{([a-zA-Z][a-zA-Z0-9_]*)\}', 'g')
                        WITH ORDINALITY AS matched(match_value, ordinality)
                   ORDER BY match_value[1], ordinality
               ) AS unique_variables
           ), '[]') AS allowed_variables
    FROM notification_templates template
)
UPDATE notification_templates
SET allowed_variables = normalized.allowed_variables
FROM normalized
WHERE notification_templates.template_id = normalized.template_id;
