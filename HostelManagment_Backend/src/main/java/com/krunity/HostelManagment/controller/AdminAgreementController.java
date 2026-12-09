package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminAgreementMonitoringDto;
import com.krunity.HostelManagment.service.AgreementService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

/** Read-only platform-wide agreement monitoring for administrators. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/agreements")
@PreAuthorize("hasRole('ADMIN')")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class AdminAgreementController {

    private final AgreementService agreementService;

    @GetMapping
    public List<AdminAgreementMonitoringDto> listAllAgreements() {
       return agreementService.listAllAgreements();
    }
}
