package com.krunity.HostelManagment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krunity.HostelManagment.dto.OutboxSummary;
import com.krunity.HostelManagment.enums.*;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;

/** Administration and durable enqueue boundary for SMS/WhatsApp notifications. */
@Service
public class NotificationManagementService {
    private static final String MSG91_ACTOR = "MSG91";
    private static final String SYSTEM_ACTOR = "SYSTEM";
    private static final Pattern VARIABLE = Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9_]*)}");
    private static final Pattern NUMBERED_PROVIDER_VARIABLE = Pattern.compile(
            "\\{\\{\\{\\s*(\\d+)\\s*}}}|\\{\\{\\s*(\\d+)\\s*}}");
    private static final Pattern SINGLE_BRACE_NUMBER = Pattern.compile("(?<!\\{)\\{\\s*\\d+\\s*}(?!})");
    private static final Pattern NAMED_PROVIDER_VARIABLE = Pattern.compile(
            "\\{\\{\\s*[a-zA-Z][a-zA-Z0-9_]*\\s*}}|(?<!\\{)\\{[a-zA-Z][a-zA-Z0-9_]*}(?!})");
    public static final String AGREEMENT_CREATED = "AGREEMENT_CREATED";
    public static final String OTHER_CHARGE_CREATED = "OTHER_CHARGE_CREATED";
    public static final String LEGACY_SMS = "LEGACY_SMS";
    public static final String MFA_SMS_OTP = "MFA_SMS_OTP";
    public static final String CASH_PAYMENT_SMS_OTP = "CASH_PAYMENT_SMS_OTP";
    public static final String LEGACY_EMAIL = "LEGACY_EMAIL";
    private final NotificationGlobalSettingsRepository settingsRepository;
    private final NotificationTypeChannelPolicyRepository policyRepository;
    private final NotificationTemplateRepository templateRepository;
    private final NotificationOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final Msg91NotificationProvider msg91NotificationProvider;

    public NotificationManagementService(NotificationGlobalSettingsRepository settingsRepository,
                                         NotificationTypeChannelPolicyRepository policyRepository,
                                         NotificationTemplateRepository templateRepository,
                                         NotificationOutboxRepository outboxRepository,
                                         ObjectMapper objectMapper,
                                         Msg91NotificationProvider msg91NotificationProvider) {
        this.settingsRepository = settingsRepository;
        this.policyRepository = policyRepository;
        this.templateRepository = templateRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.msg91NotificationProvider = msg91NotificationProvider;
    }

    public OutboxSummary getSummary() {
        return new OutboxSummary(
                outboxRepository.countByStatus(NotificationOutboxStatus.PENDING),
                outboxRepository.countByStatus(NotificationOutboxStatus.PROCESSING),
                outboxRepository.countByStatus(NotificationOutboxStatus.SUBMITTED),
                outboxRepository.countByStatus(NotificationOutboxStatus.DELIVERED),
                outboxRepository.countByStatus(NotificationOutboxStatus.FAILED));
    }

    @Transactional
    public NotificationGlobalSettings getSettings() {
        return settingsRepository.findById(1).orElseGet(() -> settingsRepository.save(NotificationGlobalSettings.builder().build()));
    }

    @Transactional
    public NotificationGlobalSettings updateSettings(boolean smsEnabled, boolean whatsappEnabled, boolean emailEnabled,
                                                       String actor) {
        NotificationGlobalSettings settings = getSettings();
        settings.setSmsEnabled(smsEnabled);
        settings.setWhatsappEnabled(whatsappEnabled);
        settings.setEmailEnabled(emailEnabled);
        settings.setUpdatedBy(actor);
        return settingsRepository.save(settings);
    }

    public List<NotificationTypeChannelPolicy> policies() { return policyRepository.findAll(); }

    @Transactional
    public NotificationTypeChannelPolicy upsertPolicy(String notificationType, NotificationChannel channel,
                                                        boolean enabled, NotificationDeliveryMode mode,
                                                        int priority, int maxAttempts) {
        return upsertPolicy(notificationType, channel, enabled, mode, priority, maxAttempts, null);
    }

    @Transactional
    public NotificationTypeChannelPolicy upsertPolicy(String notificationType, NotificationChannel channel,
                                                        boolean enabled, NotificationDeliveryMode mode,
                                                        int priority, int maxAttempts, String templateKey) {
        if (notificationType == null || notificationType.isBlank()) throw new IllegalArgumentException("notificationType is required");
        if (priority < 1 || maxAttempts < 1 || maxAttempts > 10) throw new IllegalArgumentException("priority and maxAttempts must be valid positive values");
        String normalizedType = notificationType.trim().toUpperCase(Locale.ROOT);
        String normalizedTemplateKey = templateKey == null || templateKey.isBlank() ? null : templateKey.trim();
        if (enabled && normalizedTemplateKey == null) {
            throw new IllegalArgumentException("An enabled policy requires a template key");
        }
        if (normalizedTemplateKey != null && !templateRepository.existsByTemplateKeyAndNotificationTypeAndChannel(
                normalizedTemplateKey, normalizedType, channel)) {
            throw new IllegalArgumentException("Template key must belong to the selected event and channel");
        }
        NotificationTypeChannelPolicy policy = policyRepository.findByNotificationTypeAndChannel(normalizedType, channel)
                .orElseGet(NotificationTypeChannelPolicy::new);
        policy.setNotificationType(normalizedType); policy.setChannel(channel); policy.setEnabled(enabled);
        policy.setDeliveryMode(mode); policy.setPriority(priority); policy.setMaxAttempts(maxAttempts);
        policy.setTemplateKey(normalizedTemplateKey);
        NotificationTypeChannelPolicy saved = policyRepository.save(policy);
        List<NotificationTypeChannelPolicy> eventPolicies =
                policyRepository.findByNotificationType(normalizedType);
        for (NotificationTypeChannelPolicy eventPolicy : eventPolicies) {
            eventPolicy.setDeliveryMode(mode);
        }
        if (!eventPolicies.isEmpty()) {
            policyRepository.saveAll(eventPolicies);
        }
        return saved;
    }

    public List<NotificationTemplate> templates() {

    List<NotificationTemplate> templates = templateRepository.findAll();
        return templates;
    }

    public Map<String, Boolean> whatsappProviderStatus() {
        return Map.of("configured", msg91NotificationProvider.isWhatsappTemplateCreationConfigured());
    }

    @Transactional
    public NotificationTemplate syncWhatsappTemplateStatus(UUID templateId) {
        NotificationTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new NoSuchElementException("Notification template not found"));
        if (template.getChannel() != NotificationChannel.WHATSAPP) {
            throw new IllegalArgumentException("Template is not a WhatsApp template");
        }
        String rawStatus = msg91NotificationProvider.getWhatsappTemplateProviderStatus(template);
        applyWhatsappProviderStatus(template, rawStatus);
        template.setUpdatedBy(MSG91_ACTOR);
        return templateRepository.save(template);
    }

    @Transactional
    public NotificationTemplate assignImportedWhatsappTemplateEvent(UUID templateId, String notificationType, String actor) {
        NotificationTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new NoSuchElementException("Notification template not found"));
        if (template.getChannel() != NotificationChannel.WHATSAPP
                || !"MSG91_IMPORTED".equals(template.getNotificationType())) {
            throw new IllegalArgumentException("Only unmapped MSG91 WhatsApp templates can be assigned to an event");
        }
        if (notificationType == null || notificationType.isBlank()
                || "MSG91_IMPORTED".equalsIgnoreCase(notificationType.trim())) {
            throw new IllegalArgumentException("A business notification event is required");
        }
        if (outboxRepository.existsByTemplate_TemplateId(templateId)) {
            throw new IllegalStateException("A template referenced by notification history cannot be remapped");
        }
        template.setNotificationType(notificationType.trim().toUpperCase(Locale.ROOT));
        template.setUpdatedBy(normalizeActor(actor));
        return templateRepository.save(template);
    }

    @Transactional
    public int syncWhatsappTemplateStatuses(List<UUID> templateIds) {
        int synchronizedCount = 0;
        for (UUID templateId : templateIds) {
            try {
                syncWhatsappTemplateStatus(templateId);
                synchronizedCount++;
            } catch (Exception exception) {
                templateRepository.findById(templateId).ifPresent(template -> {
                    template.setProviderStatusReason(exception.getMessage());
                    template.setUpdatedBy(MSG91_ACTOR);
                    templateRepository.save(template);
                });
            }
        }
        return synchronizedCount;
    }

    @Transactional
    public WhatsappProviderSyncResult syncWhatsappTemplatesFromProvider() {
        List<Msg91NotificationProvider.ProviderWhatsappTemplate> providerTemplates =
                msg91NotificationProvider.getWhatsappTemplatesFromProvider();
        List<NotificationTemplate> localTemplates = templateRepository.findAll().stream()
                .filter(template -> template.getChannel() == NotificationChannel.WHATSAPP)
                .collect(Collectors.toCollection(ArrayList::new));
        Set<String> providerIdentities = new HashSet<>();
        int imported = 0;
        int updated = 0;
        int skippedMissingBody = 0;

        for (Msg91NotificationProvider.ProviderWhatsappTemplate providerTemplate : providerTemplates) {
            String identity = templateIdentity(providerTemplate.name(), providerTemplate.locale());
            providerIdentities.add(identity);
            List<NotificationTemplate> matches = localTemplates.stream()
                    .filter(template -> identity.equals(templateIdentity(
                            template.getProviderTemplateId(), template.getLocale())))
                    .toList();
            if (!matches.isEmpty()) {
                matches.forEach(template -> {
                    applyWhatsappProviderStatus(template, providerTemplate.status());
                    template.setUpdatedBy(MSG91_ACTOR);
                });
                templateRepository.saveAll(matches);
                updated++;
                continue;
            }

            Msg91NotificationProvider.ProviderWhatsappTemplate importSource = providerTemplate;
            if (providerTemplate.body().isBlank()) {
                importSource = msg91NotificationProvider.getWhatsappTemplateFromProvider(
                        providerTemplate.name(), providerTemplate.locale());
            }
            if (importSource == null || importSource.body().isBlank()) {
                skippedMissingBody++;
                continue;
            }

            NotificationTemplate importedTemplate = importedTemplate(importSource, localTemplates);
            String providerStatus = importSource.status().isBlank()
                    ? providerTemplate.status()
                    : importSource.status();
            applyWhatsappProviderStatus(importedTemplate, providerStatus);
            localTemplates.add(templateRepository.save(importedTemplate));
            imported++;
        }

        int markedNotPresent = 0;
        for (NotificationTemplate template : localTemplates) {
            if (!providerIdentities.contains(templateIdentity(
                    template.getProviderTemplateId(), template.getLocale()))) {
                applyWhatsappProviderStatus(template, "NOT_PRESENT");
                template.setUpdatedBy(MSG91_ACTOR);
                templateRepository.save(template);
                markedNotPresent++;
            }
        }
        return new WhatsappProviderSyncResult(
                providerTemplates.size(), imported, updated, markedNotPresent, skippedMissingBody);
    }

    private NotificationTemplate importedTemplate(
            Msg91NotificationProvider.ProviderWhatsappTemplate providerTemplate,
            List<NotificationTemplate> existingTemplates) {
        if (providerTemplate.name().length() > 150
                || providerTemplate.locale().length() > 16
                || (providerTemplate.category() != null && providerTemplate.category().length() > 32)
                || (providerTemplate.headerText() != null && providerTemplate.headerText().length() > 200)
                || (providerTemplate.headerExample() != null && providerTemplate.headerExample().length() > 500)
                || (providerTemplate.footerText() != null && providerTemplate.footerText().length() > 200)) {
            throw new IllegalStateException(
                    "MSG91 template " + providerTemplate.name() + " exceeds notification template field limits");
        }
        String templateKey = importedTemplateKey(providerTemplate, existingTemplates);
        String normalizedBody = normalizeProviderPlaceholders(providerTemplate.body());
        return NotificationTemplate.builder()
                .templateKey(templateKey)
                .notificationType("MSG91_IMPORTED")
                .channel(NotificationChannel.WHATSAPP)
                .variableType(inferVariableType(providerTemplate.variables()))
                .locale(providerTemplate.locale())
                .version(1)
                .approvalStatus(NotificationTemplateApprovalStatus.PENDING_APPROVAL)
                .body(normalizedBody)
                .allowedVariables(serializeVariables(extractVariables(normalizedBody)))
                .createdBy(MSG91_ACTOR)
                .updatedBy(MSG91_ACTOR)
                .providerTemplateId(providerTemplate.name())
                .providerCategory(providerTemplate.category())
                .headerText(providerTemplate.headerText())
                .headerExample(providerTemplate.headerExample())
                .footerText(providerTemplate.footerText())
                .bodyExamplesJson(providerTemplate.bodyExamplesJson())
                .buttonsJson(providerTemplate.buttonsJson())
                .build();
    }

    private NotificationVariableType inferVariableType(List<String> variables) {
        return variables != null && !variables.isEmpty()
                && variables.stream().allMatch(name -> name.matches("var\\d+"))
                ? NotificationVariableType.NUMBER
                : NotificationVariableType.NAME;
    }

    private String importedTemplateKey(
            Msg91NotificationProvider.ProviderWhatsappTemplate providerTemplate,
            List<NotificationTemplate> existingTemplates) {
        String identity = templateIdentity(providerTemplate.name(), providerTemplate.locale());
        String readableKey = ("MSG91_" + providerTemplate.name() + "_" + providerTemplate.locale())
                .replaceAll("[^A-Za-z0-9_-]", "_");
        String hash = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8))
                .toString().substring(0, 8);
        String key = readableKey.length() <= 100
                ? readableKey
                : readableKey.substring(0, 91) + "_" + hash;
        int suffix = 2;
        while (isTemplateKeyUsed(existingTemplates, key)) {
            String suffixText = "_" + suffix++;
            key = readableKey.substring(0, Math.min(readableKey.length(), 100 - suffixText.length()))
                    + suffixText;
        }
        return key;
    }

    private boolean isTemplateKeyUsed(List<NotificationTemplate> templates, String templateKey) {
        return templates.stream().anyMatch(template -> templateKey.equals(template.getTemplateKey()));
    }

    private String templateIdentity(String providerName, String locale) {
        return (providerName == null ? "" : providerName.trim().toLowerCase(Locale.ROOT))
                + "|" + (locale == null ? "" : locale.trim().toLowerCase(Locale.ROOT));
    }

    @Scheduled(cron = "${app.notifications.template-sync-cron:0 0 * * * *}")
    @Transactional
    public void syncPendingWhatsappTemplateStatuses() {
        templateRepository.findAll().stream()
                .filter(template -> template.getChannel() == NotificationChannel.WHATSAPP)
                .filter(template -> template.getApprovalStatus() == NotificationTemplateApprovalStatus.PENDING_APPROVAL)
                .forEach(template -> {
                    try {
                        String rawStatus = msg91NotificationProvider.getWhatsappTemplateProviderStatus(template);
                        applyWhatsappProviderStatus(template, rawStatus);
                        template.setUpdatedBy(MSG91_ACTOR);
                        templateRepository.save(template);
                    } catch (Exception exception) {
                        template.setProviderStatusReason(exception.getMessage());
                        template.setUpdatedBy(MSG91_ACTOR);
                        templateRepository.save(template);
                    }
                });
    }

    private void applyWhatsappProviderStatus(NotificationTemplate template, String rawStatus) {
        String normalized = rawStatus == null ? "" : rawStatus.trim().toUpperCase(Locale.ROOT);
        template.setProviderStatus(normalized.isBlank() ? "UNKNOWN" : normalized);
        if (normalized.contains("APPROVED") || normalized.equals("ACTIVE") || normalized.equals("LIVE")) {
            template.setApprovalStatus(NotificationTemplateApprovalStatus.APPROVED);
            template.setApprovedBy(MSG91_ACTOR);
            template.setApprovedAt(LocalDateTime.now());
            template.setProviderStatusReason(null);
        } else if (normalized.contains("REJECT") || normalized.contains("FAILED") || normalized.contains("DISABLED")) {
            template.setApprovalStatus(NotificationTemplateApprovalStatus.REJECTED);
            template.setApprovedBy(null);
            template.setApprovedAt(null);
            template.setProviderStatusReason(rawStatus);
        } else if (normalized.contains("NOT_PRESENT") || normalized.contains("NOT FOUND") || normalized.contains("NOT_FOUND") || normalized.contains("DOES NOT EXIST")) {
            template.setApprovalStatus(NotificationTemplateApprovalStatus.NOT_PRESENT);
            template.setApprovedBy(null);
            template.setApprovedAt(null);
            template.setProviderStatusReason("Template is not present on MSG91");
        } else {
            template.setApprovalStatus(NotificationTemplateApprovalStatus.PENDING_APPROVAL);
            template.setApprovedBy(null);
            template.setApprovedAt(null);
            template.setProviderStatusReason(null);
        }
    }

    @Transactional
    public boolean recordWhatsappTemplateStatus(String providerTemplateName, String rawStatus, String reason) {
        if (providerTemplateName == null || providerTemplateName.isBlank()) return false;
        Optional<NotificationTemplate> match = templateRepository
                .findFirstByProviderTemplateIdAndChannelOrderByVersionDesc(
                        providerTemplateName, NotificationChannel.WHATSAPP);
        return match.map(template -> {
            applyWhatsappProviderStatus(template, rawStatus);
            if (template.getApprovalStatus() == NotificationTemplateApprovalStatus.REJECTED
                    && reason != null && !reason.isBlank()) {
                template.setProviderStatusReason(reason);
            }
            template.setUpdatedBy(MSG91_ACTOR);
            templateRepository.save(template);
            return true;
        }).orElse(false);
    }

    @Transactional
    public NotificationTemplate saveTemplate(NotificationTemplate candidate, String actor) {
        if (candidate.getTemplateId() != null)
            throw new IllegalArgumentException("Template versions are immutable; create a new version instead");
        if (candidate.getNotificationType() == null || candidate.getNotificationType().isBlank()
                || candidate.getChannel() == null || candidate.getLocale() == null || candidate.getLocale().isBlank()
                || candidate.getProviderTemplateId() == null || candidate.getProviderTemplateId().isBlank()) {
            throw new IllegalArgumentException("notificationType, channel, locale, and provider template name are required");
        }
        candidate.setNotificationType(candidate.getNotificationType().trim().toUpperCase(Locale.ROOT));
        candidate.setTemplateKey(generatedTemplateKey(candidate));
        candidate.setVersion(templateRepository
                .findFirstByTemplateKeyAndChannelOrderByVersionDesc(candidate.getTemplateKey(), candidate.getChannel())
                .map(current -> current.getVersion() + 1)
                .orElse(1));
        return persistTemplate(candidate, actor);
    }

    private void validateVariableType(NotificationTemplate candidate) {
        if (candidate.getChannel() != NotificationChannel.WHATSAPP) return;
        Matcher numberedMatcher = NUMBERED_PROVIDER_VARIABLE.matcher(candidate.getBody());
        LinkedHashSet<Integer> numberedVariables = new LinkedHashSet<>();
        while (numberedMatcher.find()) {
            String number = numberedMatcher.group(1) != null ? numberedMatcher.group(1) : numberedMatcher.group(2);
            int index = Integer.parseInt(number);
            if (!numberedVariables.contains(index) && index != numberedVariables.size() + 1) {
                throw new IllegalArgumentException("Numbered placeholders must start at {{1}} and appear in order without gaps");
            }
            numberedVariables.add(index);
        }
        boolean hasNumbered = !numberedVariables.isEmpty();
        boolean hasNamed = NAMED_PROVIDER_VARIABLE.matcher(candidate.getBody()).find();
        if (SINGLE_BRACE_NUMBER.matcher(candidate.getBody()).find()) {
            throw new IllegalArgumentException("Numeric placeholders must use MSG91 format such as {{1}}");
        }
        if (candidate.getVariableType() == NotificationVariableType.NUMBER && hasNamed) {
            throw new IllegalArgumentException("Number variable type requires numbered placeholders such as {{1}}");
        }
        if (candidate.getVariableType() == NotificationVariableType.NAME && hasNumbered) {
            throw new IllegalArgumentException("Name variable type requires named placeholders such as {{tenantName}}");
        }
    }

    private String normalizeProviderPlaceholders(String body) {
        return body.replaceAll("\\{\\{\\{\\s*(\\d+)\\s*}}}", "{var$1}")
                .replaceAll("\\{\\{\\s*(\\d+)\\s*}}", "{var$1}")
                .replaceAll("\\{\\{\\s*([a-zA-Z][a-zA-Z0-9_]*)\\s*}}", "{$1}");
    }

    private NotificationTemplate persistTemplate(NotificationTemplate candidate, String actor) {
        if (candidate.getBody() == null || candidate.getBody().isBlank())
            throw new IllegalArgumentException("body is required");
        String normalizedActor = normalizeActor(actor);
        candidate.setCreatedBy(normalizedActor);
        candidate.setUpdatedBy(normalizedActor);
        if (candidate.getVariableType() == null) {
            candidate.setVariableType(NotificationVariableType.NUMBER);
        }
        validateVariableType(candidate);
        candidate.setBody(normalizeProviderPlaceholders(candidate.getBody()));
        if (candidate.getHeaderText() == null || candidate.getHeaderText().isBlank()) {
            candidate.setHeaderText(null);
            candidate.setHeaderExample(null);
        } else {
            candidate.setHeaderText(normalizeProviderPlaceholders(candidate.getHeaderText().trim()));
            candidate.setHeaderExample(candidate.getHeaderExample() == null
                    ? null
                    : candidate.getHeaderExample().trim());
            if (candidate.getHeaderExample() != null && candidate.getHeaderExample().isBlank()) {
                candidate.setHeaderExample(null);
            }
            if (extractVariables(candidate.getHeaderText()).size() > 0
                    && (candidate.getHeaderExample() == null || candidate.getHeaderExample().isBlank())) {
                throw new IllegalArgumentException("headerExample is required when the header contains variables");
            }
        }
        candidate.setAllowedVariables(serializeVariables(
                extractTemplateVariables(candidate.getBody(), candidate.getHeaderText(),
                        candidate.getButtonsJson())));
        if (candidate.getChannel() == NotificationChannel.WHATSAPP) {
            candidate.setProviderStatus("PENDING");
            candidate.setProviderStatusReason(null);
        } else {
            candidate.setProviderStatus(null);
            candidate.setProviderStatusReason(null);
        }
        if (candidate.getApprovalStatus() == NotificationTemplateApprovalStatus.APPROVED &&
                (candidate.getProviderTemplateId() == null || candidate.getProviderTemplateId().isBlank()))
            throw new IllegalArgumentException("An approved template requires a provider template ID");
        if (candidate.getApprovalStatus() == NotificationTemplateApprovalStatus.APPROVED) {
            if (candidate.getChannel() == NotificationChannel.WHATSAPP) {
                candidate.setApprovedBy(null);
            } else {
                candidate.setApprovedBy(normalizedActor);
            }
            candidate.setApprovedAt(LocalDateTime.now());
        }
        NotificationTemplate saved = templateRepository.save(candidate);
        if (candidate.getChannel() == NotificationChannel.WHATSAPP) {
            ProviderSubmission submission = msg91NotificationProvider.createWhatsappTemplate(saved);
            saved.setApprovalStatus(NotificationTemplateApprovalStatus.PENDING_APPROVAL);
            saved.setApprovedBy(null);
            saved.setApprovedAt(null);
            saved.setUpdatedBy(MSG91_ACTOR);
            templateRepository.save(saved);
        }
        return saved;
    }

    private String generatedTemplateKey(NotificationTemplate template) {
        String identity = template.getNotificationType() + "|"
                + template.getChannel().name() + "|"
                + template.getLocale().trim().toLowerCase(Locale.ROOT) + "|"
                + template.getProviderTemplateId().trim().toLowerCase(Locale.ROOT);
        String readableKey = identity.replace('|', '_')
                .replaceAll("[^A-Za-z0-9_-]", "_")
                .replaceAll("_+", "_")
                .replaceAll("^_|_$", "");
        String hash = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8))
                .toString().substring(0, 8);
        return readableKey.substring(0, Math.min(readableKey.length(), 91)) + "_" + hash;
    }

    /** A content change never overwrites a version that may be referenced by outbox history. */
    @Transactional
    public NotificationTemplate createNextVersion(UUID templateId, NotificationTemplate candidate, String actor) {
        NotificationTemplate current = templateRepository.findById(templateId)
                .orElseThrow(() -> new NoSuchElementException("Notification template not found"));
        candidate.setTemplateId(null);
        candidate.setTemplateKey(current.getTemplateKey());
        candidate.setNotificationType(current.getNotificationType());
        candidate.setChannel(current.getChannel());
        if (candidate.getVariableType() == null) {
            candidate.setVariableType(current.getVariableType());
        }
        candidate.setLocale(current.getLocale());
        candidate.setVersion(templateRepository
                .findFirstByTemplateKeyAndChannelOrderByVersionDesc(current.getTemplateKey(), current.getChannel())
                .map(latest -> latest.getVersion() + 1)
                .orElse(current.getVersion() + 1));
        candidate.setApprovalStatus(NotificationTemplateApprovalStatus.DRAFT);
        candidate.setApprovedBy(null);
        candidate.setApprovedAt(null);
        return persistTemplate(candidate, actor);
    }

    /** Idempotently records work. It does not perform external I/O in the caller transaction. */
    @Transactional
    public NotificationOutbox enqueue(String notificationType, NotificationChannel channel, String phone,
                                       Map<String, String> variables, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) throw new IllegalArgumentException("idempotencyKey is required");
        Optional<NotificationOutbox> duplicate = outboxRepository.findByIdempotencyKey(idempotencyKey);
        if (duplicate.isPresent()) return duplicate.get();
        NotificationGlobalSettings settings = getSettings();
        if ((channel == NotificationChannel.SMS && !settings.isSmsEnabled())
                || (channel == NotificationChannel.WHATSAPP && !settings.isWhatsappEnabled())
                || (channel == NotificationChannel.EMAIL && !settings.isEmailEnabled()))
            throw new IllegalStateException(channel + " notifications are globally disabled");
        NotificationTypeChannelPolicy policy = policyRepository.findByNotificationTypeAndChannel(notificationType, channel)
                .filter(NotificationTypeChannelPolicy::isEnabled)
                .orElseThrow(() -> new IllegalStateException("No enabled policy for " + notificationType + " / " + channel));
        String templateKey = policy.getTemplateKey();
        if (templateKey == null || templateKey.isBlank()) {
            throw new IllegalStateException("No template key is mapped to " + notificationType + " / " + channel);
        }
        NotificationTemplate template = templateRepository
                .findFirstByTemplateKeyAndNotificationTypeAndChannelAndApprovalStatusOrderByVersionDesc(
                        templateKey, notificationType, channel, NotificationTemplateApprovalStatus.APPROVED)
                .orElseThrow(() -> new IllegalStateException(
                        "No approved template for " + notificationType + " / " + channel + " / " + templateKey));
        if (phone == null || phone.isBlank()) throw new IllegalArgumentException("recipient phone is required");
        validateVariables(template, variables == null ? Map.of() : variables);
        try {
            return outboxRepository.save(NotificationOutbox.builder().idempotencyKey(idempotencyKey).notificationType(notificationType)
                    .channel(channel).recipientPhone(phone).template(template).variablesJson(objectMapper.writeValueAsString(variables == null ? Map.of() : variables))
                    .maxAttempts(policy.getMaxAttempts()).build());
        } catch (JsonProcessingException e) { throw new IllegalArgumentException("Variables cannot be serialized", e); }
    }

    /** Enqueues every globally and per-type enabled channel independently. */
    @Transactional
    public List<NotificationOutbox> enqueueEnabledChannels(String notificationType, String phone,
                                                             Map<String, String> variables, String idempotencyPrefix) {
        List<NotificationOutbox> queued = new ArrayList<>();
        NotificationGlobalSettings settings = getSettings();
        List<NotificationTypeChannelPolicy> enabledPolicies =
                policyRepository.findByNotificationTypeOrderByPriorityAsc(notificationType).stream()
                        .filter(NotificationTypeChannelPolicy::isEnabled)
                        .filter(policy -> channelGloballyEnabled(settings, policy.getChannel()))
                        .toList();
        if (enabledPolicies.isEmpty()) return queued;

        NotificationDeliveryMode deliveryMode = resolveDeliveryMode(notificationType, enabledPolicies);
        List<NotificationTypeChannelPolicy> selectedPolicies = switch (deliveryMode) {
            case BOTH -> enabledPolicies;
            case PRIMARY_WITH_FALLBACK, SINGLE_CHANNEL ->
                    enabledPolicies.isEmpty() ? List.of() : List.of(enabledPolicies.get(0));
        };

        for (NotificationTypeChannelPolicy policy : selectedPolicies) {
            NotificationChannel channel = policy.getChannel();
            boolean globallyEnabled = channel == NotificationChannel.SMS
                    ? settings.isSmsEnabled()
                    : channel == NotificationChannel.WHATSAPP
                        ? settings.isWhatsappEnabled()
                        : settings.isEmailEnabled();
            if (!globallyEnabled) continue;
            try {
                queued.add(enqueue(notificationType, channel, phone, variables, idempotencyPrefix + ":" + channel));
            } catch (IllegalStateException e) {
                // A missing/unapproved template must not roll back the successful business record.
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Notification skipped for {} / {}: {}", notificationType, channel, e.getMessage());
            }
        }
        return queued;
    }

    private boolean channelGloballyEnabled(NotificationGlobalSettings settings, NotificationChannel channel) {
        return switch (channel) {
            case SMS -> settings.isSmsEnabled();
            case WHATSAPP -> settings.isWhatsappEnabled();
            case EMAIL -> settings.isEmailEnabled();
        };
    }

    private NotificationDeliveryMode resolveDeliveryMode(
            String notificationType,
            List<NotificationTypeChannelPolicy> enabledPolicies) {
        if (enabledPolicies.isEmpty()) return NotificationDeliveryMode.SINGLE_CHANNEL;
        NotificationDeliveryMode configuredMode = enabledPolicies.get(0).getDeliveryMode();
        for (NotificationTypeChannelPolicy policy : enabledPolicies) {
            if (policy.getDeliveryMode() != configuredMode) {
                throw new IllegalStateException(
                        "Delivery mode is inconsistent for notification event " + notificationType);
            }
        }
        return configuredMode;
    }

    @Transactional
    public NotificationOutbox enqueuePrimaryWithFallback(
            NotificationOutbox failedOutbox) {
        if (failedOutbox == null
                || failedOutbox.getAttemptCount() < failedOutbox.getMaxAttempts()) {
            return null;
        }
        NotificationGlobalSettings settings = getSettings();
        List<NotificationTypeChannelPolicy> enabledPolicies =
                policyRepository.findByNotificationTypeOrderByPriorityAsc(
                                failedOutbox.getNotificationType())
                        .stream()
                        .filter(NotificationTypeChannelPolicy::isEnabled)
                        .filter(policy -> channelGloballyEnabled(settings, policy.getChannel()))
                        .toList();
        if (enabledPolicies.isEmpty()) return null;

        NotificationDeliveryMode mode = resolveDeliveryMode(
                failedOutbox.getNotificationType(), enabledPolicies);
        if (mode != NotificationDeliveryMode.PRIMARY_WITH_FALLBACK) return null;

        int failedIndex = -1;
        for (int i = 0; i < enabledPolicies.size(); i++) {
            if (enabledPolicies.get(i).getChannel() == failedOutbox.getChannel()) {
                failedIndex = i;
                break;
            }
        }
        if (failedIndex < 0 || failedIndex + 1 >= enabledPolicies.size()) return null;

        NotificationTypeChannelPolicy fallback = enabledPolicies.get(failedIndex + 1);
        Map<String, String> variables;
        try {
            variables = objectMapper.readValue(
                    failedOutbox.getVariablesJson(),
                    new TypeReference<Map<String, String>>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Stored notification variables are invalid", exception);
        }
        String fallbackKey = "fallback:" + failedOutbox.getIdempotencyKey()
                + ":" + fallback.getChannel();
        try {
            return enqueue(
                    failedOutbox.getNotificationType(),
                    fallback.getChannel(),
                    failedOutbox.getRecipientPhone(),
                    variables,
                    fallbackKey);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(getClass());
            logger.warn("Fallback skipped for {} / {}: {}",
                    failedOutbox.getNotificationType(), fallback.getChannel(),
                    exception.getMessage());
            return null;
        }
    }

    @Transactional
    public NotificationOutbox enqueueLegacySms(String phone, String message, String idempotencyKey) {
        return enqueueEnabledChannels(LEGACY_SMS, phone,
                Map.of("message", message == null ? "" : message),
                idempotencyKey).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Legacy SMS notification is not enabled or has no approved template"));
    }

    @Transactional
    public NotificationOutbox enqueueLegacyEmail(String email, String subject, String body, String idempotencyKey) {
        return enqueue(LEGACY_EMAIL, NotificationChannel.EMAIL, email,
                Map.of("subject", subject == null ? "" : subject, "body", body == null ? "" : body),
                idempotencyKey);
    }

    public List<String> orderedValues(NotificationTemplate template, String variablesJson) {
        try {
            Map<String, String> variables = objectMapper.readValue(variablesJson, new TypeReference<Map<String, String>>() {});
            List<String> names = orderedTemplateVariableNames(
                    template.getBody(), template.getHeaderText(), template.getButtonsJson());
            return names.stream().map(name -> variables.get(name)).collect(Collectors.toList());
        } catch (JsonProcessingException e) { throw new IllegalArgumentException("Stored notification variables are invalid", e); }
    }

    @Transactional
    public UUID enqueueTemplateTest(UUID templateId, String recipientPhone, Map<String, String> variables) {
        NotificationTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new NoSuchElementException("Notification template not found"));
        if (template.getChannel() != NotificationChannel.WHATSAPP) {
            throw new IllegalArgumentException("Only WhatsApp templates can be tested");
        }
        if (template.getApprovalStatus() != NotificationTemplateApprovalStatus.APPROVED) {
            throw new IllegalStateException("Only provider-approved templates can be tested");
        }
        if (!msg91NotificationProvider.isWhatsappTemplateCreationConfigured()) {
            throw new IllegalStateException("MSG91 WhatsApp is not configured");
        }
        String normalizedPhone = recipientPhone == null ? "" : recipientPhone.replaceAll("\\D", "");
        if (normalizedPhone.startsWith("0")) normalizedPhone = normalizedPhone.substring(1);
        if (normalizedPhone.length() == 10) normalizedPhone = "91" + normalizedPhone;
        if (normalizedPhone.length() < 11 || normalizedPhone.length() > 15) {
            throw new IllegalArgumentException("Enter a valid recipient number with country code");
        }

        Map<String, String> safeVariables = variables == null ? Map.of() : variables;
        validateVariables(template, safeVariables);
        if (safeVariables.values().stream().anyMatch(value -> value == null || value.isBlank())) {
            throw new IllegalArgumentException("Every template variable requires a value");
        }
        try {
            NotificationOutbox testRequest = outboxRepository.save(NotificationOutbox.builder()
                    .idempotencyKey("template-test:" + UUID.randomUUID())
                    .notificationType("TEMPLATE_TEST")
                    .channel(NotificationChannel.WHATSAPP)
                    .recipientPhone(normalizedPhone)
                    .template(template)
                    .variablesJson(objectMapper.writeValueAsString(safeVariables))
                    .maxAttempts(1)
                    .build());
            return testRequest.getOutboxId();
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Template variables cannot be serialized", exception);
        }
    }

    public TemplateTestStatus templateTestStatus(UUID testId) {
        NotificationOutbox testRequest = outboxRepository.findById(testId)
                .filter(outbox -> outbox.getIdempotencyKey() != null
                        && outbox.getIdempotencyKey().startsWith("template-test:")
                        && outbox.getChannel() == NotificationChannel.WHATSAPP)
                .orElseThrow(() -> new NoSuchElementException("Template test was not found"));
        return new TemplateTestStatus(testRequest.getStatus().name(), testRequest.getLastError());
    }

    /** Records the provider's terminal result. This endpoint must only be reachable by a verified webhook. */
    @Transactional
    public boolean recordDelivery(String providerReference, boolean delivered, String failureReason) {
        if (providerReference == null || providerReference.isBlank()) return false;
        return outboxRepository.findByProviderReference(providerReference).map(outbox -> {
            outbox.setStatus(delivered ? NotificationOutboxStatus.DELIVERED : NotificationOutboxStatus.FAILED);
            outbox.setDeliveredAt(delivered ? LocalDateTime.now() : null);
            outbox.setLastError(delivered ? null : failureReason);
            if (!delivered && outbox.getAttemptCount() < outbox.getMaxAttempts())
                outbox.setNextAttemptAt(LocalDateTime.now().plusMinutes(Math.min(30, outbox.getAttemptCount() * 5L)));
            outboxRepository.save(outbox);
            return true;
        }).orElse(false);
    }

    private Set<String> parseVariables(String source) {
        try { return new HashSet<>(objectMapper.readValue(source == null || source.isBlank() ? "[]" : source, new TypeReference<List<String>>() {})); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("allowedVariables must be a JSON string array", e); }
    }
    private String normalizeActor(String actor) {
        if (actor == null || actor.isBlank()) return SYSTEM_ACTOR;
        return actor.trim();
    }
    private String serializeVariables(Set<String> variables) {
        try {
            return objectMapper.writeValueAsString(new ArrayList<>(variables));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to serialize template variables", e);
        }
    }
    private Set<String> extractVariables(String body) {
        Set<String> names = new LinkedHashSet<>();
        if (body == null || body.isBlank()) return names;
        Matcher matcher = VARIABLE.matcher(body);
        while (matcher.find()) names.add(matcher.group(1)); return names;
    }
    private Set<String> extractTemplateVariables(String body, String headerText, String buttonsJson) {
        Set<String> names = extractVariables(body);
        names.addAll(extractVariables(headerText));
        if (buttonsJson != null && !buttonsJson.isBlank()) {
            try {
                List<Map<String, Object>> buttons = objectMapper.readValue(
                        buttonsJson,
                        objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
                for (Map<String, Object> button : buttons) {
                    Object url = button.get("url");
                    if (url instanceof String) names.addAll(extractVariables((String) url));
                }
            } catch (JsonProcessingException exception) {
                throw new IllegalArgumentException("buttonsJson must be valid JSON", exception);
            }
        }
        return names;
    }
    private List<String> orderedVariableNames(String body) {
        List<String> names = new ArrayList<>();
        if (body == null || body.isBlank()) return names;
        Matcher matcher = VARIABLE.matcher(body);
        while (matcher.find()) names.add(matcher.group(1)); return names;
    }
    private List<String> orderedTemplateVariableNames(String body, String headerText, String buttonsJson) {
        List<String> names = orderedVariableNames(headerText);
        for (String name : orderedVariableNames(body)) {
            if (!names.contains(name)) names.add(name);
        }
        if (buttonsJson != null && !buttonsJson.isBlank()) {
            try {
                List<Map<String, Object>> buttons = objectMapper.readValue(
                        buttonsJson,
                        objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
                for (Map<String, Object> button : buttons) {
                    Object url = button.get("url");
                    if (url instanceof String) {
                        for (String name : orderedVariableNames((String) url)) {
                            if (!names.contains(name)) names.add(name);
                        }
                    }
                }
            } catch (JsonProcessingException exception) {
                throw new IllegalArgumentException("buttonsJson must be valid JSON", exception);
            }
        }
        return names;
    }
    private void validateVariables(NotificationTemplate template, Map<String, String> variables) {
        Set<String> used = extractTemplateVariables(
                template.getBody(), template.getHeaderText(), template.getButtonsJson());
        Set<String> declared = parseVariables(template.getAllowedVariables());
        if (!declared.equals(used)) {
            throw new IllegalStateException("Template allowedVariables is inconsistent with template body");
        }
        if (!variables.keySet().equals(used)) {
            throw new IllegalArgumentException("Template variables must exactly match the placeholders used in the body");
        }
    }

    public record WhatsappProviderSyncResult(
            int providerTemplates,
            int imported,
            int updated,
            int markedNotPresent,
            int skippedMissingBody) { }

    public record TemplateTestStatus(String status, String failureReason) { }
}
