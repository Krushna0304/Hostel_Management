package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AcceptAgreementRequest;
import com.krunity.HostelManagment.dto.AcceptAgreementResponse;
import com.krunity.HostelManagment.dto.AgreementCardResponse;
import com.krunity.HostelManagment.dto.AgreementResponse;
import com.krunity.HostelManagment.dto.CreateFlatAgreementRequest;
import com.krunity.HostelManagment.dto.CreateRoomAgreementRequest;
import com.krunity.HostelManagment.dto.ExistingTenantOnboardingRequest;
import com.krunity.HostelManagment.dto.ExistingTenantOnboardingResponse;
import com.krunity.HostelManagment.dto.QrActivationResponse;
import com.krunity.HostelManagment.dto.QrCodeResponse;

import com.krunity.HostelManagment.service.AgreementService;
import com.krunity.HostelManagment.service.ExistingTenantOnboardingService;
import com.krunity.HostelManagment.service.TenantAgreementSelectionService;
import com.krunity.HostelManagment.service.UserService;
import com.krunity.HostelManagment.annotation.QuotaLimit;

import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/agreements")
@RequiredArgsConstructor
public class AgreementController {

    private final AgreementService agreementService;
    private final ExistingTenantOnboardingService existingTenantOnboardingService;
    private final TenantAgreementSelectionService tenantAgreementSelectionService;
    private final UserService userService;

//  owner specific endpoints
    @GetMapping("/cards")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<List<AgreementCardResponse>> getAgreementCards() {
        List<AgreementCardResponse> responses = agreementService.getAgreementCardResponses();
        return ResponseEntity.ok(responses);
    }

    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<List<AgreementResponse>> getAllAgreements() {
        List<AgreementResponse>  responses = agreementService.getAllAgreementsResponses();
        return ResponseEntity.ok(responses);
    }

    @QuotaLimit("TENANTS")
    @PostMapping("/room")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<QrActivationResponse> createRoomAgreement(
            @Valid @RequestBody CreateRoomAgreementRequest request) {
        QrActivationResponse response = agreementService.createRoomAgreement(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @QuotaLimit("TENANTS")
    @PostMapping("/flat")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<QrActivationResponse> createFlatAgreement(
            @Valid @RequestBody CreateFlatAgreementRequest request) {
        QrActivationResponse response = agreementService.createFlatAgreement(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @QuotaLimit(value = "TENANTS", amount = 0) // Variable amount - calculated from request size
    @PostMapping("/onboard-existing")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ExistingTenantOnboardingResponse> onboardExistingTenants(
            @Valid @RequestBody ExistingTenantOnboardingRequest request)
    {
        ExistingTenantOnboardingResponse response = existingTenantOnboardingService.onboardExistingTenants(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'TENANT')")
    public ResponseEntity<AgreementResponse> getAgreementById(@PathVariable String id) {
        AgreementResponse response = agreementService.getAgreementResponseById(id);
        return ResponseEntity.ok(response);
    }

    // Tenant specific endpoints
    @GetMapping("/my")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<List<AgreementResponse>> getMyAgreements() {
        UUID tenantId = userService.getLoggedInUserId();
        return ResponseEntity.ok(agreementService.getMyTenantAgreements(tenantId));
    }

    @GetMapping("/my/current")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<AgreementResponse> getMyCurrentAgreement() {
        UUID tenantId = userService.getLoggedInUserId();
        return ResponseEntity.ok(
                tenantAgreementSelectionService.getAgreementResponseForTenant(tenantId));
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<AcceptAgreementResponse> acceptAgreement(
            @PathVariable @NotBlank String id,
            @Valid @RequestBody AcceptAgreementRequest request) {

        AcceptAgreementResponse response = agreementService.activateAgreement(id, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<AgreementResponse> rejectAgreement(@PathVariable @NotBlank String id) {
        AgreementResponse response = agreementService.rejectAgreement(id);
        return ResponseEntity.ok(response);
    }

    // QR Code based endpoints for public access
    @GetMapping("/qr/{token}")
    @PreAuthorize("permitAll()")
    public ResponseEntity<AgreementResponse> getAgreementByQrToken(@PathVariable String token) {

        AgreementResponse response = agreementService.getAgreementByQrToken(token);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/qr/{token}/image")
    @PreAuthorize("permitAll()")
    public ResponseEntity<QrCodeResponse> getQrCodeImage(@PathVariable String token) {
        QrCodeResponse response = agreementService.getQRCodeImage(token);
        return ResponseEntity.ok(response);
    }
}
