
package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.enums.*;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ExistingTenantProvisioningService {

    private final UserService userService;
    private final AgreementRepository agreementRepository;
    private final TenantPaymentPlanRepository paymentPlanRepository;
    private final TransactionRepository transactionRepository;
    private final PaymentTypeRepository paymentTypeRepository;

    private final PaymentCalculationService paymentCalculationService;
    private final RoomAvailabilityService roomAvailabilityService;

    private final RoomAllotmentRepository roomAllotmentRepository;

    private final Clock clock;

    public User createTenant(
            ExistingTenantOnboardingRequest.TenantRow row,
            String username,
            String temporaryPassword) {

        CreateUserRequest request = CreateUserRequest.builder()
                .displayName(row.getName().trim())
                .username(username)
                .phoneNumber(normalizePhone(row.getPhoneNumber()))
                .password(temporaryPassword)
                .role("TENANT")
                .build();

        userService.createUser(request);

        // Retain the current UserService contract.
        // Prefer createUserAndReturn() when you update UserService.
        return userService.getUserEntityByUsername(username);
    }

    public Agreement createActiveAgreement(
            User tenant,
            Room room,
            User owner,
            RoomAgreementPlan plan,
            ExistingTenantOnboardingRequest.TenantRow row,
            Instant onboardingTime) {

        Agreement agreement = Agreement.builder()
                .type(AgreementType.PG_ROOM)
                .status(AgreementStatus.ACTIVE)
                .userId(tenant.getUserId())
                .roomId(room.getRoomId())
                .ownerId(owner.getUserId())
                .planId(plan.getId())
                .planSnapshot(plan)
                .startDate(row.getStartDate())
                .endDate(row.getEndDate())
                .createdAt(onboardingTime)
                .activatedAt(onboardingTime)
                .qrUsed(true)
                .isAccepted(true)
                .rent(
                        plan.getRentDetails() == null
                                ? null
                                : plan.getRentDetails().getMonthlyRent()
                )
                .build();

        return agreementRepository.save(agreement);
    }

    public TenantPaymentPlan createPaymentPlan(
            Agreement agreement,
            User tenant) {

        PaymentCalculationService.PaymentBreakdown breakdown =
                paymentCalculationService.calculatePaymentBreakdown(
                        agreement.getPlanSnapshot()
                );

        TenantPaymentPlan paymentPlan = new TenantPaymentPlan();

        paymentPlan.setTenant(tenant);
        paymentPlan.setPaymentType(resolvePaymentType(agreement));
        paymentPlan.setTenantPlanId(
                buildTenantPlanId(agreement, tenant)
        );
        paymentPlan.setAgreementId(agreement.getId());
        paymentPlan.setPaymentFrequency(resolvePaymentFrequency(agreement));
        paymentPlan.setDepositAmount(
                breakdown.getAgreementTimeRefundable().longValue()
        );
        paymentPlan.setInstallmentAmount(
                resolveInstallmentAmount(agreement, breakdown)
        );
        paymentPlan.setStartDate(agreement.getStartDate());
        paymentPlan.setPendingInstallments(
                resolvePendingInstallments(agreement)
        );
        paymentPlan.setActive(true);

        return paymentPlanRepository.save(paymentPlan);
    }

    public Transaction createOnboardingMarker(
            TenantPaymentPlan paymentPlan,
            User tenant,
            User owner) {

        return transactionRepository.save(
                Transaction.builder()
                        .planId(paymentPlan)
                        .fromUser(tenant)
                        .toUser(owner)
                        .amount(0L)
                        .mode(TransactionMode.CASH)
                        .status(TransactionStatus.SCHEDULED)
                        .reason(
                                "Existing tenant onboarding - no activation payment"
                        )
                        .otpVerified(false)
                        .build()
        );
    }

    public void createRoomAllotment(
            Agreement agreement,
            User tenant,
            TenantPaymentPlan paymentPlan,
            Transaction onboardingMarker) {

        // Preserve existing PG_ROOM behavior.
        if (agreement.getType() != AgreementType.PG_ROOM) {
            return;
        }

        // Prevent duplicate allotment creation.
        if (roomAllotmentRepository.findByAgreementId(
                agreement.getId()
        ).isPresent()) {
            throw new IllegalStateException(
                    "Room allotment already exists for agreement "
                            + agreement.getId()
            );
        }

        Room room = roomAvailabilityService.getRoomById(
                agreement.getRoomId()
        );

        roomAvailabilityService.validateRoomHasBeds(
                room.getRoomId(),
                agreement.getStartDate(),
                agreement.getEndDate(),
                1
        );

        RoomAllotment allotment = RoomAllotment.builder()
                .room(room)
                .tenant(tenant)
                .agreementId(agreement.getId())
                .paymentPlanId(paymentPlan)
                .depositTransactionId(onboardingMarker)
                .startDate(agreement.getStartDate())
                .endDate(agreement.getEndDate())
                .roomAllotmentStatus(
                        resolveAllotmentStatus(agreement.getStartDate())
                )
                .noticePeriodMonths(
                        resolveNoticePeriodMonths(agreement.getPlanSnapshot())
                )
                .lastStatusChangedBy("SYSTEM")
                .lastStatusChangedAt(
                        java.time.LocalDateTime.ofInstant(
                                clock.instant(),
                                java.time.ZoneId.systemDefault()
                        )
                )
                .build();

        roomAllotmentRepository.save(allotment);
    }

    public String generateUsername(String name, String phone) {

        String normalizedName = name == null
                ? "tenant"
                : name.replaceAll("[^A-Za-z0-9]", "").toLowerCase();

        String prefix = (normalizedName + "xxxx").substring(0, 4);

        String digits = normalizePhone(phone);

        if (digits.length() < 4) {
            throw new IllegalArgumentException(
                    "A valid phone number is required to generate a username"
            );
        }

        String base = prefix
                + digits.substring(digits.length() - 4);

        String candidate = base;
        int suffix = 2;

        while (userService.existsByUsername(candidate)) {
            candidate = base + suffix++;
        }

        return candidate;
    }

    public String generateTemporaryPassword() {
        return "Onboard@" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 8);
    }

    private PaymentType resolvePaymentType(Agreement agreement) {

        String typeName = resolvePaymentFrequency(agreement).name();

        return paymentTypeRepository.findByTypeNameIgnoreCase(typeName)
                .orElseGet(() -> paymentTypeRepository.save(
                        PaymentType.builder()
                                .typeName(typeName)
                                .build()
                ));
    }

    private PaymentFrequency resolvePaymentFrequency(
            Agreement agreement) {

        if (agreement.getPlanSnapshot() != null
                && agreement.getPlanSnapshot().getPaymentModel() != null
                && agreement.getPlanSnapshot().getPaymentModel().getMode() != null) {

            return PaymentFrequency.valueOf(
                    agreement.getPlanSnapshot()
                            .getPaymentModel()
                            .getMode()
                            .trim()
                            .toUpperCase()
            );
        }

        return PaymentFrequency.MONTHLY;
    }

    private long resolveInstallmentAmount(
            Agreement agreement,
            PaymentCalculationService.PaymentBreakdown breakdown) {

        if (breakdown.getInstallmentAmount()
                .compareTo(BigDecimal.ZERO) > 0) {

            int monthsPerInstallment =
                    resolveMonthsPerInstallment(agreement.getPlanSnapshot());

            return breakdown.getInstallmentAmount()
                    .multiply(BigDecimal.valueOf(monthsPerInstallment))
                    .longValue();
        }

        if (agreement.getRent() != null) {
            return agreement.getRent().longValue();
        }

        throw new IllegalStateException(
                "Agreement rent is required to create a payment plan"
        );
    }

    private int resolvePendingInstallments(Agreement agreement) {

        RoomAgreementPlan plan = agreement.getPlanSnapshot();

        if (plan != null && plan.getDuration() != null) {

            if ("NOT_FIXED".equalsIgnoreCase(
                    plan.getDuration().getDurationType())) {

                Integer minimumStay =
                        plan.getDuration().getMinimumStayMonths();

                return minimumStay == null
                        ? 1
                        : Math.max(minimumStay, 1);
            }

            if (plan.getPaymentModel() != null
                    && plan.getPaymentModel().getInstallments() != null) {

                return Math.max(
                        plan.getPaymentModel().getInstallments(),
                        1
                );
            }

            if (plan.getDuration().getValue() != null) {
                return Math.max(plan.getDuration().getValue(), 1);
            }
        }

        return 12;
    }

    private int resolveMonthsPerInstallment(RoomAgreementPlan plan) {

        if (plan == null || plan.getDuration() == null) {
            return 1;
        }

        if ("NOT_FIXED".equalsIgnoreCase(
                plan.getDuration().getDurationType())) {
            return 1;
        }

        if (plan.getPaymentModel() != null
                && plan.getDuration().getValue() != null
                && plan.getPaymentModel().getInstallments() != null
                && plan.getPaymentModel().getInstallments() > 0) {

            return Math.max(
                    1,
                    (int) Math.ceil(
                            (double) plan.getDuration().getValue()
                                    / plan.getPaymentModel().getInstallments()
                    )
            );
        }

        return 1;
    }

    private Integer resolveNoticePeriodMonths(RoomAgreementPlan plan) {

        if (plan == null
                || plan.getAgreementCancellationRules() == null
                || plan.getAgreementCancellationRules()
                .getTenantCancellation() == null) {
            return null;
        }

        Integer days = plan.getAgreementCancellationRules()
                .getTenantCancellation()
                .getNoticePeriodDays();

        if (days == null || days <= 0) {
            return null;
        }

        return (int) Math.ceil(days / 30.0);
    }

    private RoomAllotmentStatus resolveAllotmentStatus(
            java.time.LocalDate startDate) {

        // Preserve the current onboarding behavior.
        return RoomAllotmentStatus.UPCOMING;
    }

    private String buildTenantPlanId(
            Agreement agreement,
            User tenant) {

        return "TPP-" + tenant.getUserId() + "-" + agreement.getId();
    }

    private String normalizePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("\\D", "");
    }
}
