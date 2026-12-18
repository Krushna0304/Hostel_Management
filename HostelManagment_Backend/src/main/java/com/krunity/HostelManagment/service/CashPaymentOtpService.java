package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.CashPaymentMethod;
import com.krunity.HostelManagment.exception.BadRequestException;
import com.krunity.HostelManagment.exception.ConflictException;
import com.krunity.HostelManagment.exception.UnauthorizedException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import com.krunity.HostelManagment.util.UtilClass;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

// Cash-payment OTP engine.

@Slf4j
@Service
@RequiredArgsConstructor
public class CashPaymentOtpService {

    private final CashPaymentOtpRepository otpRepository;
    private final PaymentOtpRepository paymentOtpRepository;

    private final PasswordEncoder passwordEncoder;
    private final ResourceResolver resourceResolver;
    private final CashPaymentSettingsService cashPaymentSettingsService;
    private final NotificationManagementService notificationManagementService;
    private final UserService userService;

    @Value("${app.isDev}")
    private boolean isDev;
    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    // ── Generic OTP engine ─────────────────────────────────────────────────────

    /**
     * Generates one OTP authorising every {@code requestId} for the given owner+method,
     * sends it to the owner, and returns a masked confirmation message. Passing several
     * request ids enables a single-OTP "pay all".
     */
    @Transactional
    public String generateAndSend(User owner, CashPaymentMethod method, List<String> requestIds) {
        return generateAndSend(owner, method, requestIds, null);
    }

    /** Issues an OTP for one centralized payment intent. */
    @Transactional
    public String generateAndSendForIntent(User confirmationRecipient, CashPaymentMethod method, UUID intentId) {
        return generateAndSend(confirmationRecipient, method, List.of(intentId.toString()), intentId);
    }

    private String generateAndSend(User owner, CashPaymentMethod method, List<String> requestIds, UUID intentId) {

        List<String> validatedRequestIds = validateRequestIds(requestIds);

        CashPaymentAllow config = cashPaymentSettingsService.getOrCreateConfig(owner.getUserId(), method);
        if (method.isOwnerConfigurable() && !Boolean.TRUE.equals(config.getIsAllowed())) {
            throw new ConflictException("Owner has not enabled cash payments for " + method.getDisplayName());
        }

        // Invalidate any outstanding authorizations for these requests to avoid stale OTPs.
        for (String requestId : validatedRequestIds) {
            List<PaymentOtp> outstanding = paymentOtpRepository.findByRequestIdAndUsedFalseOrderByCreatedAtDesc(requestId);
            for (PaymentOtp po : outstanding) {
                po.setUsed(true);
            }
            paymentOtpRepository.saveAll(outstanding);
        }

        String otp = generateOtp();
        CashPaymentOtp otpRow = otpRepository.save(CashPaymentOtp.builder()
                .otpHash(passwordEncoder.encode(otp))
                .ownerPhone(owner.getPhoneNumber())
                .paymentIntentId(intentId)
                .expiryTime(Instant.now().plus(OTP_EXPIRY_MINUTES, ChronoUnit.MINUTES))
                .build());

        for (String requestId : validatedRequestIds) {
            paymentOtpRepository.save(PaymentOtp.builder()
                    .otpId(otpRow.getOtpId())
                    .cpId(config.getCpId())
                    .requestId(requestId)
                    .used(false)
                    .build());
        }

        notificationManagementService.enqueueEnabledChannels(
                NotificationManagementService.CASH_PAYMENT_SMS_OTP,
                owner.getPhoneNumber(),
                java.util.Map.of("otp", otp, "expiryMinutes", String.valueOf(OTP_EXPIRY_MINUTES)),
                "cash-payment-sms-otp:" + otpRow.getOtpId());
        log.info(
                "Cash payment OTP notification queued for method: {}, request count: {}",
                method,
                validatedRequestIds.size()
        );
        return "OTP sent to owner's mobile number ending with ******" + maskPhoneNumber(owner.getPhoneNumber());
    }

    @Transactional
    public void cleanupExpiredOtps() {
        otpRepository.deleteByExpiryTimeBefore(Instant.now());
    }

    // ── Per-method wrappers (preserve existing call sites) ──────────────────────

    @Transactional
    public String generateAndSendAgreementOtp(String agreementId) {
        if(!userService.getLoggedInUserId().equals(resourceResolver.resolveAgreementTenant(agreementId).getUserId())){
            throw new UnauthorizedException("Access Denied");
        }

        User agreementOwner = resourceResolver.resolveAgreementOwner(agreementId);
        return generateAndSend(agreementOwner, CashPaymentMethod.AGREEMENT, List.of(agreementId));
    }

    @Transactional
    public boolean verifyAgreementOtp(String agreementId, String otp) {
        return verify(CashPaymentMethod.AGREEMENT, agreementId, otp);
    }

    @Transactional
    public String generateAndSendInstallmentOtp(String scheduleIdStr) {
        UUID scheduleId = UtilClass.parseUuid(scheduleIdStr,"Schedule ID");
        if(!userService.getLoggedInUserId().equals(resourceResolver.resolveInstallmentTenant(scheduleId).getUserId())){
            throw new UnauthorizedException("Access Denied");
        }
        User installmentOwner = resourceResolver.resolveInstallmentOwner(scheduleId);
        return generateAndSend(installmentOwner, CashPaymentMethod.INSTALLMENT, List.of(scheduleId.toString()));
    }

    @Transactional
    public boolean verifyInstallmentOtp(UUID scheduleId, String otp) {
        return verify(CashPaymentMethod.INSTALLMENT, scheduleId.toString(), otp);
    }

    @Transactional
    public String generateAndSendOtherChargeOtp(String chargeIdStr) {
        UUID chargeId = UtilClass.parseUuid(chargeIdStr,"Other Charge ID");
        List<UUID> tenants = resourceResolver.resolveOtherChargeTenant(chargeId).stream().map(User::getUserId).toList();
        if(!tenants.contains(userService.getLoggedInUserId())){
            throw new UnauthorizedException("Access Denied");
        }

        User chargeOwner = resourceResolver.resolveOtherChargeOwner(chargeId);
        return generateAndSend(chargeOwner, CashPaymentMethod.OTHER_CHARGE, List.of(chargeId.toString()));
    }

    @Transactional
    public boolean verifyOtherChargeOtp(String chargeId, String otp) {
        return verify(CashPaymentMethod.OTHER_CHARGE, chargeId, otp);
    }

    @Transactional
    public String generateAndSendElectricityOtp(String billIdStr) {
        UUID billId = UtilClass.parseUuid(billIdStr,"Billing ID");

        List<UUID> tenants = resourceResolver.resolveElectricityBillTenants(billId).stream().map(User::getUserId).toList();
        if(!tenants.contains(userService.getLoggedInUserId())){
            throw new UnauthorizedException("Access Denied");
        }

        User billOwner = resourceResolver.resolveElectricityBillOwner(billId);
        return generateAndSend(billOwner, CashPaymentMethod.ELECTRICITY_BILL, List.of(billId.toString()));
    }

    @Transactional
    public boolean verifyElectricityOtp(UUID billId, String otp) {
        return verify(CashPaymentMethod.ELECTRICITY_BILL, billId.toString(), otp);
    }

    @Transactional
    public String generateAndSendSettlementOtp(String settlementIdStr) {

        UUID settlementId = UtilClass.parseUuid(settlementIdStr,"Settlement ID");
        if(!userService.getLoggedInUserId().equals(resourceResolver.resolveSettlementTenant(settlementId).getUserId())){
            throw new UnauthorizedException("Access Denied");
        }

        User settlementOwner = resourceResolver.resolveSettlementOwner(settlementId);
        return generateAndSend(settlementOwner, CashPaymentMethod.SETTLEMENT, List.of(settlementId.toString()));
    }

    @Transactional
    public boolean verifySettlementOtp(String settlementId, String otp) {
        return verify(CashPaymentMethod.SETTLEMENT, settlementId, otp);
    }

    /** Consumes the OTP that authorizes a central payment intent. */
    @Transactional
    public boolean verifyIntentOtp(CashPaymentMethod method, UUID intentId, String otp) {
        return verify(method, intentId.toString(), otp);
    }

    // ── helpers ─────────────────────────────────────────────────────────────────

    /**
     * Verifies an OTP for a single request and consumes that authorization. The same
     * OTP can still be used to verify the other requests it was issued for.
     */
    private boolean verify(CashPaymentMethod method, String requestId, String otp) {
        if (otp == null || otp.isBlank()) {
            throw new ConflictException("Invalid or expired OTP. Please request a new OTP.");
        }

        List<CashPaymentOtpCandidate> candidates = paymentOtpRepository.findVerificationCandidates(
                requestId,
                method.name(),
                Instant.now()
        );

        for (CashPaymentOtpCandidate candidate : candidates) {
            if (passwordEncoder.matches(otp, candidate.otpHash())
                    && paymentOtpRepository.markUsedIfUnused(candidate.paymentOtpId()) == 1) {
                log.info("Verified {} OTP for request {}", method, requestId);
                return true;
            }
        }

        log.warn("No valid {} OTP for request {}", method, requestId);
        throw new ConflictException("Invalid or expired OTP. Please request a new OTP.");
    }


    private String generateOtp() {
        log.info("Generating OTP (dev mode: {})", isDev);
        return isDev? String.valueOf(123456): String.valueOf(100000 + RANDOM.nextInt(900000)); // 6-digit
    }

    private String maskPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.length() < 4) {
            return "****";
        }
        return phoneNumber.substring(phoneNumber.length() - 4);
    }

    private List<String> validateRequestIds(List<String> requestIds) {

        if (requestIds == null || requestIds.isEmpty()) {
            throw new BadRequestException(
                    "At least one payment request is required"
            );
        }

        if (requestIds.stream().anyMatch(
                id -> id == null || id.isBlank()
        )) {
            throw new BadRequestException(
                    "Payment request IDs cannot be null or blank"
            );
        }

        return requestIds.stream()
                .distinct()
                .toList();
    }
}
