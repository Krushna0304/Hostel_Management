
package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.enums.*;
import com.krunity.HostelManagment.exception.UnauthorizedException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import com.krunity.HostelManagment.util.ApplicationContext;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExistingTenantOnboardingService {

    private final HostelService hostelService;
    private final RoomAgreementPlanService roomAgreementPlanService;
    private final UserService userService;

    private final AgreementRepository agreementRepository;
    private final TenantPaymentPlanRepository paymentPlanRepository;
    private final TransactionRepository transactionRepository;

    private final PaymentScheduleService paymentScheduleService;
    private final ExistingTenantBatchValidator batchValidator;
    private final ExistingTenantProvisioningService provisioningService;

    private final Clock clock;

    @Transactional(rollbackFor = Exception.class)
    public ExistingTenantOnboardingResponse onboardExistingTenants(
            ExistingTenantOnboardingRequest request) {

        validateRequest(request);

        User owner = requireAuthenticatedOwner();

        validateAgreementType(request);

        Hostel hostel = hostelService.findByHostelIdAndOwnerUserId(
                request.getHostelId(),
                owner.getUserId()
        );

        RoomAgreementPlan plan =
                roomAgreementPlanService.getPlanById(request.getPlanId());

        validatePlan(plan, owner);

        // Validate the complete batch before creating any records.
        Map<Integer, Room> resolvedRooms =
                batchValidator.validateExistingTenantBatch(request, hostel, plan);

        Instant onboardingTime = clock.instant();

        List<ExistingTenantOnboardingResponse.Result> results =
                new ArrayList<>(request.getTenants().size());

        for (int index = 0; index < request.getTenants().size(); index++) {

            ExistingTenantOnboardingRequest.TenantRow row =
                    request.getTenants().get(index);

            Room room = resolvedRooms.get(index);

            if (room == null) {
                throw new IllegalStateException(
                        "Room resolution failed for tenant row " + (index + 1)
                );
            }

            ExistingTenantOnboardingResponse.Result result =
                    onboardSingleTenant(
                            row,
                            room,
                            owner,
                            plan,
                            onboardingTime
                    );

            results.add(result);
        }

        // Mark the plan only after successful processing.
        roomAgreementPlanService.markPlanAsInUse(plan.getId());

        log.info(
                "Existing tenant onboarding completed. OwnerId={}, HostelId={}, TenantCount={}",
                owner.getUserId(),
                hostel.getHostelId(),
                results.size()
        );

        return new ExistingTenantOnboardingResponse(
                results.size(),
                results
        );
    }


    private ExistingTenantOnboardingResponse.Result onboardSingleTenant(
            ExistingTenantOnboardingRequest.TenantRow row,
            Room room,
            User owner,
            RoomAgreementPlan plan,
            Instant onboardingTime) {

        String username = provisioningService.generateUsername(
                row.getName(),
                row.getPhoneNumber()
        );

        String temporaryPassword =
                provisioningService.generateTemporaryPassword();

        // 1. Create tenant account.
        User tenant = provisioningService.createTenant(
                row,
                username,
                temporaryPassword
        );

        // 2. Create active agreement.
        Agreement agreement = provisioningService.createActiveAgreement(
                tenant,
                room,
                owner,
                plan,
                row,
                onboardingTime
        );

        // 3. Create tenant payment plan.
        TenantPaymentPlan paymentPlan =
                provisioningService.createPaymentPlan(agreement, tenant);

        // 4. Preserve existing onboarding marker behavior.
        Transaction onboardingMarker =
                provisioningService.createOnboardingMarker(
                        paymentPlan,
                        tenant,
                        owner
                );

        // 5. Create room allotment.
        provisioningService.createRoomAllotment(
                agreement,
                tenant,
                paymentPlan,
                onboardingMarker
        );

        // 6. Generate the onboarding payment schedule.
        paymentScheduleService.generateOnboardingSchedule(
                paymentPlan,
                plan
        );

        // 7. Return the existing response contract.
        return new ExistingTenantOnboardingResponse.Result(
                row.getName(),
                username,
                temporaryPassword,
                room.getRoomNumber(),
                agreement.getStatus().name(),
                "GENERATED"
        );
    }

    private User requireAuthenticatedOwner() {

        User owner = ApplicationContext.getUser();

        if (owner == null) {
            throw new UnauthorizedException(
                    "An authenticated owner is required"
            );
        }

        return owner;
    }

    private void validateRequest(ExistingTenantOnboardingRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Onboarding request is required"
            );
        }

        if (request.getHostelId() == null) {
            throw new IllegalArgumentException(
                    "Hostel ID is required"
            );
        }

        if (request.getPlanId() == null) {
            throw new IllegalArgumentException(
                    "Plan ID is required"
            );
        }

        if (request.getTenants() == null || request.getTenants().isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one tenant is required"
            );
        }
    }

    private void validateAgreementType(
            ExistingTenantOnboardingRequest request) {

        String type = request.getAgreementType();

        if (!"PG_ROOM".equalsIgnoreCase(type)
                && !"ROOM".equalsIgnoreCase(type)) {

            throw new IllegalArgumentException(
                    "Existing tenant onboarding currently supports room agreements only"
            );
        }
    }

    private void validatePlan(RoomAgreementPlan plan, User owner) {

        if (plan == null) {
            throw new IllegalArgumentException(
                    "Selected plan is required"
            );
        }

        if (!Boolean.TRUE.equals(plan.getIsActive())) {
            throw new IllegalArgumentException(
                    "Selected plan is inactive"
            );
        }

        if (plan.getOwnerId() != null
                && !plan.getOwnerId().equals(owner.getUserId())) {

            throw new UnauthorizedException(
                    "Selected plan does not belong to this owner"
            );
        }

        if (plan.getPlanType() != null
                && !"PG_ROOM".equalsIgnoreCase(plan.getPlanType())) {

            throw new IllegalArgumentException(
                    "Selected plan is not a room agreement plan"
            );
        }
    }
}
