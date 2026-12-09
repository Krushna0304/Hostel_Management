package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.service.ElectricityBillService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/electricity")
public class ElectricityBillController {

    @Autowired
    private ElectricityBillService electricityBillService;

    // Electricity Account Management
    @PostMapping("/accounts")
    public ResponseEntity<ElectricityAccountDto> createElectricityAccount(
            @Valid @RequestBody CreateElectricityAccountRequest request) {
        ElectricityAccountDto account = electricityBillService.createElectricityAccount(request);
        return ResponseEntity.ok(account);
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<ElectricityAccountDto>> getOwnerAccounts() {
        List<ElectricityAccountDto> accounts = electricityBillService.getOwnerAccounts();
        return ResponseEntity.ok(accounts);
    }

    @PutMapping("/accounts/{accountId}")
    public ResponseEntity<ElectricityAccountDto> updateElectricityAccount(
            @PathVariable UUID accountId,
            @Valid @RequestBody CreateElectricityAccountRequest request) {
        ElectricityAccountDto account = electricityBillService.updateElectricityAccount(
                accountId, request);
        return ResponseEntity.ok(account);
    }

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

    // Payment Management
    @PostMapping("/payments")
    public ResponseEntity<ElectricityPaymentDto> recordPayment(
            @Valid @RequestBody ElectricityPaymentRequest request) {
        ElectricityPaymentDto payment = electricityBillService.recordPayment(request);
        return ResponseEntity.ok(payment);
    }

    // Send a single cash OTP covering all of the tenant's outstanding bills (pay all)
    @PostMapping("/payments/pay-all-otp")
    public ResponseEntity<?> sendPayAllOtp() {
        String message = electricityBillService.sendPayAllOtp();
        return ResponseEntity.ok(java.util.Map.of("message", message));
    }

    // Owner Collections dashboard
    @GetMapping("/collections/owner")
    public ResponseEntity<List<ElectricityCollectionRowDto>> getOwnerCollectionSummary() {
        return ResponseEntity.ok(
                electricityBillService.getOwnerCollectionSummary());
    }

    @GetMapping("/collections/history/{tenantId}")
    public ResponseEntity<List<ElectricityPaymentDto>> getTenantElectricityHistory(
            @PathVariable UUID tenantId) {
        return ResponseEntity.ok(
                electricityBillService.getTenantElectricityHistory(tenantId));
    }

    @PostMapping("/collections/collect/{tenantId}")
    public ResponseEntity<?> collectTenantDues(@PathVariable UUID tenantId) {
        int collected = electricityBillService.collectTenantDues(tenantId);
        return ResponseEntity.ok(java.util.Map.of("collected", collected));
    }
}
