package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.config.Msg91Config;
import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.enums.NotificationVariableType;
import com.krunity.HostelManagment.model.NotificationTemplate;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.net.URI;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sends only provider-approved templates. It never submits arbitrary SMS text. */
@Service
public class Msg91NotificationProvider implements NotificationProvider {
    private static final Pattern URL_VARIABLE = Pattern.compile(
            "\\{\\{\\{?\\s*[a-zA-Z0-9_]+\\s*}}}?");
    private final Msg91Config config;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public Msg91NotificationProvider(Msg91Config config, RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this.config = config;
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean supports(NotificationChannel channel) {
        return channel == NotificationChannel.SMS || channel == NotificationChannel.WHATSAPP;
    }

    public boolean isWhatsappTemplateCreationConfigured() {
        return config.isWhatsappConfigured();
    }

    public List<ProviderWhatsappTemplate> getWhatsappTemplatesFromProvider() {
        if (!config.isWhatsappConfigured()) {
            throw new IllegalStateException("MSG91 WhatsApp is not configured");
        }

        List<ProviderWhatsappTemplate> templates = new ArrayList<>();
        int pageNumber = 1;
        int pageSize = 100;
        while (pageNumber <= 1000) {
            JsonNode root = fetchTemplatePage("", "", pageNumber, pageSize);
            JsonNode data = templatePayload(root);
            List<ProviderTemplateRecord> records = new ArrayList<>();
            collectProviderTemplates(data, records);
            if (records.isEmpty()) {
                if (data.isEmpty() || hasEmptyTemplateCollection(root)) {
                    break;
                }
                throw new IllegalStateException("Unable to find template records in MSG91 response");
            }

            for (ProviderTemplateRecord record : records) {
                templates.add(toProviderWhatsappTemplate(record.node(), record.inheritedCategory()));
            }
            if (records.size() < pageSize) {
                break;
            }
            pageNumber++;
        }
        if (pageNumber > 1000) {
            throw new IllegalStateException("MSG91 template list exceeded the maximum supported page count");
        }
        return templates.stream()
                .collect(java.util.stream.Collectors.toMap(
                        template -> template.name().toLowerCase(Locale.ROOT) + "|" + template.locale().toLowerCase(Locale.ROOT),
                        template -> template,
                        (first, ignored) -> first,
                        java.util.LinkedHashMap::new))
                .values()
                .stream()
                .toList();
    }

    public ProviderWhatsappTemplate getWhatsappTemplateFromProvider(String templateName, String locale) {
        if (!config.isWhatsappConfigured()) {
            throw new IllegalStateException("MSG91 WhatsApp is not configured");
        }
        JsonNode root = fetchTemplatePage(templateName, locale, 1, 100);
        JsonNode data = templatePayload(root);
        List<ProviderTemplateRecord> records = new ArrayList<>();
        collectProviderTemplates(data, records);
        return records.stream()
                .map(record -> toProviderWhatsappTemplate(record.node(), record.inheritedCategory()))
                .filter(template -> template.name().equalsIgnoreCase(templateName)
                        && template.locale().equalsIgnoreCase(locale))
                .findFirst()
                .orElse(null);
    }

    public String getWhatsappTemplateProviderStatus(NotificationTemplate template) {
        if (!config.isWhatsappConfigured()) {
            throw new IllegalStateException("MSG91 WhatsApp is not configured");
        }
        URI uri = templateStatusUri(template.getProviderTemplateId(), template.getLocale(), 1, 100);
        String response;
        try {
            response = restClient.get()
                    .uri(uri)
                    .header("authkey", config.getWhatsappAuthKey())
                    .header("accept", "application/json")
                    .header("content-type", "text/plain")
                    .retrieve()
                    .body(String.class);
        } catch (org.springframework.web.client.RestClientException exception) {
            throw new IllegalStateException(
                    "MSG91 template status request failed: " + exception.getMessage(),
                    exception);
        }
        try {
            JsonNode root = objectMapper.readTree(response == null ? "{}" : response);
            boolean noTemplate = false;
            for (String field : List.of("status", "message", "error", "description")) {
                JsonNode value = root.get(field);
                if (value != null) {
                    String text = value.asText().toLowerCase(Locale.ROOT);
                    if (text.contains("not found")
                            || text.contains("does not exist")
                            || text.contains("no template")
                            || text.contains("template not present")) {
                        noTemplate = true;
                    }
                }
            }
            if (noTemplate) return "NOT_PRESENT";
            for (JsonNode candidate : root.findParents("template_name")) {
                JsonNode nameNode = candidate.get("template_name");
                if (nameNode != null
                        && nameNode.asText().equalsIgnoreCase(template.getProviderTemplateId())) {
                    for (String field : List.of("template_status", "status", "templateStatus", "approval_status")) {
                        JsonNode statusNode = candidate.get(field);
                        if (statusNode != null && !statusNode.asText().isBlank()) {
                            return statusNode.asText();
                        }
                    }
                }
            }
            for (JsonNode candidate : root.findParents("name")) {
                JsonNode nameNode = candidate.get("name");
                if (nameNode != null
                        && nameNode.asText().equalsIgnoreCase(template.getProviderTemplateId())) {
                    for (String field : List.of("template_status", "status", "templateStatus", "approval_status")) {
                        JsonNode statusNode = candidate.get(field);
                        if (statusNode != null && !statusNode.asText().isBlank()) {
                            return statusNode.asText();
                        }
                    }
                }
            }
            if (root.isObject()) {
                for (String field : List.of("template_status", "templateStatus", "approval_status")) {
                    JsonNode statusNode = root.get(field);
                    if (statusNode != null && !statusNode.asText().isBlank()) {
                        return statusNode.asText();
                    }
                }
            }
            for (String field : List.of("data", "templates", "records", "items")) {
                JsonNode collection = root.get(field);
                if (collection != null) {
                    if (collection.isArray() && collection.isEmpty()) return "NOT_PRESENT";
                    if (collection.isObject() && collection.size() == 0) return "NOT_PRESENT";
                }
            }
            if (root.isArray() && root.isEmpty()) return "NOT_PRESENT";
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to read MSG91 template status", exception);
        }
        return "NOT_PRESENT";
    }

    private URI templateStatusUri(String templateName, String language, int pageNumber, int pageSize) {
        String number = config.getWhatsappIntegratedNumber().replaceAll("\\D", "");
        String statusUrl = config.getWhatsappTemplateStatusUrl()
                .replace(":number", number)
                .replace("{number}", number);
        return UriComponentsBuilder.fromUriString(statusUrl)
                .queryParam("template_name", templateName)
                .queryParam("template_status", "")
                .queryParam("template_language", language)
                .queryParam("page_num", pageNumber)
                .queryParam("page_size", pageSize)
                .build()
                .encode()
                .toUri();
    }

    private JsonNode fetchTemplatePage(String templateName, String language, int pageNumber, int pageSize) {
        URI uri = templateStatusUri(templateName, language, pageNumber, pageSize);
        String response;
        try {
            response = restClient.get()
                    .uri(uri)
                    .header("authkey", config.getWhatsappAuthKey())
                    .header("accept", "application/json")
                    .header("content-type", "text/plain")
                    .retrieve()
                    .body(String.class);
        } catch (org.springframework.web.client.RestClientException exception) {
            throw new IllegalStateException(
                    "MSG91 template list request failed: " + exception.getMessage(),
                    exception);
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(response == null ? "{}" : response);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to read MSG91 template list", exception);
        }
        if (root.path("hasError").asBoolean(false)
                || "error".equalsIgnoreCase(root.path("status").asText())
                || "failed".equalsIgnoreCase(root.path("status").asText())) {
            throw new IllegalStateException("MSG91 rejected the template list request: "
                    + root.path("errors").asText(root.path("message").asText("unknown provider error")));
        }
        return root;
    }

    private JsonNode templatePayload(JsonNode root) {
        JsonNode data = root.get("data");
        return data == null || data.isNull() ? root : data;
    }

    private void collectProviderTemplates(JsonNode node, List<ProviderTemplateRecord> templates) {
        collectProviderTemplates(node, templates, "");
    }

    private void collectProviderTemplates(
            JsonNode node,
            List<ProviderTemplateRecord> templates,
            String inheritedCategory) {
        if (node.isObject()) {
            String category = firstText(node, "category", "template_category");
            if (category.isBlank()) category = inheritedCategory;
            final String templateCategory = category;
            JsonNode languages = node.get("languages");
            if (languages != null && languages.isArray()) {
                for (JsonNode language : languages) {
                    templates.add(new ProviderTemplateRecord(language, templateCategory));
                }
                return;
            }
            String name = firstText(node, "template_name", "templateName", "name");
            if (!name.isBlank() && (hasAny(node, "template_status", "templateStatus", "status",
                    "approval_status", "components", "code", "body", "template_body"))) {
                templates.add(new ProviderTemplateRecord(node, templateCategory));
                return;
            }
            node.elements().forEachRemaining(child ->
                    collectProviderTemplates(child, templates, templateCategory));
        } else if (node.isArray()) {
            node.elements().forEachRemaining(child ->
                    collectProviderTemplates(child, templates, inheritedCategory));
        }
    }

    private boolean hasEmptyTemplateCollection(JsonNode node) {
        if (node.isObject()) {
            var fields = node.fields();
            while (fields.hasNext()) {
                var field = fields.next();
                if (List.of("data", "templates", "records", "items", "results").contains(field.getKey())
                        && field.getValue().isArray() && field.getValue().isEmpty()) {
                    return true;
                }
                if (field.getValue().isObject() && hasEmptyTemplateCollection(field.getValue())) return true;
            }
        }
        return false;
    }

    private ProviderWhatsappTemplate toProviderWhatsappTemplate(
            JsonNode record,
            String inheritedCategory) {
        String name = firstText(record, "template_name", "templateName", "name");
        String locale = languageCode(firstNode(record, "template_language", "language", "locale"));
        if (locale.isBlank()) locale = "en";
        String rawBody = firstText(record, "body", "template_body", "body_text", "template_content", "content", "message", "text");
        String rawHeader = firstText(record, "header", "header_text");
        String rawFooter = firstText(record, "footer", "footer_text");
        String headerExample = firstText(record, "header_example");
        String bodyExamplesJson = null;
        String buttonsJson = null;

        JsonNode components = record.findValue("components");
        if (components == null) components = record.get("code");
        if (components != null && components.isTextual()) {
            try {
                components = objectMapper.readTree(components.asText());
            } catch (Exception exception) {
                throw new IllegalStateException("Unable to parse components for MSG91 template " + name, exception);
            }
        }
        if (components != null) {
            JsonNode bodyComponent = findComponent(components, "BODY");
            if (rawBody.isBlank() && bodyComponent != null) rawBody = firstText(bodyComponent, "text", "body");
            if (bodyComponent != null) {
                JsonNode examples = bodyComponent.path("example").path("body_text");
                if (examples.isArray() && !examples.isEmpty()) {
                    List<String> variableNames = new ArrayList<>();
                    Matcher variableMatcher = Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9_]*)}")
                            .matcher(rawBody);
                    while (variableMatcher.find()) {
                        if (!variableNames.contains(variableMatcher.group(1))) {
                            variableNames.add(variableMatcher.group(1));
                        }
                    }
                    Map<String, String> examplesByName = new LinkedHashMap<>();
                    for (int i = 0; i < variableNames.size() && i < examples.size(); i++) {
                        examplesByName.put(variableNames.get(i), examples.get(i).asText(""));
                    }
                    try {
                        bodyExamplesJson = objectMapper.writeValueAsString(examplesByName);
                    } catch (JsonProcessingException exception) {
                        throw new IllegalStateException("Unable to serialize imported body examples", exception);
                    }
                }
            }
            JsonNode headerComponent = findComponent(components, "HEADER");
            if (rawHeader.isBlank() && headerComponent != null) rawHeader = firstText(headerComponent, "text");
            if (headerExample.isBlank() && headerComponent != null) {
                JsonNode headerExamples = headerComponent.path("example").path("header_text");
                if (headerExamples.isArray() && !headerExamples.isEmpty()) {
                    headerExample = headerExamples.get(0).asText("");
                } else if (headerExamples.isTextual()) {
                    headerExample = headerExamples.asText();
                }
            }
            JsonNode footerComponent = findComponent(components, "FOOTER");
            if (rawFooter.isBlank() && footerComponent != null) rawFooter = firstText(footerComponent, "text");
            JsonNode buttonsComponent = findComponent(components, "BUTTONS");
            if (buttonsComponent != null && buttonsComponent.path("buttons").isArray()) {
                try {
                    buttonsJson = objectMapper.writeValueAsString(buttonsComponent.path("buttons"));
                    for (JsonNode button : buttonsComponent.path("buttons")) {
                        if ("URL".equalsIgnoreCase(button.path("type").asText())) {
                            // Dynamic status is derived from URL placeholder syntax in buttonsJson.
                        }
                    }
                } catch (Exception exception) {
                    throw new IllegalStateException("Unable to read buttons for MSG91 template " + name, exception);
                }
            }
        }
        if (name.isBlank()) {
            throw new IllegalStateException("MSG91 returned a template without a name");
        }
        String body = rawBody.replaceAll("\\{\\{\\{\\s*(\\d+)\\s*}}}", "{var$1}")
                .replaceAll("\\{\\{\\s*(\\d+)\\s*}}", "{var$1}")
                .replaceAll("\\{\\{\\s*([a-zA-Z][a-zA-Z0-9_]*)\\s*}}", "{$1}");
        List<String> variables = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9_]*)}").matcher(body);
        while (matcher.find()) {
            if (!variables.contains(matcher.group(1))) variables.add(matcher.group(1));
        }
        return new ProviderWhatsappTemplate(
                name,
                locale,
                firstText(record, "template_status", "templateStatus", "status", "approval_status"),
                firstText(record, "category", "template_category").isBlank()
                        ? inheritedCategory
                        : firstText(record, "category", "template_category"),
                body,
                variables,
                rawHeader,
                headerExample,
                rawFooter,
                bodyExamplesJson,
                buttonsJson);
    }

    private record ProviderTemplateRecord(JsonNode node, String inheritedCategory) { }

    private JsonNode findComponent(JsonNode components, String type) {
        if (components.isObject()) {
            if (type.equalsIgnoreCase(components.path("type").asText())) return components;
            var fields = components.elements();
            while (fields.hasNext()) {
                JsonNode found = findComponent(fields.next(), type);
                if (found != null) return found;
            }
        } else if (components.isArray()) {
            for (JsonNode component : components) {
                JsonNode found = findComponent(component, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private String languageCode(JsonNode language) {
        if (language == null || language.isNull()) return "";
        if (language.isObject()) return firstText(language, "code", "locale", "language");
        return language.asText("");
    }

    private String firstText(JsonNode node, String... fields) {
        JsonNode value = firstNode(node, fields);
        if (value == null || value.isNull()) return "";
        if (value.isObject()) return firstText(value, "text", "value", "code", "name");
        return value.asText("");
    }

    private JsonNode firstNode(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode value = node.get(field);
            if (value != null && !value.isNull()) return value;
        }
        return null;
    }

    private boolean hasAny(JsonNode node, String... fields) {
        for (String field : fields) {
            if (node.hasNonNull(field)) return true;
        }
        return false;
    }

    public record ProviderWhatsappTemplate(
            String name,
            String locale,
            String status,
            String category,
            String body,
            List<String> variables,
            String headerText,
            String headerExample,
            String footerText,
            String bodyExamplesJson,
            String buttonsJson) { }

    @Override
    public ProviderSubmission send(NotificationChannel channel, NotificationTemplate template, String phone, List<String> values) {
        String mobile = normalizePhone(phone);
        List<String> normalizedValues = values.stream()
                .map(this::normalizeParameterText)
                .toList();
        if (normalizedValues.isEmpty() && channel != NotificationChannel.WHATSAPP) {
            throw new IllegalArgumentException("Notification template requires at least one variable");
        }
        if (channel == NotificationChannel.SMS) return sendSms(template, mobile, normalizedValues);
        else if (channel == NotificationChannel.WHATSAPP) return sendWhatsapp(template, mobile, normalizedValues);
        else throw new IllegalArgumentException("Unsupported channel: " + channel);
    }

    private String normalizeParameterText(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Notification template variable values cannot be null");
        }
        return value.replaceAll("\\s+", " ").trim();
    }

    private ProviderSubmission sendSms(NotificationTemplate template, String mobile, List<String> values) {
        if (!config.isConfigured()) throw new IllegalStateException("MSG91 SMS is not configured");
        if (template.getProviderTemplateId() == null || template.getProviderTemplateId().isBlank())
            throw new IllegalArgumentException("Approved SMS template has no MSG91 Flow template ID");
        Map<String, Object> recipient = new LinkedHashMap<>();
        recipient.put("mobiles", mobile);
        for (int i = 0; i < values.size(); i++) recipient.put("VAR" + (i + 1), values.get(i));
        String response = restClient.post().uri(config.getFlowUrl()).header("authkey", config.getAuthKey()).header("accept", "application/json")
                .body(Map.of("template_id", template.getProviderTemplateId(), "realTimeResponse", "1", "recipients", List.of(recipient)))
                .retrieve().body(String.class);
        return new ProviderSubmission(extractReference(response));
    }

    private ProviderSubmission sendWhatsapp(NotificationTemplate template, String mobile, List<String> values) {
        if (!config.isWhatsappConfigured()) throw new IllegalStateException("MSG91 WhatsApp is not configured");
        if (template.getProviderTemplateId() == null || template.getProviderTemplateId().isBlank())
            throw new IllegalArgumentException("Approved WhatsApp template has no MSG91 template name");
        Map<String, Object> components = new LinkedHashMap<>();
        List<String> headerNames = orderedVariables(template.getHeaderText());
        List<String> bodyNames = orderedVariables(template.getBody());
        java.util.LinkedHashMap<String, String> valuesByName = new java.util.LinkedHashMap<>();
        int valueIndex = 0;
        for (int i = 0; i < headerNames.size(); i++) {
            if (valueIndex >= values.size()) break;
            valuesByName.putIfAbsent(headerNames.get(i), values.get(valueIndex));
            valueIndex++;
        }
        for (int i = 0; i < bodyNames.size(); i++) {
            if (!valuesByName.containsKey(bodyNames.get(i))) {
                if (valueIndex >= values.size()) break;
                valuesByName.put(bodyNames.get(i), values.get(valueIndex));
                valueIndex++;
            }
        }
        for (int i = 0; i < headerNames.size(); i++) {
            components.put("header_" + (i + 1),
                    Map.of("type", "text", "value", valuesByName.get(headerNames.get(i))));
        }
        for (int i = 0; i < bodyNames.size(); i++) {
            components.put("body_" + (i + 1),
                    Map.of("type", "text", "value", valuesByName.get(bodyNames.get(i))));
        }
        Map<String, Object> request = Map.of(
                "integrated_number", config.getWhatsappIntegratedNumber(), "content_type", "template",
                "payload", Map.of(
                        "type", "template",
                        "template", Map.of(
                                "name", template.getProviderTemplateId(),
                                "language", Map.of("code", template.getLocale(), "policy", "deterministic"),
                                "to_and_components", List.of(Map.of("to", List.of(mobile), "components", components))
                        ),
                        "messaging_product", "whatsapp"
                )
        );
        String response = restClient.post().uri(whatsappOutboundUri()).header("authkey", config.getWhatsappAuthKey()).header("accept", "application/json")
                .body(request).retrieve().body(String.class);
        return new ProviderSubmission(extractReference(response));
    }

    private URI whatsappOutboundUri() {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(config.getWhatsappTemplateUrl().trim());
        String path = builder.build().getPath();
        if (path == null || !path.endsWith("/")) {
            builder.path("/");
        }
        return builder.build().encode().toUri();
    }

    public ProviderSubmission createWhatsappTemplate(NotificationTemplate template) {
        if (!config.isWhatsappConfigured()) {
            throw new IllegalStateException("MSG91 WhatsApp is not configured");
        }
        if (template.getProviderTemplateId() == null || template.getProviderTemplateId().isBlank()) {
            throw new IllegalArgumentException("WhatsApp template name is required");
        }

        List<String> variableNames = orderedVariables(template.getBody());
        String providerBody = providerBody(template.getBody(), template.getVariableType());
        Map<String, String> bodyExamplesByName = readBodyExamples(template);
        List<List<String>> bodyExamples = List.of(variableNames.stream()
                .map(name -> bodyExamplesByName.getOrDefault(name, "Sample " + name))
                .toList());

        Map<String, Object> bodyComponent = new LinkedHashMap<>();
        bodyComponent.put("type", "BODY");
        bodyComponent.put("text", providerBody);
        if (!variableNames.isEmpty()) {
            bodyComponent.put("example", Map.of("body_text", bodyExamples));
        }

        java.util.ArrayList<Map<String, Object>> components = new java.util.ArrayList<>();
        boolean hasDynamicUrlButton = false;
        if (template.getHeaderText() != null && !template.getHeaderText().isBlank()) {
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("type", "HEADER");
            header.put("format", "TEXT");
            header.put("text", providerBody(template.getHeaderText(), template.getVariableType()));
            if (template.getHeaderExample() != null && !template.getHeaderExample().isBlank()) {
                header.put("example", Map.of("header_text",
                        List.of(template.getHeaderExample().trim())));
            }
            components.add(header);
        }
        components.add(bodyComponent);
        if (template.getFooterText() != null && !template.getFooterText().isBlank()) {
            components.add(Map.of("type", "FOOTER", "text", template.getFooterText().trim()));
        }
        if (template.getButtonsJson() != null && !template.getButtonsJson().isBlank()) {
            try {
                List<Map<String, Object>> buttons = objectMapper.readValue(
                        template.getButtonsJson(),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
                components.add(Map.of("type", "BUTTONS", "buttons", buttons));
                hasDynamicUrlButton = buttons.stream()
                        .filter(button -> "URL".equalsIgnoreCase(String.valueOf(button.get("type"))))
                        .map(button -> button.get("url"))
                        .filter(String.class::isInstance)
                        .map(String.class::cast)
                        .anyMatch(url -> URL_VARIABLE.matcher(url).find());
            } catch (Exception exception) {
                throw new IllegalArgumentException("WhatsApp buttons JSON is invalid", exception);
            }
        }

        String category = template.getProviderCategory() == null || template.getProviderCategory().isBlank()
                ? "UTILITY"
                : template.getProviderCategory().trim().toUpperCase();

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("integrated_number", config.getWhatsappIntegratedNumber());
        request.put("template_name", template.getProviderTemplateId());
        request.put("language", template.getLocale());
        request.put("category", category);
        request.put("button_url", hasDynamicUrlButton);
        request.put("components", components);

        String response = restClient.post()
                .uri(config.getWhatsappTemplateCreateUrl())
                .header("authkey", config.getWhatsappAuthKey())
                .header("content-type", "application/json")
                .body(request)
                .retrieve()
                .body(String.class);
        return new ProviderSubmission(extractReference(response));
    }

    private List<String> orderedVariables(String body) {
        java.util.ArrayList<String> names = new java.util.ArrayList<>();
        Matcher matcher = Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9_]*)}").matcher(body == null ? "" : body);
        while (matcher.find()) names.add(matcher.group(1));
        return names.stream().distinct().toList();
    }

    private Map<String, String> readBodyExamples(NotificationTemplate template) {
        Map<String, String> result = new LinkedHashMap<>();
        if (template.getBodyExamplesJson() == null || template.getBodyExamplesJson().isBlank()) {
            return result;
        }
        try {
            Map<String, String> samples = objectMapper.readValue(
                    template.getBodyExamplesJson(),
                    objectMapper.getTypeFactory().constructMapType(Map.class, String.class, String.class));
            for (Map.Entry<String, String> entry : samples.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null
                        && !entry.getValue().isBlank()) {
                    result.put(entry.getKey(), entry.getValue().trim());
                }
            }
            return result;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Body examples JSON is invalid", exception);
        }
    }

    private String providerBody(String body, NotificationVariableType variableType) {
        Matcher matcher = Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9_]*)}").matcher(body == null ? "" : body);
        java.util.ArrayList<String> names = new java.util.ArrayList<>();
        while (matcher.find()) names.add(matcher.group(1));

        String result = body;
        if (variableType == NotificationVariableType.NAME) {
            for (String name : names.stream().distinct().toList()) {
                result = result.replace("{" + name + "}", "{{" + name + "}}");
            }
            return result;
        }
        java.util.LinkedHashMap<String, Integer> indexes = new java.util.LinkedHashMap<>();
        for (String name : names.stream().distinct().toList()) {
            indexes.put(name, indexes.size() + 1);
        }
        for (Map.Entry<String, Integer> entry : indexes.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}",
                    "{{" + entry.getValue() + "}}");
        }
        return result;
    }

    private String extractReference(String response) {
        try {
            JsonNode root = objectMapper.readTree(response == null ? "{}" : response);
            for (String field : List.of("request_id", "requestId", "message_uuid", "uuid", "id")) {
                JsonNode value = root.findValue(field);
                if (value != null && !value.asText().isBlank()) return value.asText();
            }
        } catch (Exception ignored) { }
        return null;
    }

    private String normalizePhone(String phone) {
        String cleaned = phone == null ? "" : phone.replaceAll("\\D", "");
        if (cleaned.startsWith("0")) cleaned = cleaned.substring(1);
        if (cleaned.length() == 10) cleaned = "91" + cleaned;
        if (cleaned.length() < 11 || cleaned.length() > 15) throw new IllegalArgumentException("Invalid international phone number");
        return cleaned;
    }
}
