package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.Mapper.TransactionMapper;
import com.krunity.HostelManagment.dto.CreateOrderRequest;
import com.krunity.HostelManagment.dto.CreateOrderResponse;
import com.krunity.HostelManagment.dto.RefundRequest;
import com.krunity.HostelManagment.dto.RefundResponse;
import com.krunity.HostelManagment.dto.TransactionHistoryResponse;
import com.krunity.HostelManagment.dto.VerifyPaymentRequest;
import com.krunity.HostelManagment.dto.VerifyPaymentResponse;
import com.krunity.HostelManagment.dto.VerifySubscriptionPaymentRequest;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.Agreement;
import com.krunity.HostelManagment.model.ExtendAllotmentRequest;
import com.krunity.HostelManagment.model.PaymentRequestSchedule;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import com.krunity.HostelManagment.model.SubscriptionPayment;
import com.krunity.HostelManagment.model.TenantPaymentPlan;
import com.krunity.HostelManagment.repository.AgreementRepository;
import com.krunity.HostelManagment.repository.ExtendAllotmentRequestRepository;
import com.krunity.HostelManagment.repository.PaymentRequestScheduleRepository;
import com.krunity.HostelManagment.repository.SubscriptionPlanVersionRepository;
import com.krunity.HostelManagment.repository.SubscriptionPaymentRepository;
import com.krunity.HostelManagment.enums.PaymentStatus;
import com.krunity.HostelManagment.repository.TransactionRepository;
import com.razorpay.RazorpayException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

import com.krunity.HostelManagment.util.ApplicationContext;
import com.krunity.HostelManagment.model.Transaction;
import com.krunity.HostelManagment.model.User;

import java.util.List;

/**
 * PaymentService — Business logic layer for payments.
 *
 * Now supports "Bring Your Own Razorpay" model where each owner has their own credentials.
 * Dynamically creates payment gateway instances based on owner configuration.
 */
@Slf4j
@Service
public class PaymentService {

    @Autowired
    private TransactionRepository transactionRepository;

    private final PaymentGateway defaultPaymentGateway;

    @Autowired
    private OwnerRazorpayService ownerRazorpayService;

    @Autowired
    private AgreementRepository agreementRepository;

    @Autowired
    private PaymentRequestScheduleRepository scheduleRepository;

    @Autowired
    private SubscriptionPlanVersionRepository subscriptionPlanVersionRepository;

    @Autowired
    private SubscriptionPaymentRepository subscriptionPaymentRepository;

    @Autowired
    private ExtendAllotmentRequestRepository extendAllotmentRequestRepository;

    @Autowired
    private PaymentCalculationService paymentCalculationService;

    // Constructor injection — SOLID: Dependency Inversion Principle
    public PaymentService(PaymentGateway paymentGateway) {
        this.defaultPaymentGateway = paymentGateway;
        log.info("PaymentService initialized with default provider: {}", paymentGateway.getProviderName());
    }

    /**
     * Get payment gateway for a specific owner.
     * If owner has configured their own Razorpay, use that.
     * Otherwise, fall back to default gateway.
     */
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
            log.warn("Owner {} has no Razorpay configuration, using default gateway", ownerId);
            return defaultPaymentGateway;
        } catch (RazorpayException e) {
            log.error("Failed to initialize Razorpay gateway for owner {}: {}", ownerId, e.getMessage());
            throw new RuntimeException("Failed to initialize payment gateway: " + e.getMessage(), e);
        }
    }

    /**
     * Creates a payment order for agreement activation.
     * Amount is in rupees — converted to paise internally.
     * Uses owner-specific Razorpay credentials.
     */
    public CreateOrderResponse createAgreementPaymentOrder(String agreementId, String activationToken, String currency) {
        log.info("Creating payment order for agreement activation: {}", agreementId);

        // Get agreement to identify owner
        Agreement agreement = agreementRepository.findById(agreementId)
                .orElseThrow(() -> new NotFoundException("Agreement not found: " + agreementId));
        if (!agreementId.equals(agreement.getId()) || agreement.getQrToken() == null
                || !agreement.getQrToken().equals(activationToken) || Boolean.TRUE.equals(agreement.getQrUsed())
                || agreement.getQrExpiry() == null || agreement.getQrExpiry().isBefore(java.time.Instant.now())) {
            throw new IllegalArgumentException("The agreement activation link is invalid or has expired");
        }
        if (agreement.getStatus() != com.krunity.HostelManagment.enums.AgreementStatus.PENDING_TENANT_ACTION) {
            throw new IllegalStateException("This agreement is not awaiting tenant activation");
        }
        long amountInRupees = activationPayableAmount(agreement);
        if (amountInRupees <= 0) throw new IllegalStateException("This agreement has no payable activation amount");

        UUID ownerId = agreement.getOwnerId();
        if (ownerId == null) {
            throw new IllegalStateException("Agreement has no owner assigned");
        }

        log.info("Using Razorpay credentials for owner: {}", ownerId);

        // Get owner-specific payment gateway
        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);

        // Shorten receipt ID to fit Razorpay's 40 character limit
        // Agreement IDs can be long, so we take a safe substring
        String shortId = agreementId.length() > 35 ? agreementId.substring(0, 35) : agreementId;
        
        CreateOrderRequest request = CreateOrderRequest.builder()
                .amount(amountInRupees * 100)  // Convert to paise
                .currency(currency != null ? currency : "INR")
                .receiptId("AGR-" + shortId)  // AGR- prefix + up to 35 chars = max 39 chars
                .description("Agreement activation payment for " + agreementId)
                .build();

        return gateway.createOrder(request);
    }

    private long activationPayableAmount(Agreement agreement) {
        java.math.BigDecimal amount = extendAllotmentRequestRepository.findByNewAgreementId(agreement.getId())
                .map(ExtendAllotmentRequest::getTotalAmount).orElse(null);
        if (amount == null) {
            PaymentCalculationService.PaymentBreakdown breakdown = paymentCalculationService
                    .calculatePaymentBreakdown(agreement.getPlanSnapshot());
            amount = breakdown.getTotalAgreementTime().add(breakdown.getInstallmentAmount());
        }
        if (amount.signum() == 0) {
            amount = valueOrZero(agreement.getRent()).add(valueOrZero(agreement.getDeposit()))
                    .add(valueOrZero(agreement.getCleaningCharges()));
        }
        return amount.longValueExact();
    }

    private java.math.BigDecimal valueOrZero(java.math.BigDecimal amount) {
        return amount == null ? java.math.BigDecimal.ZERO : amount;
    }

    /**
     * Creates a payment order for installment payment.
     * Amount is in rupees — converted to paise internally.
     * Uses owner-specific Razorpay credentials.
     */
    public CreateOrderResponse createInstallmentPaymentOrder(String scheduleId, long amountInRupees, String currency) {
        log.info("Creating payment order for installment: {} amount: ₹{}", scheduleId, amountInRupees);

        // Get schedule to identify owner via agreement
        PaymentRequestSchedule schedule = scheduleRepository.findById(UUID.fromString(scheduleId))
                .orElseThrow(() -> new NotFoundException("Payment schedule not found: " + scheduleId));

        TenantPaymentPlan plan = schedule.getTenantPaymentPlan();
        String agreementId = plan.getAgreementId();
        
        if (agreementId == null) {
            throw new IllegalStateException("Payment plan has no agreement assigned");
        }

        Agreement agreement = agreementRepository.findById(agreementId)
                .orElseThrow(() -> new NotFoundException("Agreement not found: " + agreementId));

        UUID ownerId = agreement.getOwnerId();
        if (ownerId == null) {
            throw new IllegalStateException("Agreement has no owner assigned");
        }

        log.info("Using Razorpay credentials for owner: {}", ownerId);

        // Get owner-specific payment gateway
        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);

        // Shorten receipt ID to fit Razorpay's 40 character limit
        // Use last 32 chars of UUID (remove hyphens for compactness)
        String shortId = scheduleId.replace("-", "").substring(0, 32);
        
        CreateOrderRequest request = CreateOrderRequest.builder()
                .amount(amountInRupees * 100)  // Convert to paise
                .currency(currency != null ? currency : "INR")
                .receiptId("I-" + shortId)  // I- prefix + 32 chars = 34 chars total
                .description("Installment payment for " + scheduleId)
                .build();

        return gateway.createOrder(request);
    }

    /**
     * Creates a payment order for settlement payment.
     * Amount is in rupees — converted to paise internally.
     * Uses owner-specific Razorpay credentials.
     */
    public CreateOrderResponse createSettlementPaymentOrder(UUID settlementId, long amountInRupees, String currency) {
        log.info("Creating payment order for settlement: {} amount: ₹{}", settlementId, amountInRupees);

        // For settlement payments, we need to get the owner from the settlement
        // We'll need to inject SettlementService or SettlementRepository to get the settlement details
        // For now, let's use a simple approach and get it via the settlement service
        
        // Get settlement to identify owner via agreement
        // Note: This requires adding SettlementRepository dependency
        
        // For now, use default gateway - this should be updated to use owner-specific gateway
        // when we have access to settlement details
        PaymentGateway gateway = defaultPaymentGateway;

        // Shorten receipt ID to fit Razorpay's 40 character limit
        String shortId = settlementId.toString().replace("-", "").substring(0, 32);
        
        CreateOrderRequest request = CreateOrderRequest.builder()
                .amount(amountInRupees * 100)  // Convert to paise
                .currency(currency != null ? currency : "INR")
                .receiptId("S-" + shortId)  // S- prefix + 32 chars = 34 chars total
                .description("Settlement payment for " + settlementId)
                .build();

        return gateway.createOrder(request);
    }

    /**
     * Verifies payment after frontend completes the Razorpay checkout.
     * Uses owner-specific credentials for verification.
     */
    public VerifyPaymentResponse verifyAgreementPayment(VerifyPaymentRequest request) {
        log.info("Verifying payment for agreement: {} orderId: {}", request.getAgreementId(), request.getOrderId());
        
        // Get agreement to identify owner
        Agreement agreement = agreementRepository.findById(request.getAgreementId())
                .orElseThrow(() -> new NotFoundException("Agreement not found: " + request.getAgreementId()));

        UUID ownerId = agreement.getOwnerId();
        if (ownerId == null) {
            throw new IllegalStateException("Agreement has no owner assigned");
        }

        // Get owner-specific payment gateway
        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);
        
        return gateway.verifyPayment(request);
    }

    /**
     * Verifies installment payment after frontend completes the checkout.
     * Uses owner-specific credentials for verification.
     */
    public VerifyPaymentResponse verifyInstallmentPayment(VerifyPaymentRequest request) {
        log.info("Verifying installment payment orderId: {}", request.getOrderId());
        
        // For installment payments, we need to get the owner from the schedule
        // The scheduleId should be passed in the request
        if (request.getScheduleId() == null) {
            throw new IllegalArgumentException("scheduleId is required for installment payment verification");
        }

        PaymentRequestSchedule schedule = scheduleRepository.findById(UUID.fromString(request.getScheduleId()))
                .orElseThrow(() -> new NotFoundException("Payment schedule not found: " + request.getScheduleId()));

        TenantPaymentPlan plan = schedule.getTenantPaymentPlan();
        String agreementId = plan.getAgreementId();
        
        if (agreementId == null) {
            throw new IllegalStateException("Payment plan has no agreement assigned");
        }

        Agreement agreement = agreementRepository.findById(agreementId)
                .orElseThrow(() -> new NotFoundException("Agreement not found: " + agreementId));

        UUID ownerId = agreement.getOwnerId();
        if (ownerId == null) {
            throw new IllegalStateException("Agreement has no owner assigned");
        }

        // Get owner-specific payment gateway
        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);
        
        return gateway.verifyPayment(request);
    }

    /**
     * Initiates a refund for a payment.
     * Note: For owner-specific refunds, you need to pass the ownerId.
     * This method uses the default gateway for backward compatibility.
     */
    public RefundResponse refundPayment(String paymentId, long amountInRupees, String reason) {
        log.info("Initiating refund for paymentId: {} amount: ₹{}", paymentId, amountInRupees);

        SubscriptionPayment payment = subscriptionPaymentRepository.findByPaymentReference(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Only recorded platform subscription payments can be refunded here"));
        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new IllegalStateException("Only completed platform subscription payments can be refunded");
        }
        if (payment.getAmount().compareTo(BigDecimal.valueOf(amountInRupees)) != 0) {
            throw new IllegalArgumentException("Partial refunds are not supported until a refund ledger is available");
        }

        RefundRequest request = RefundRequest.builder()
                .paymentId(paymentId)
                .amount(amountInRupees * 100)  // Convert to paise
                .reason(reason)
                .build();

        RefundResponse response = defaultPaymentGateway.refund(request);
        payment.setStatus(PaymentStatus.REFUNDED);
        subscriptionPaymentRepository.save(payment);
        return response;
    }

    /** Refunds the complete, unused payment for a cancelled future subscription transition. */
    public RefundResponse refundSubscriptionTransitionPayment(SubscriptionPayment payment, String reason) {
        if (payment == null || payment.getStatus() != PaymentStatus.COMPLETED || payment.getPaymentReference() == null) {
            throw new IllegalStateException("Only a completed subscription transition payment can be refunded");
        }
        RefundRequest request = RefundRequest.builder()
                .paymentId(payment.getPaymentReference())
                .amount(payment.getAmount().movePointRight(2).longValueExact())
                .reason(reason)
                .build();
        RefundResponse response = defaultPaymentGateway.refund(request);
        payment.setStatus(PaymentStatus.REFUNDED);
        subscriptionPaymentRepository.save(payment);
        return response;
    }

    /**
     * Initiates a refund for a payment using owner-specific credentials.
     */
    public RefundResponse refundPaymentForOwner(UUID ownerId, String paymentId, long amountInRupees, String reason) {
        log.info("Initiating refund for owner {} paymentId: {} amount: ₹{}", ownerId, paymentId, amountInRupees);

        PaymentGateway gateway = getPaymentGatewayForOwner(ownerId);

        RefundRequest request = RefundRequest.builder()
                .paymentId(paymentId)
                .amount(amountInRupees * 100)  // Convert to paise
                .reason(reason)
                .build();

        return gateway.refund(request);
    }

    public String getActiveProvider() {
        return defaultPaymentGateway.getProviderName();
    }

    public List<TransactionHistoryResponse>  getMyHistory() throws Exception{

            User currentUser = ApplicationContext.getUser();
            UUID userId = currentUser.getUserId();

            List<Transaction> transactions = transactionRepository.findAllByUserId(userId);

            List<TransactionHistoryResponse> response = transactions.stream()
                    .map(tx -> TransactionMapper.mapToResponse(tx, userId))
                    .toList();

            return response;
    }

    /**
     * Creates a payment order for subscription purchase
     * Amount is in rupees — converted to paise internally
     * Uses ADMIN's Razorpay credentials (SaaS platform fee, not owner business)
     */
    public CreateOrderResponse createSubscriptionPaymentOrder(long amountInRupees, String currency, UUID ownerId, UUID versionId) {
        log.info("Creating payment order for subscription - ownerId: {}, versionId: {}, amount: ₹{}", 
                 ownerId, versionId, amountInRupees);

        // Use ADMIN's payment gateway for subscription platform fees
        // (not owner's Razorpay - that's for tenant payments only)
        PaymentGateway gateway = defaultPaymentGateway;

        // Build receipt ID: "SUB-" + first 32 chars of versionId (hyphens removed)
        String shortId = versionId.toString().replace("-", "").substring(0, 32);
        
        CreateOrderRequest request = CreateOrderRequest.builder()
                .amount(amountInRupees * 100)  // Convert to paise
                .currency(currency != null ? currency : "INR")
                .receiptId("SUB-" + shortId)  // SUB- prefix + 32 chars = 36 chars total
                .description("Krunity platform subscription payment for version: " + versionId)
                .build();

        return gateway.createOrder(request);
    }

    /** Creates a subscription order from an exact paise amount, used for prorated upgrades. */
    public CreateOrderResponse createSubscriptionPaymentOrderInPaise(
            long amountInPaise, String currency, UUID ownerId, UUID versionId, UUID transitionId
    ) {
        if (amountInPaise <= 0) {
            throw new IllegalArgumentException("Subscription payment amount must be greater than zero");
        }
        String receiptId = "SUBU-" + transitionId.toString().replace("-", "");
        CreateOrderRequest request = CreateOrderRequest.builder()
                .amount(amountInPaise)
                .currency(currency != null ? currency : "INR")
                .receiptId(receiptId)
                .description("Krunity prorated subscription upgrade for version: " + versionId)
                .build();
        return defaultPaymentGateway.createOrder(request);
    }

    /** Public checkout metadata for a previously-created platform subscription order. */
    public CreateOrderResponse resumeSubscriptionPaymentOrder(String orderId, long amountInPaise, String currency, String receiptId) {
        return CreateOrderResponse.builder()
                .orderId(orderId)
                .providerKey(defaultPaymentGateway.getPublicKey())
                .amount(amountInPaise)
                .currency(currency)
                .receiptId(receiptId)
                .provider(defaultPaymentGateway.getProviderName())
                .build();
    }

    /**
     * Verifies subscription payment after frontend completes the checkout
     * Uses ADMIN's Razorpay credentials (SaaS platform fee verification)
     */
    public VerifyPaymentResponse verifySubscriptionPayment(VerifySubscriptionPaymentRequest request, UUID ownerId) {
        log.info("Verifying subscription payment - ownerId: {}, orderId: {}, versionId: {}", 
                 ownerId, request.getOrderId(), request.getVersionId());

        // Fetch version to validate and get price
        SubscriptionPlanVersion version = subscriptionPlanVersionRepository.findById(request.getVersionId())
                .orElseThrow(() -> new NotFoundException("Subscription plan version not found: " + request.getVersionId()));

        long amountInRupees = BillingCyclePricing.priceFor(version, request.getBillingCycle()).longValue();

        // Use ADMIN's payment gateway for subscription platform fees verification
        // (not owner's Razorpay - that's for tenant payments only)
        PaymentGateway gateway = defaultPaymentGateway;

        // Build verify request
        VerifyPaymentRequest verifyRequest = new VerifyPaymentRequest();
        verifyRequest.setOrderId(request.getOrderId());
        verifyRequest.setPaymentId(request.getPaymentId());
        verifyRequest.setSignature(request.getSignature());

        VerifyPaymentResponse response = gateway.verifyPayment(verifyRequest);

        // If verified, call subscription payment service to activate subscription
        if (response.isVerified()) {
            log.info("Subscription payment verified successfully - ownerId: {}, paymentId: {}", ownerId, request.getPaymentId());
        }

        return response;
    }
}
