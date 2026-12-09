package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.enums.*;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import com.razorpay.RazorpayException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class OtherChargePaymentService {

    private final CashPaymentOtpService cashPaymentOtpService;
    private final OtherChargeService otherChargeService;

    private final OtherChargeRepository otherChargeRepository;
    private final OtherChargeInstallmentRepository installmentRepository;
    private final OtherChargePaymentRepository otherChargePaymentRepository;

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final RoomAllotmentRepository roomAllotmentRepository;
    private final OwnerRazorpayService ownerRazorpayService;


//  Create payment order for other charge (full payment)
    @Transactional
    public CreateOrderResponse createOtherChargePaymentOrder(UUID chargeId, Long amount, String currency, UUID tenantId) {

        OtherCharge charge = otherChargeRepository.findById(chargeId)
                .orElseThrow(() -> new IllegalArgumentException("Charge not found"));

        User tenant = userRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found"));

        validateTenantCanPayCharge(charge, tenant);
        BigDecimal chargeAmount = getChargeAmountForTenant(charge, tenant);
        validateAmount(chargeAmount, amount);

        // Get owner for payment gateway selection
        UUID ownerId = charge.getOwner().getUserId();

        // Create payment order using existing payment service pattern
        CreateOrderRequest request = CreateOrderRequest.builder()
                .amount(amount)
                .currency(currency != null ? currency : "INR")
                .receiptId("OTHER_CHARGE_" + chargeId.toString().substring(0, 20))
                .description("Payment for " + charge.getChargeName())
                .build();

        // Use owner-specific payment gateway
        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);
        return gateway.createOrder(request);
    }

//  Create payment order for other charge installment
    @Transactional
    public CreateOrderResponse createOtherChargeInstallmentPaymentOrder(UUID installmentId, Long amount, String currency, UUID tenantId) {

        OtherChargeInstallment installment = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Installment not found"));

        // Validate tenant can pay this installment
        if (!installment.getTenant().getUserId().equals(tenantId)) {
            throw new IllegalArgumentException("Not authorized to pay this installment");
        }

        BigDecimal installmentAmount = installment.getRemainingAmount();
        validateAmount(installmentAmount, amount);
        UUID ownerId = installment.getOtherCharge().getOwner().getUserId();

        // Create payment order
        CreateOrderRequest request = CreateOrderRequest.builder()
                .amount(amount)
                .currency(currency != null ? currency : "INR")
                .receiptId("INST_" + installmentId.toString().substring(0, 25))
                .description("Installment payment for " + installment.getOtherCharge().getChargeName())
                .build();

        // Use owner-specific payment gateway
        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);
        return gateway.createOrder(request);
    }

//  Verify payment for other charge
    @Transactional
    public VerifyPaymentResponse verifyOtherChargePayment(VerifyPaymentRequest request, UUID chargeId, UUID tenantId) {

        OtherCharge charge = otherChargeRepository.findById(chargeId)
                .orElseThrow(() -> new IllegalArgumentException("Charge not found"));

        // Get owner for payment gateway selection
        UUID ownerId = charge.getOwner().getUserId();

        // Verify payment with payment gateway
        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);
        VerifyPaymentResponse verificationResponse = gateway.verifyPayment(request);

        if (verificationResponse.isVerified()) {
            // Get the charge amount for this tenant
            User tenant = userRepository.findById(tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("Tenant not found"));
            BigDecimal chargeAmount = getChargeAmountForTenant(charge, tenant);
            
            // Update charge payment status
            processOtherChargePayment(chargeId, tenantId, request.getOrderId(), chargeAmount);
        }

        return verificationResponse;
    }

//  Verify payment for other charge installment
    @Transactional
    public VerifyPaymentResponse verifyOtherChargeInstallmentPayment(VerifyPaymentRequest request, UUID installmentId, UUID tenantId) {
        log.info("Verifying payment for other charge installment: {} by tenant: {}", installmentId, tenantId);

        OtherChargeInstallment installment = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Installment not found"));

        // Get owner for payment gateway selection
        UUID ownerId = installment.getOtherCharge().getOwner().getUserId();

        // Verify payment with payment gateway
        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);
        VerifyPaymentResponse verificationResponse = gateway.verifyPayment(request);

        if (verificationResponse.isVerified()) {
            // Get the installment amount
            BigDecimal installmentAmount = installment.getRemainingAmount();
            
            // Update installment payment status
            processOtherChargeInstallmentPayment(installmentId, tenantId, request.getOrderId(), installmentAmount);
        }

        return verificationResponse;
    }

//  Record cash payment for other charge (Owner collection)
    @Transactional
    public void recordOtherChargeCashPayment(UUID chargeId, UUID tenantId, BigDecimal amount, UUID ownerId, String notes) {
        log.info("Recording cash payment for other charge: {} by tenant: {} collected by owner: {}", chargeId, tenantId, ownerId);

        OtherCharge charge = otherChargeRepository.findById(chargeId)
                .orElseThrow(() -> new IllegalArgumentException("Charge not found"));

        // Verify owner authorization
        if (!charge.getOwner().getUserId().equals(ownerId)) {
            throw new IllegalArgumentException("Not authorized to collect payment for this charge");
        }

        User tenant = userRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found"));

        validateTenantCanPayCharge(charge, tenant);

        // Process payment
        processOtherChargePayment(chargeId, tenantId, "CASH_" + System.currentTimeMillis(), amount);
    }

//  Record cash payment for other charge installment (Owner collection)
    @Transactional
    public void recordOtherChargeInstallmentCashPayment(UUID installmentId, BigDecimal amount, UUID tenantId, String notes) {
        log.info("Recording cash payment for other charge installment: {} by tenant: {}", installmentId, tenantId);

        OtherChargeInstallment installment = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Installment not found"));

        // Get owner ID from the installment's parent charge
        UUID ownerId = installment.getOtherCharge().getOwner().getUserId();

        // Process payment
        processOtherChargeInstallmentPayment(installmentId, tenantId, 
                "CASH_" + System.currentTimeMillis(), amount);
    }


//  helper methods
    private void processOtherChargePayment(UUID chargeId, UUID tenantId, String transactionId, BigDecimal amount) {
        OtherCharge charge = otherChargeRepository.findById(chargeId)
                .orElseThrow(() -> new IllegalArgumentException("Charge not found"));

        User tenant = userRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found"));

        // Room (split) charge: pay the tenant's own share, then roll up to the charge.
        Optional<OtherChargePayment> shareOpt = charge.isRoomBased()
                ? otherChargePaymentRepository.findByChargeIdAndTenantId(chargeId, tenantId)
                : Optional.empty();

        if (shareOpt.isPresent()) {
            OtherChargePayment share = shareOpt.get();
            if (share.getStatus() == PaymentStatus.COMPLETED) {
                throw new IllegalArgumentException("This tenant's share is already paid");
            }
            share.setStatus(PaymentStatus.COMPLETED);
            share.setPaymentMode(transactionId.startsWith("CASH_") ? TransactionMode.CASH : TransactionMode.ONLINE);
            share.setPaidAt(LocalDateTime.now());
            share.setTransactionId(transactionId);
            otherChargePaymentRepository.save(share);

            // Roll up the charge from its shares.
            List<OtherChargePayment> shares = otherChargePaymentRepository.findByChargeId(chargeId);
            BigDecimal totalPaid = shares.stream()
                    .filter(s -> s.getStatus() == PaymentStatus.COMPLETED)
                    .map(OtherChargePayment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            boolean allPaid = shares.stream().allMatch(s -> s.getStatus() == PaymentStatus.COMPLETED);

            charge.setPaidAmount(totalPaid);
            charge.setPaymentStatus(allPaid ? PaymentStatus.COMPLETED : PaymentStatus.PARTIALLY_PAID);
            if (allPaid) {
                charge.setPaidDate(LocalDateTime.now());
            }
            otherChargeRepository.save(charge);

            createTransactionRecord(charge, tenant, share.getAmount(), transactionId);
            log.info("Processed share payment for room charge: {} tenant: {} amount: {}",
                    chargeId, tenantId, share.getAmount());
            return;
        }

        // Tenant-specific charge: update the charge directly.
        BigDecimal currentPaid = charge.getPaidAmount() != null ? charge.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal newPaidAmount = currentPaid.add(amount);

        charge.setPaidAmount(newPaidAmount);
        charge.setPaidDate(LocalDateTime.now());

        if (newPaidAmount.compareTo(charge.getAmount()) >= 0) {
            charge.setPaymentStatus(PaymentStatus.COMPLETED);
        } else {
            charge.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        }

        otherChargeRepository.save(charge);

        // Create transaction record
        createTransactionRecord(charge, tenant, amount, transactionId);

        log.info("Processed payment for other charge: {} amount: {}", chargeId, amount);
    }

    private void processOtherChargeInstallmentPayment(UUID installmentId, UUID tenantId, String transactionId, BigDecimal amount) {
        OtherChargeInstallment installment = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Installment not found"));

        User tenant = userRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found"));

        // Update installment payment status
        BigDecimal currentPaid = installment.getPaidAmount() != null ? installment.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal newPaidAmount = currentPaid.add(amount);

        installment.setPaidAmount(newPaidAmount);
        installment.setPaidDate(LocalDateTime.now());
        installment.setTransactionId(transactionId);

        // Update payment status
        if (newPaidAmount.compareTo(installment.getAmount()) >= 0) {
            installment.setPaymentStatus(PaymentStatus.COMPLETED);
        } else {
            installment.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        }

        installmentRepository.save(installment);
        // Update parent charge status
        updateParentChargeStatus(installment.getOtherCharge());
        // Create transaction record
        createInstallmentTransactionRecord(installment, tenant, amount, transactionId);
        log.info("Processed installment payment: {} amount: {}", installmentId, amount);
    }

    private void updateParentChargeStatus(OtherCharge charge) {
        List<OtherChargeInstallment> installments = installmentRepository.findByOtherChargeOrderByInstallmentNumber(charge);
        
        BigDecimal totalPaid = installments.stream()
                .map(inst -> inst.getPaidAmount() != null ? inst.getPaidAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        charge.setPaidAmount(totalPaid);

        boolean allCompleted = installments.stream()
                .allMatch(inst -> inst.getPaymentStatus() == PaymentStatus.COMPLETED);

        if (allCompleted) {
            charge.setPaymentStatus(PaymentStatus.COMPLETED);
            charge.setPaidDate(LocalDateTime.now());
        } else if (totalPaid.compareTo(BigDecimal.ZERO) > 0) {
            charge.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
        }

        otherChargeRepository.save(charge);
    }

    private BigDecimal getChargeAmountForTenant(OtherCharge charge, User tenant) {
        if (charge.isTenantSpecific()) {
            return charge.getAmount();
        } else if (charge.isRoomBased()) {
            // Use the tenant's fixed share if the charge was split into shares.
            Optional<OtherChargePayment> share = otherChargePaymentRepository
                    .findByChargeIdAndTenantId(charge.getChargeId(), tenant.getUserId());
            if (share.isPresent()) {
                return share.get().getAmount();
            }
            // Legacy fallback: dynamic split by current occupancy.
            List<RoomAllotment> allotments = roomAllotmentRepository.findByRoomAndRoomAllotmentStatus(charge.getRoom(), RoomAllotmentStatus.ACTIVE);
            if (allotments.isEmpty()) {
                throw new IllegalArgumentException("No active tenants in room");
            }
            return charge.getAmount().divide(BigDecimal.valueOf(allotments.size()), 2, java.math.RoundingMode.HALF_UP);
        }
        throw new IllegalArgumentException("Invalid charge type");
    }

    private void validateTenantCanPayCharge(OtherCharge charge, User tenant) {
        if (charge.isTenantSpecific()) {
            if (!charge.getTenant().getUserId().equals(tenant.getUserId())) {
                throw new IllegalArgumentException("Not authorized to pay this charge");
            }
        } else if (charge.isRoomBased()) {
            // If the charge was split into shares, the tenant must own one.
            if (otherChargePaymentRepository.existsByChargeId(charge.getChargeId())) {
                if (otherChargePaymentRepository
                        .findByChargeIdAndTenantId(charge.getChargeId(), tenant.getUserId()).isEmpty()) {
                    throw new IllegalArgumentException("This tenant does not have a share in this charge");
                }
                return;
            }
            // Legacy fallback: must be a current occupant.
            List<RoomAllotment> allotments = roomAllotmentRepository.findByRoomAndRoomAllotmentStatus(charge.getRoom(), RoomAllotmentStatus.ACTIVE);
            boolean tenantInRoom = allotments.stream()
                    .anyMatch(allotment -> allotment.getTenant().getUserId().equals(tenant.getUserId()));
            if (!tenantInRoom) {
                throw new IllegalArgumentException("Tenant is not currently in the charged room");
            }
        }
    }

    private void createTransactionRecord(OtherCharge charge, User tenant, BigDecimal amount, String transactionId) {
        // Create transaction record for other charge payment
        Transaction transaction = Transaction.builder()
                .fromUser(tenant)
                .toUser(charge.getOwner())
                .amount(amount.longValue()) // Transaction.amount is stored in rupees
                .mode(transactionId.startsWith("CASH_") ? TransactionMode.CASH : TransactionMode.ONLINE)
                .status(TransactionStatus.COMPLETED)
                .reason("Payment for other charge: " + charge.getChargeName())
                .otpVerified(true)
                .confirmedAt(LocalDateTime.now())
                .build();

        transactionRepository.save(transaction);
        log.info("Created transaction record for other charge payment: {} amount: {}", charge.getChargeId(), amount);
    }

    private void createInstallmentTransactionRecord(OtherChargeInstallment installment, User tenant, BigDecimal amount, String transactionId) {
        // Create transaction record for installment payment
        Transaction transaction = Transaction.builder()
                .fromUser(tenant)
                .toUser(installment.getOtherCharge().getOwner())
                .amount(amount.longValue()) // Transaction.amount is stored in rupees
                .mode(transactionId.startsWith("CASH_") ? TransactionMode.CASH : TransactionMode.ONLINE)
                .status(TransactionStatus.COMPLETED)
                .reason("Installment payment for: " + installment.getOtherCharge().getChargeName())
                .otpVerified(true)
                .confirmedAt(LocalDateTime.now())
                .build();

        transactionRepository.save(transaction);
        log.info("Created transaction record for installment payment: {} amount: {}", installment.getInstallmentId(), amount);
    }

    private UUID getTenantId(OtherCharge charge,UUID requestedTenantId) {
        UUID tenantId = null;
        if (charge.getCategory() == ChargeCategory.OTHER_CHARGE_TENANT) {
            if (charge.getTenant() == null) {
                throw new IllegalArgumentException("Tenant-specific charge has no assigned tenant");
            }
            tenantId = charge.getTenant().getUserId();
        } else {
            if (requestedTenantId == null) {
                throw new IllegalArgumentException("Tenant ID is required for room-based charges");
            }
            tenantId = requestedTenantId;
        }
        return tenantId;
    }


    //   Get payment gateway for a specific owner (following PaymentService pattern)
    private PaymentGateway getPaymentGatewayForOwner(UUID ownerId) {
        try {
            // Check if owner has payments enabled
            if (!ownerRazorpayService.isPaymentsEnabled(ownerId)) {
                throw new IllegalStateException(
                    "Payments are currently unavailable. Please contact the hostel owner to enable payment processing."
                );
            }

            // Get owner's Razorpay credentials
            OwnerRazorpayService.RazorpayCredentials credentials = 
                ownerRazorpayService.getDecryptedCredentials(ownerId);

            // Create owner-specific gateway
            return new OwnerRazorpayGateway(ownerId, credentials.keyId, credentials.keySecret);

        } catch (NotFoundException e) {
            log.warn("Owner {} has no Razorpay configuration", ownerId);
            throw new IllegalStateException("Payment gateway not configured for this owner");
        } catch (RazorpayException e) {
            log.error("Failed to initialize Razorpay gateway for owner {}: {}", ownerId, e.getMessage());
            throw new RuntimeException("Failed to initialize payment gateway: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Failed to get payment gateway for owner {}: {}", ownerId, e.getMessage());
            throw new RuntimeException("Failed to initialize payment gateway: " + e.getMessage(), e);
        }
    }

    private void validateAmount(BigDecimal chargeAmount, Long amount) {
        if (!chargeAmount.equals(BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(100)))) {
            throw new IllegalArgumentException("Invalid payment amount");
        }
    }

//  use by owner controller to collect other charge payment
//  Record cash payment for other charge (Owner collection)
    @Transactional
    public void collectOtherChargeCashPaymentByOwner(UUID chargeId,UUID ownerId,
            UUID requestedTenantId,BigDecimal amount,String notes) {
        OtherCharge charge = otherChargeRepository.findById(chargeId)
                .orElseThrow(() -> new IllegalArgumentException("Charge not found"));

        if (!charge.getOwner().getUserId().equals(ownerId)) {
            throw new AccessDeniedException("Not authorized to collect payment for this charge");
        }

        UUID tenantId = getTenantId(charge,requestedTenantId);

        recordOtherChargeCashPayment(
                chargeId,
                tenantId,
                amount,
                ownerId,
                notes != null ? notes : "Cash payment collected by owner"
        );
    }

//  Record cash payment for an other charge installment (Owner collection)
    @Transactional
    public void collectOtherChargeInstallmentCashPaymentByOwner(UUID installmentId,UUID ownerId,
            UUID tenantId,BigDecimal amount,String notes) {
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant ID is required for installment payments");
        }

        OtherChargeInstallment installment = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Installment not found"));

        if (!installment.getOtherCharge().getOwner().getUserId().equals(ownerId)) {
            throw new AccessDeniedException("Not authorized to collect payment for this installment");
        }
        if (!installment.getTenant().getUserId().equals(tenantId)) {
            throw new IllegalArgumentException("Tenant does not match this installment");
        }

        recordOtherChargeInstallmentCashPayment(
                installmentId,
                amount,
                tenantId,
                notes != null ? notes : "Cash payment collected by owner"
        );
    }

//  use by settelment service
    public BigDecimal calculateOutstandingCharge(UUID tenantId){
        Collection<PaymentStatus> statuses = Arrays.asList(PaymentStatus.PENDING, PaymentStatus.OVERDUE);
        List<OtherChargePayment> charges = otherChargePaymentRepository.findByTenantIdAndStatusIn(tenantId,statuses);

        return charges.stream() .map(charge -> charge.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    public List<OtherChargePayment> getOutstandingCharge(UUID tenantId){
        Collection<PaymentStatus> statuses = Arrays.asList(PaymentStatus.PENDING, PaymentStatus.OVERDUE);
        List<OtherChargePayment> charges = otherChargePaymentRepository.findByTenantIdAndStatusIn(tenantId,statuses);
        return charges;
    }

//  use by tenant controller to pay other charge
    public String payOtherChargeInstallment(UUID installmentId, OtherChargePaymentRequest request,UUID tenantId) {

        // Validate OTP for cash payments
        if (PaymentMode.CASH.equals(request.paymentMode())) {
            if (request.otp() == null || request.otp().trim().isEmpty()) {
                throw new IllegalArgumentException("OTP is required for cash payments");
            }

            // For installments, we verify OTP against the parent charge ID
            // We need to get the charge ID from the installment
            boolean otpValid = cashPaymentOtpService.verifyOtherChargeOtp(installmentId.toString(), request.otp());
            if (!otpValid) {
                throw new IllegalArgumentException("Invalid or expired OTP");
            }
        }

        // Process the installment payment
        if (PaymentMode.CASH.equals(request.paymentMode())) {
            // For cash payments, record directly
            // The service method will get the owner ID from the installment's parent charge
            recordOtherChargeInstallmentCashPayment(
                    installmentId,
                    request.amount(),
                    tenantId, // Pass tenant ID, service will get owner ID from installment
                    "Cash payment with OTP verification"
            );
        } else {
            // For online payments, this would go through Razorpay flow
            throw new IllegalArgumentException("Online payments not yet implemented for other charge installments");
        }
        return "Installment payment processed successfully";
    }
    public String payOtherCharge(OtherChargePaymentRequest request,UUID tenantId,UUID chargeId)
    {
        OtherChargeResponse charge = otherChargeService.getChargeByIdForTenant(chargeId, tenantId);
        UUID ownerId = charge.getOwnerId(); // Assuming this field exists in the response

        // Validate OTP for cash payments
        if (PaymentMode.CASH.equals(request.paymentMode())) {
            if (request.otp() == null || request.otp().trim().isEmpty()) {
                return "OTP is required for cash payments";
            }

            boolean otpValid = cashPaymentOtpService.verifyOtherChargeOtp(chargeId.toString(), request.otp());
            if (!otpValid) {
                return "Invalid or expired OTP";
            }
        }

        // Process the payment
        if (PaymentMode.CASH.equals(request.paymentMode())) {
            // For cash payments, record directly
            recordOtherChargeCashPayment(
                    chargeId,
                    tenantId,
                    request.amount(),
                    ownerId, // Use the actual owner ID from the charge
                    "Cash payment with OTP verification"
            );
        } else {
            // For online payments, this would go through Razorpay flow
            // Implementation would be similar to installment payments
            return "Online payments not yet implemented for other charges";
        }

        return "Payment processed successfully";
    }


    public void finalizeOtherChargesOnSettlement(UUID tenantId, LocalDate settlementDate) {
        User tenant = userRepository.findById(tenantId).orElse(null);
        if (tenant == null) return;

        // ── OtherCharge rows (tenant-specific, not yet fully paid) ──
        List<OtherCharge> openCharges = otherChargeRepository
                .findByTenantAndPaymentStatusIn(tenant,
                        Arrays.asList(PaymentStatus.PENDING, PaymentStatus.OVERDUE));

        List<OtherCharge> chargesToUpdate = new ArrayList<>();
        for (OtherCharge charge : openCharges) {
            // Only touch non-terminal charges
            if (charge.getPaymentStatus() == PaymentStatus.COMPLETED
                    || charge.getPaymentStatus() == PaymentStatus.CANCELLED) {
                continue;
            }
            // All open charges for this tenant are cancelled when the tenancy settles
            charge.setPaymentStatus(PaymentStatus.CANCELLED);
            chargesToUpdate.add(charge);
            log.debug("OtherCharge '{}' (id={}) cancelled on settlement",
                    charge.getChargeName(), charge.getChargeId());
        }
        if (!chargesToUpdate.isEmpty()) {
            otherChargeRepository.saveAll(chargesToUpdate);
            log.info("Finalised {} other charge(s) for tenant {}", chargesToUpdate.size(), tenantId);
        }

        // ── OtherChargePayment share rows (for room-split charges) ──
        List<com.krunity.HostelManagment.model.OtherChargePayment> openPaymentShares =
                getOutstandingCharge(tenantId);

        List<com.krunity.HostelManagment.model.OtherChargePayment> sharesToUpdate = new ArrayList<>();
        for (com.krunity.HostelManagment.model.OtherChargePayment share : openPaymentShares) {
            if (share.getStatus() == PaymentStatus.COMPLETED
                    || share.getStatus() == PaymentStatus.CANCELLED) {
                continue;
            }
            share.setStatus(PaymentStatus.CANCELLED);
            sharesToUpdate.add(share);
            log.debug("OtherChargePayment share (id={}) cancelled on settlement", share.getPaymentId());
        }
        if (!sharesToUpdate.isEmpty()) {
            otherChargePaymentRepository.saveAll(sharesToUpdate);
            log.info("Finalised {} other-charge payment share(s) for tenant {}",
                    sharesToUpdate.size(), tenantId);
        }
    }
}