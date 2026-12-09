package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.OtherChargeRequest;
import com.krunity.HostelManagment.dto.OtherChargeResponse;
import com.krunity.HostelManagment.dto.OwnerCollectPaymentRequest;
import com.krunity.HostelManagment.dto.SuccessResponse;
import com.krunity.HostelManagment.service.OtherChargePaymentService;
import com.krunity.HostelManagment.service.OtherChargeService;
import com.krunity.HostelManagment.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;


//Owner-specific endpoints
@RestController
@RequiredArgsConstructor 
@RequestMapping("/owner/other-charges")
@PreAuthorize("hasRole('OWNER')")
class OwnerOtherChargeController {

    private final UserService userService;
    private final OtherChargeService otherChargeService;
    private final OtherChargePaymentService otherChargePaymentService;

//  Get all charges created by the owner
    @GetMapping
    public ResponseEntity<List<OtherChargeResponse>> getMyCharges() {
        UUID ownerId = userService.getLoggedInUserId();
        List<OtherChargeResponse> charges = otherChargeService.getChargesByOwner(ownerId);
        return ResponseEntity.ok(charges);
    }

    @GetMapping("/paginated")
    public ResponseEntity<Page<OtherChargeResponse>> getMyChargesPaginated(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        UUID ownerId = userService.getLoggedInUserId();
        Sort sort = sortDir.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();
        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(otherChargeService.getChargesByOwner(ownerId, pageable));
    }


//  Create a new charge
    @PostMapping
    public ResponseEntity<OtherChargeResponse> createCharge(
            @Valid @RequestBody OtherChargeRequest request) {
        UUID ownerId = userService.getLoggedInUserId();
        OtherChargeResponse response = otherChargeService.createOtherCharge(request, ownerId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{chargeId}")
    public ResponseEntity<OtherChargeResponse> updateCharge(
            @PathVariable UUID chargeId,
            @Valid @RequestBody OtherChargeRequest request) {
        UUID ownerId = userService.getLoggedInUserId();
        return ResponseEntity.ok(otherChargeService.updateCharge(chargeId, request, ownerId));
    }

    @DeleteMapping("/{chargeId}")
    public ResponseEntity<Void> deleteCharge(@PathVariable UUID chargeId) {
        UUID ownerId = userService.getLoggedInUserId();
        otherChargeService.deleteCharge(chargeId, ownerId);
        return ResponseEntity.noContent().build();
    }


//  Collect cash payment for other charge (Owner collection)
    @PostMapping("/{chargeId}/collect-cash")
    public ResponseEntity<SuccessResponse> collectCashPayment(
            @PathVariable UUID chargeId,
            @Valid @RequestBody OwnerCollectPaymentRequest request) {
        UUID ownerId = userService.getLoggedInUserId();
        otherChargePaymentService.collectOtherChargeCashPaymentByOwner(
                chargeId,
                ownerId,
                request.getTenantId(),
                request.getAmount(),
                request.getNotes()
        );
        return ResponseEntity.ok(new SuccessResponse("Payment collected successfully"));
    }


//  Collect cash payment for other charge installment (Owner collection)
    @PostMapping("/installments/{installmentId}/collect-cash")
    public ResponseEntity<SuccessResponse> collectInstallmentCashPayment(
            @PathVariable UUID installmentId,
            @Valid @RequestBody OwnerCollectPaymentRequest request) {
        UUID ownerId = userService.getLoggedInUserId();
        otherChargePaymentService.collectOtherChargeInstallmentCashPaymentByOwner(
                installmentId,
                ownerId,
                request.getTenantId(),
                request.getAmount(),
                request.getNotes()
        );
        return ResponseEntity.ok(new SuccessResponse("Installment payment collected successfully"));
    }
}