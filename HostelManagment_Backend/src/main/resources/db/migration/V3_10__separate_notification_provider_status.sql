-- approval_status is the application routing state.
-- provider_status is the raw, provider-specific status.

UPDATE notification_templates
SET provider_status = NULL,
    provider_status_reason = NULL
WHERE channel <> 'WHATSAPP';

UPDATE notification_templates
SET provider_status = 'PENDING'
WHERE channel = 'WHATSAPP'
  AND approval_status = 'PENDING_APPROVAL'
  AND (provider_status IS NULL OR BTRIM(provider_status) = '');

UPDATE notification_templates
SET approval_status = 'APPROVED',
    approved_by = COALESCE(approved_by, 'MSG91')
WHERE channel = 'WHATSAPP'
  AND UPPER(BTRIM(provider_status)) IN ('APPROVED', 'ACTIVE', 'LIVE');

UPDATE notification_templates
SET approval_status = 'REJECTED',
    approved_by = NULL,
    approved_at = NULL
WHERE channel = 'WHATSAPP'
  AND (
      UPPER(BTRIM(provider_status)) LIKE '%REJECT%'
      OR UPPER(BTRIM(provider_status)) LIKE '%FAILED%'
      OR UPPER(BTRIM(provider_status)) LIKE '%DISABLED%'
  );

UPDATE notification_templates
SET approval_status = 'NOT_PRESENT',
    approved_by = NULL,
    approved_at = NULL
WHERE channel = 'WHATSAPP'
  AND (
      UPPER(BTRIM(provider_status)) LIKE '%NOT_PRESENT%'
      OR UPPER(BTRIM(provider_status)) LIKE '%NOT FOUND%'
      OR UPPER(BTRIM(provider_status)) LIKE '%NOT_FOUND%'
      OR UPPER(BTRIM(provider_status)) LIKE '%DOES NOT EXIST%'
  );
