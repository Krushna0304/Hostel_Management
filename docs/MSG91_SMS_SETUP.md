# MSG91 SMS Setup

The backend now sends its existing SMS through the MSG91 Flow API. Existing OTP verification remains in GetKrunity; MSG91 is used only to deliver the message.

## Required MSG91 configuration

1. Complete MSG91 SMS sender-ID, DLT entity/header and transactional-template registration.
2. Create and approve the Flow template used by the application. Its template ID is `MSG91_SMS_TEMPLATE_ID`.
3. For managed agreement/other-charge notifications, create approved Flow templates with exactly `VAR1`, `VAR2`, and `VAR3`, in the same order configured in the admin template body. The application does not submit arbitrary message text for these events.
4. Set deployment secrets; do not put the auth key in frontend code or committed files:

```properties
MSG91_SMS_ENABLED=true
MSG91_AUTH_KEY=<secret>
MSG91_SMS_TEMPLATE_ID=<approved-flow-template-id>
MSG91_SMS_MESSAGE_VARIABLE=VAR1
```

The transport calls `POST https://control.msg91.com/api/v5/flow` with an `authkey` header, the approved template ID, `VAR1` through `VAR3`, and international mobile numbers such as `919876543210`.

## Important production constraint

MSG91/DLT rejects content that does not match the approved template. Before enabling production delivery, register and approve the four managed templates below. Do not enable the provider until the configured Flow template and its variable layout have been approved.

| Event | Channel | Variables, in order |
|---|---|---|
| `AGREEMENT_CREATED` | SMS / WhatsApp | `tenantName`, `hostelRoom`, `activationUrl` |
| `OTHER_CHARGE_CREATED` | SMS / WhatsApp | `tenantName`, `chargeName`, `amount` |

For WhatsApp, configure an integrated MSG91 WhatsApp number and create an approved WhatsApp template with the same three body variables. Store the WhatsApp template name in the admin template's provider-template field and its language in `locale` (for example `en`).

The new Notification Management module is the intended destination for per-notification-type template mappings. It currently defaults to disabled, so enabling MSG91 transport alone does not activate the future managed outbox flow.
