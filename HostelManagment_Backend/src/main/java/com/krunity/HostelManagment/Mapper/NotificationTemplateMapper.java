package com.krunity.HostelManagment.Mapper;

import com.krunity.HostelManagment.dto.TemplateRequest;
import com.krunity.HostelManagment.model.NotificationTemplate;

public class NotificationTemplateMapper {
    public static NotificationTemplate toTemplate(TemplateRequest r) {
        return NotificationTemplate.builder().templateKey(r.templateKey()).notificationType(r.notificationType()).channel(r.channel()).variableType(r.variableType()).locale(r.locale())
                .version(r.version()).approvalStatus(r.approvalStatus()).body(r.body())
                .providerTemplateId(r.providerTemplateId()).dltEntityId(r.dltEntityId()).dltHeaderId(r.dltHeaderId())
                .providerCategory(r.providerCategory()).footerText(r.footerText())
                .headerText(r.headerText()).headerExample(r.headerExample())
                .bodyExamplesJson(r.bodyExamplesJson()).buttonsJson(r.buttonsJson()).build();
    }
}
