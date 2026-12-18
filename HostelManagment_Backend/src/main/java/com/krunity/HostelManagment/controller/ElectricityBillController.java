package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.service.ElectricityAccountService;
import com.krunity.HostelManagment.service.ElectricityBillService;
import com.krunity.HostelManagment.service.ElectricityPaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/electricity")
public class ElectricityBillController {

    private final ElectricityAccountService electricityAccountService;
    private final ElectricityBillService electricityBillService;
    private final ElectricityPaymentService electricityPaymentService;

    // Electricity Account CURD operations (Delete remaining)
    @PostMapping("/accounts")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ElectricityAccountDto> createElectricityAccount(
            @Valid @RequestBody CreateElectricityAccountRequest request) {
        ElectricityAccountDto account = electricityAccountService.createElectricityAccount(request);
        return ResponseEntity.ok(account);
    }

    @PutMapping("/accounts/{accountId}")
    public ResponseEntity<ElectricityAccountDto> updateElectricityAccount(
            @PathVariable UUID accountId,
            @Valid @RequestBody CreateElectricityAccountRequest request) {
        ElectricityAccountDto account = electricityAccountService.updateElectricityAccount(
                accountId, request);
        return ResponseEntity.ok(account);
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<ElectricityAccountDto>> getOwnerElectricityAccounts() {
        List<ElectricityAccountDto> accounts = electricityAccountService.getOwnerElectricityAccounts();
        return ResponseEntity.ok(accounts);
    }

//----------------------------------------------------------------------------------------------------------
    // Electricity Bill CURD operations
    @PostMapping("/bills")
    public ResponseEntity<List<ElectricityBillDto>> createElectricityBills(
            @Valid @RequestBody CreateElectricityBillsRequest request) {
        List<ElectricityBillDto> bills = electricityBillService.createElectricityBills(request);
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/bills/owner")
    public ResponseEntity<List<ElectricityBillDto>> getOwnerBills() {
        List<ElectricityBillDto> bills = electricityBillService.getOwnerBills();
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/bills/tenant")
    public ResponseEntity<List<ElectricityBillDto>> getTenantBills() {
        List<ElectricityBillDto> bills = electricityBillService.getTenantBills();
        return ResponseEntity.ok(bills);
    }

    @GetMapping("/bills/{billId}")
    public ResponseEntity<ElectricityBillDto> getBillDetails(@PathVariable UUID billId) {
        ElectricityBillDto bill = electricityBillService.getBillDetails(billId);
        return ResponseEntity.ok(bill);
    }

//    ----------------------------------------------------------------------------------------------------
    // Payment Management
    @PostMapping("/payments")
    public ResponseEntity<ElectricityPaymentDto> recordPayment(
            @Valid @RequestBody ElectricityPaymentRequest request) {
        ElectricityPaymentDto payment = electricityPaymentService.recordPayment(request);
        return ResponseEntity.ok(payment);
    }

    // Send a single cash OTP covering all of the tenant's outstanding bills (pay all)
    @PostMapping("/payments/pay-all-otp")
    public ResponseEntity<?> sendPayAllOtp() {
        String message = electricityPaymentService.sendPayAllOtp();
        return ResponseEntity.ok(java.util.Map.of("message", message));
    }

    @PostMapping("/collections/collect/{tenantId}")
    public ResponseEntity<?> collectTenantDues(@PathVariable UUID tenantId) {
        int collected = electricityPaymentService.collectTenantDues(tenantId);
        return ResponseEntity.ok(java.util.Map.of("collected", collected));
    }

    // ------------------Owner Collections dashboard-------------------------------------------------------------------
    @GetMapping("/collections/owner")
    public ResponseEntity<List<ElectricityCollectionRowDto>> getOwnerCollectionSummary() {
        return ResponseEntity.ok(
                electricityBillService.getOwnerCollectionSummary());
    }

    @GetMapping("/collections/history/{tenantId}")
    public ResponseEntity<List<ElectricityPaymentDto>> getTenantElectricityHistory(
            @PathVariable UUID tenantId) {
        return ResponseEntity.ok(
                electricityPaymentService.getTenantElectricityHistory(tenantId));
    }
}
