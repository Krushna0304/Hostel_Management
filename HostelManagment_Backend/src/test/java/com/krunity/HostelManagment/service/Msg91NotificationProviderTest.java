package com.krunity.HostelManagment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krunity.HostelManagment.config.Msg91Config;
import com.krunity.HostelManagment.enums.NotificationChannel;
import com.krunity.HostelManagment.enums.NotificationVariableType;
import com.krunity.HostelManagment.model.NotificationTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class Msg91NotificationProviderTest {
    @Test
    void sendsWhatsappTemplateWithConfiguredRecipientAndVariables() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateUrl",
                "https://control.msg91.com/api/v5/whatsapp/whatsapp-outbound-message/bulk");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo("https://control.msg91.com/api/v5/whatsapp/whatsapp-outbound-message/bulk/"))
                .andExpect(jsonPath("$.integrated_number").value("919876543210"))
                .andExpect(jsonPath("$.content_type").value("template"))
                .andExpect(jsonPath("$.payload.messaging_product").value("whatsapp"))
                .andExpect(jsonPath("$.payload.template.name").value("RENT_REMINDER"))
                .andExpect(jsonPath("$.payload.template.language.code").value("en"))
                .andExpect(jsonPath("$.payload.template.language.policy").value("deterministic"))
                .andExpect(jsonPath("$.payload.template.to_and_components[0].to[0]").value("919123456789"))
                .andExpect(jsonPath("$.payload.template.to_and_components[0].components.body_1.value").value("Krushna Salbande"))
                .andExpect(jsonPath("$.payload.template.to_and_components[0].components.body_2.value").value("Room 205"))
                .andRespond(withSuccess("{\"request_id\":\"msg91-request-1\"}",
                        org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());
        NotificationTemplate template = NotificationTemplate.builder()
                .providerTemplateId("RENT_REMINDER")
                .channel(NotificationChannel.WHATSAPP)
                .variableType(NotificationVariableType.NAME)
                .locale("en")
                .body("Hi {tenantName}, your room is {roomName}.")
                .build();

        ProviderSubmission submission = provider.send(
                NotificationChannel.WHATSAPP, template, "+919123456789",
                List.of("Krushna\n\tSalbande", "Room     205"));

        assertEquals("msg91-request-1", submission.providerReference());
        server.verify();
    }

    @Test
    void sendsWhatsappTemplateWithoutBodyVariables() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateUrl",
                "https://control.msg91.com/api/v5/whatsapp/whatsapp-outbound-message/bulk/");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo("https://control.msg91.com/api/v5/whatsapp/whatsapp-outbound-message/bulk/"))
                .andExpect(jsonPath("$.payload.template.to_and_components[0].components").isEmpty())
                .andRespond(withSuccess("{\"request_id\":\"msg91-static-request\"}",
                        org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());
        NotificationTemplate template = NotificationTemplate.builder()
                .providerTemplateId("STATIC_TEMPLATE")
                .channel(NotificationChannel.WHATSAPP)
                .locale("en")
                .body("Your payment was received.")
                .build();

        ProviderSubmission submission = provider.send(
                NotificationChannel.WHATSAPP, template, "9123456789", List.of());

        assertEquals("msg91-static-request", submission.providerReference());
        server.verify();
    }

    @Test
    void submitsDynamicTextHeaderExampleWhenCreatingTemplate() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateCreateUrl", "https://msg91.example/templates");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo("https://msg91.example/templates"))
                .andExpect(jsonPath("$.components[0].type").value("HEADER"))
                .andExpect(jsonPath("$.components[0].text").value("Hello {{tenantName}}"))
                .andExpect(jsonPath("$.components[0].example.header_text[0]").value("Hello Krushna"))
                .andRespond(withSuccess("{}", org.springframework.http.MediaType.APPLICATION_JSON));

        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());
        NotificationTemplate template = NotificationTemplate.builder()
                .providerTemplateId("HEADER_TEMPLATE")
                .channel(NotificationChannel.WHATSAPP)
                .variableType(NotificationVariableType.NAME)
                .locale("en")
                .headerText("Hello {tenantName}")
                .headerExample("Hello Krushna")
                .body("Your rent is due.")
                .build();

        provider.createWhatsappTemplate(template);
        server.verify();
    }

    @Test
    void submitsNamedVariablesUsingNamedProviderPlaceholders() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateCreateUrl", "https://msg91.example/templates");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo("https://msg91.example/templates"))
                .andExpect(jsonPath("$.components[0].text").value("Hello {{tenantName}}"))
                .andRespond(withSuccess("{}", org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());
        NotificationTemplate template = NotificationTemplate.builder()
                .providerTemplateId("NAMED_TEMPLATE")
                .channel(NotificationChannel.WHATSAPP)
                .variableType(NotificationVariableType.NAME)
                .locale("en")
                .body("Hello {tenantName}")
                .allowedVariables("[\"tenantName\"]")
                .build();

        provider.createWhatsappTemplate(template);

        server.verify();
    }

    @Test
    void reportsTemplateNotPresentWhenMsg91ReturnsSuccessfulEmptyData() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateStatusUrl",
                "https://control.msg91.com/api/v5/whatsapp/get-template-client/:number");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/get-template-client/919876543210")))
                .andRespond(withSuccess(
                        "{\"status\":\"success\",\"hasError\":false,\"data\":{},\"errors\":null}",
                        org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());
        NotificationTemplate template = NotificationTemplate.builder()
                .providerTemplateId("RENT_INSTALLMENT_REMINDER")
                .locale("en")
                .build();

        assertEquals("NOT_PRESENT", provider.getWhatsappTemplateProviderStatus(template));
        server.verify();
    }

    @Test
    void fetchesProviderTemplatesAndConvertsBodyVariables() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateStatusUrl",
                "https://control.msg91.com/api/v5/whatsapp/get-template-client/:number");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/get-template-client/919876543210")))
                .andRespond(withSuccess("""
                        {
                          "status": "success",
                          "hasError": false,
                          "data": {
                            "templates": [{
                              "template_name": "RENT_REMINDER",
                              "template_status": "APPROVED",
                              "language": "en",
                              "category": "UTILITY",
                              "components": [{
                                "type": "BODY",
                                "text": "Hello {{1}}"
                              }]
                            }]
                          },
                          "errors": null
                        }
                        """, org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());

        List<Msg91NotificationProvider.ProviderWhatsappTemplate> templates =
                provider.getWhatsappTemplatesFromProvider();

        assertEquals(1, templates.size());
        assertEquals("RENT_REMINDER", templates.get(0).name());
        assertEquals("APPROVED", templates.get(0).status());
        assertEquals("Hello {var1}", templates.get(0).body());
        assertEquals(List.of("var1"), templates.get(0).variables());
        assertTrue(templates.get(0).buttonsJson() == null);
        server.verify();
    }

    @Test
    void treatsSuccessfulEmptyProviderListAsNoTemplates() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateStatusUrl",
                "https://control.msg91.com/api/v5/whatsapp/get-template-client/:number");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/get-template-client/919876543210")))
                .andRespond(withSuccess(
                        "{\"status\":\"success\",\"hasError\":false,\"data\":{},\"errors\":null}",
                        org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());

        assertTrue(provider.getWhatsappTemplatesFromProvider().isEmpty());
        server.verify();
    }

    @Test
    void fetchesTemplateContentSeparatelyWhenListContainsOnlyMetadata() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateStatusUrl",
                "https://control.msg91.com/api/v5/whatsapp/get-template-client/:number");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("template_name=&")))
                .andRespond(withSuccess("""
                        {"status":"success","hasError":false,"data":{"templates":[{
                          "template_name":"RENT_REMINDER",
                          "template_status":"APPROVED",
                          "language":"en"
                        }]},"errors":null}
                        """, org.springframework.http.MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.containsString("template_name=RENT_REMINDER")))
                .andRespond(withSuccess("""
                        {"status":"success","hasError":false,"data":{"templates":[{
                          "template_name":"RENT_REMINDER",
                          "template_status":"APPROVED",
                          "language":"en",
                          "components":[{"type":"BODY","text":"Hello {{1}}"}]
                        }]},"errors":null}
                        """, org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());

        List<Msg91NotificationProvider.ProviderWhatsappTemplate> templates =
                provider.getWhatsappTemplatesFromProvider();
        Msg91NotificationProvider.ProviderWhatsappTemplate detailed =
                provider.getWhatsappTemplateFromProvider(templates.get(0).name(), templates.get(0).locale());

        assertEquals("", templates.get(0).body());
        assertEquals("Hello {var1}", detailed.body());
        server.verify();
    }

    @Test
    void parsesMsg91LanguagesAndCodeComponentResponse() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateStatusUrl",
                "https://control.msg91.com/api/v5/whatsapp/get-template-client/:number");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/get-template-client/919876543210")))
                .andRespond(withSuccess("""
                        {
                          "status": "success",
                          "hasError": false,
                          "data": {
                            "category": "UTILITY",
                            "name": "rent_installment_reminder",
                            "languages": [{
                              "name": "rent_installment_reminder",
                              "language": "en",
                              "status": "pending",
                              "code": [
                                {"type": "HEADER", "format": "TEXT", "text": "Upcoming Rent Installment"},
                                {"type": "BODY", "text": "Hi {{{1}}}, installment {{{2}}} is due."},
                                {"type": "FOOTER", "text": "Team GetKrunity"}
                              ]
                            }]
                          },
                          "errors": null
                        }
                        """, org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());

        List<Msg91NotificationProvider.ProviderWhatsappTemplate> templates =
                provider.getWhatsappTemplatesFromProvider();

        assertEquals(1, templates.size());
        assertEquals("rent_installment_reminder", templates.get(0).name());
        assertEquals("en", templates.get(0).locale());
        assertEquals("pending", templates.get(0).status());
        assertEquals("UTILITY", templates.get(0).category());
        assertEquals("Upcoming Rent Installment", templates.get(0).headerText());
        assertEquals("Hi {var1}, installment {var2} is due.", templates.get(0).body());
        assertEquals(List.of("var1", "var2"), templates.get(0).variables());
        assertEquals("Team GetKrunity", templates.get(0).footerText());
        server.verify();
    }

    @Test
    void keepsStaticUrlButtonUnmodifiedWithoutEnablingDynamicButtonUrlHandling() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateCreateUrl", "https://msg91.example/templates");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo("https://msg91.example/templates"))
                .andExpect(jsonPath("$.button_url").value(false))
                .andExpect(jsonPath("$.components[1].buttons[0].type").value("URL"))
                .andExpect(jsonPath("$.components[1].buttons[0].url").value("https://getkrunity.com"))
                .andRespond(withSuccess("{}", org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());
        NotificationTemplate template = NotificationTemplate.builder()
                .providerTemplateId("RENT_REMINDER")
                .locale("en")
                .body("Reminder text")
                .buttonsJson("[{\"type\":\"URL\",\"text\":\"Open\",\"url\":\"https://getkrunity.com\"}]")
                .build();

        provider.createWhatsappTemplate(template);

        server.verify();
    }

    @Test
    void enablesDynamicUrlButtonHandlingOnlyWhenUrlContainsAPlaceholder() {
        Msg91Config config = new Msg91Config();
        ReflectionTestUtils.setField(config, "whatsappEnabled", true);
        ReflectionTestUtils.setField(config, "whatsappAuthKey", "test-auth-key");
        ReflectionTestUtils.setField(config, "whatsappIntegratedNumber", "919876543210");
        ReflectionTestUtils.setField(config, "whatsappTemplateCreateUrl", "https://msg91.example/templates");

        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        server.expect(requestTo("https://msg91.example/templates"))
                .andExpect(jsonPath("$.button_url").value(true))
                .andExpect(jsonPath("$.components[1].buttons[0].url")
                        .value("https://getkrunity.com/tenant/activate?token={{1}}"))
                .andRespond(withSuccess("{}", org.springframework.http.MediaType.APPLICATION_JSON));
        Msg91NotificationProvider provider = new Msg91NotificationProvider(
                config, restClientBuilder, new ObjectMapper());
        NotificationTemplate template = NotificationTemplate.builder()
                .providerTemplateId("AGREEMENT_CREATED")
                .locale("en")
                .body("Agreement ready")
                .buttonsJson("[{\"type\":\"URL\",\"text\":\"Open\",\"url\":\"https://getkrunity.com/tenant/activate?token={{1}}\"}]")
                .build();

        provider.createWhatsappTemplate(template);

        server.verify();
    }
}
