package com.krunity.HostelManagment.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/** MSG91 transport configuration. The auth key must be supplied only by deployment secrets. */
@Configuration
@Getter
public class Msg91Config {
    @Value("${msg91.sms.enabled:false}")
    private boolean enabled;

    @Value("${msg91.sms.auth-key:}")
    private String authKey;

    @Value("${msg91.sms.template-id:}")
    private String templateId;

    @Value("${msg91.sms.flow-url:https://control.msg91.com/api/v5/flow}")
    private String flowUrl;

    /** Variable name in the approved MSG91 Flow template that receives the complete rendered body. */
    @Value("${msg91.sms.message-variable:VAR1}")
    private String messageVariable;

    @Value("${msg91.whatsapp.enabled:false}")
    private boolean whatsappEnabled;

    @Value("${msg91.whatsapp.auth-key:}")
    private String whatsappAuthKey;

    @Value("${msg91.whatsapp.integrated-number:}")
    private String whatsappIntegratedNumber;

    @Value("${msg91.whatsapp.template-url:https://control.msg91.com/api/v5/whatsapp/whatsapp-outbound-message/bulk/}")
    private String whatsappTemplateUrl;

    @Value("${msg91.whatsapp.template-create-url:https://api.msg91.com/api/v5/whatsapp/client-panel-template/}")
    private String whatsappTemplateCreateUrl;

    @Value("${msg91.whatsapp.template-status-url:https://control.msg91.com/api/v5/whatsapp/get-template-client/:number}")
    private String whatsappTemplateStatusUrl;

    public boolean isConfigured() {
        return enabled && !authKey.isBlank() && !templateId.isBlank();
    }

    public boolean isWhatsappConfigured() {
        return whatsappEnabled && !whatsappAuthKey.isBlank() && !whatsappIntegratedNumber.isBlank();
    }
}
