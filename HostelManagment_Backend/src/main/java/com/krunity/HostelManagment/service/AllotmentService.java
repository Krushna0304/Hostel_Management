package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.RoomAllotmentStatusResponse;
import com.krunity.HostelManagment.dto.SettlementResponseDto;
import com.krunity.HostelManagment.enums.AgreementType;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.ExtendAllotmentRequestRepository;
import com.krunity.HostelManagment.util.ApplicationContext;
import com.krunity.HostelManagment.enums.RoomAllotmentStatus;
import com.krunity.HostelManagment.exception.InvalidStatusTransitionException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.UnauthorizedException;
import com.krunity.HostelManagment.repository.RoomAllotmentRepository;
import com.krunity.HostelManagment.util.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AllotmentService {
    private final ExtendAllotmentRequestRepository extendRequestRepository;
    private final RoomAllotmentRepository roomAllotmentRepository;
    private final RoomAllotmentStatusTransitionValidator transitionValidator;
    private final NotificationService notificationService;
    private final RoomAvailabilityService roomAvailabilityService;

    // ─── Tenant marks arrival (UPCOMING → ACTIVE) ─────────────────────────────

    @Transactional
    public RoomAllotmentStatusResponse markArrival(UUID allotmentId, UUID tenantId) {
        RoomAllotment allotment = loadAndVerifyTenant(allotmentId, tenantId);

        transitionValidator.validate(allotment.getRoomAllotmentStatus(), RoomAllotmentStatus.ACTIVE);

        allotment.setRoomAllotmentStatus(RoomAllotmentStatus.ACTIVE);
        allotment.setLastStatusChangedBy("TENANT");
        allotment.setLastStatusChangedAt(LocalDateTime.now());

        RoomAllotment saved = roomAllotmentRepository.save(allotment);
        log.info("Allotment {} marked ACTIVE by tenant {}", allotmentId, tenantId);
        return new RoomAllotmentStatusResponse(allotment.getAllotmentId().toString(), allotment.getRoomAllotmentStatus().name(),false,false);
    }

    @Transactional
    public RoomAllotmentStatusResponse markArrivalByOwner(UUID roomId, UUID allotmentId) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        RoomAllotment allotment = loadAndVerifyOwner(allotmentId, ownerId);
        if (!allotment.getRoom().getRoomId().equals(roomId)) {
            throw new NotFoundException("Allotment not found in room: " + roomId);
        }

        transitionValidator.validate(allotment.getRoomAllotmentStatus(), RoomAllotmentStatus.ACTIVE);

        allotment.setRoomAllotmentStatus(RoomAllotmentStatus.ACTIVE);
        allotment.setLastStatusChangedBy("OWNER");
        allotment.setLastStatusChangedAt(LocalDateTime.now());

        RoomAllotment saved = roomAllotmentRepository.save(allotment);
        log.info("Allotment {} marked ACTIVE by owner {}", allotmentId, ownerId);
        return new RoomAllotmentStatusResponse(allotment.getAllotmentId().toString(), allotment.getRoomAllotmentStatus().name(),false,false);
    }


    @Transactional
    public boolean markEndDate(UUID allotmentId, UUID tenantId,LocalDate endDate) {

        try{
            RoomAllotment allotment = loadAndVerifyTenant(allotmentId, tenantId);
            allotment.setEndDate(endDate);
            roomAllotmentRepository.save(allotment);
            log.info("Allotment {} marked endDate by tenant {}", allotmentId, tenantId);
            return true;
        }catch(Exception exception){
            log.info("Allotment {} marked endDate Error Occurs by tenant {}", allotmentId, tenantId);
            return false;
        }
    }

    // ─── Owner marks tenant arrival (UPCOMING → ACTIVE) ──────────────────────

    // ─── Dual LEFT confirmation ───────────────────────────────────────────────

    /**
     * Tenant confirms they have physically vacated.
     * Status moves to LEFT only when the owner also confirms.
     */
    @Transactional
    public RoomAllotmentStatusResponse markTenantLeft(UUID allotmentId, UUID tenantId) {
        RoomAllotment allotment = loadAndVerifyTenant(allotmentId, tenantId);

        requireOnNoticePeriod(allotment);

        allotment.setTenantMarkedLeft(true);
        allotment.setTenantLeftAt(LocalDateTime.now());

        if (allotment.isOwnerMarkedLeft()) {
            finalizeLeft(allotment);
        } else {
            User owner = allotment.getRoom().getHostel().getOwner();
            notificationService.sendLeftConfirmationPendingReminder(owner, allotment, "OWNER");
            log.info("Allotment {}: tenant confirmed left, waiting for owner", allotmentId);
        }

        RoomAllotment savedAllotment = roomAllotmentRepository.save(allotment);
        return new RoomAllotmentStatusResponse(
                savedAllotment.getAllotmentId().toString(),
                savedAllotment.getRoomAllotmentStatus().name(),
                savedAllotment.isTenantMarkedLeft(),
                savedAllotment.isOwnerMarkedLeft()
        );
    }

    /**
     * Owner confirms the tenant has physically vacated.
     * Status moves to LEFT only when the tenant also confirms.
     */
    @Transactional
    public RoomAllotmentStatusResponse markOwnerLeft(UUID allotmentId, UUID ownerId) {
        RoomAllotment allotment = loadAndVerifyOwner(allotmentId, ownerId);

        requireOnNoticePeriod(allotment);

        allotment.setOwnerMarkedLeft(true);
        allotment.setOwnerLeftAt(LocalDateTime.now());

        if (allotment.isTenantMarkedLeft()) {
            finalizeLeft(allotment);
        } else {
            notificationService.sendLeftConfirmationPendingReminder(
                    allotment.getTenant(), allotment, "TENANT");
            log.info("Allotment {}: owner confirmed left, waiting for tenant", allotmentId);
        }
        return new RoomAllotmentStatusResponse(
                allotment.getAllotmentId().toString(),
                allotment.getRoomAllotmentStatus().name(),
                allotment.isTenantMarkedLeft(),
                allotment.isOwnerMarkedLeft());
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    /** Applies the LEFT transition once both parties have confirmed. */
    private void finalizeLeft(RoomAllotment allotment) {
        transitionValidator.validate(allotment.getRoomAllotmentStatus(), RoomAllotmentStatus.LEFT);
        allotment.setRoomAllotmentStatus(RoomAllotmentStatus.LEFT);
        allotment.setLastStatusChangedBy("SYSTEM");
        allotment.setLastStatusChangedAt(LocalDateTime.now());
        log.info("Allotment {} transitioned to LEFT (both parties confirmed)", allotment.getAllotmentId());
    }

    private void requireOnNoticePeriod(RoomAllotment allotment) {
        if (allotment.getRoomAllotmentStatus() != RoomAllotmentStatus.ON_NOTICE_PERIOD) {
            throw new InvalidStatusTransitionException(
                    "Departure can only be confirmed when allotment is in ON_NOTICE_PERIOD status. Current: "
                    + allotment.getRoomAllotmentStatus());
        }
    }

    private RoomAllotment loadAndVerifyTenant(UUID allotmentId, UUID tenantId) {
        RoomAllotment allotment = roomAllotmentRepository.findById(allotmentId)
                .orElseThrow(() -> new NotFoundException("Allotment not found: " + allotmentId));
        if (!allotment.getTenant().getUserId().equals(tenantId)) {
            throw new UnauthorizedException("You can only act on your own allotment");
        }
        return allotment;
    }

    private RoomAllotment loadAndVerifyOwner(UUID allotmentId, UUID ownerId) {
        return roomAllotmentRepository.findByAllotmentIdAndOwner(allotmentId, ownerId)
                .orElseThrow(() -> new UnauthorizedException(
                        "Allotment not found or does not belong to your hostel: " + allotmentId));
    }

    public Optional<ExtendAllotmentRequest> findByNewAgreementId(String agreementId) {
           return extendRequestRepository.findByNewAgreementId(agreementId);
    }

    public void save(ExtendAllotmentRequest request) {
        extendRequestRepository.save(request);
    }

    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Transitions the allotment from SETTLEMENT_REQUESTED → ON_NOTICE_PERIOD
     * after the owner approves.
     */
    public void transitionAllotmentToOnNoticePeriod(UUID tenantId, String agreementId, Room room) {
        if (room == null) return;

        roomAllotmentRepository
                .findByTenant_UserIdAndAgreementIdAndRoomAllotmentStatusIn(
                        tenantId,
                        agreementId,
                        Set.of(RoomAllotmentStatus.SETTLEMENT_REQUESTED))
                .ifPresent(allotment -> {
                    transitionValidator.validate(
                            allotment.getRoomAllotmentStatus(), RoomAllotmentStatus.ON_NOTICE_PERIOD);

                    allotment.setRoomAllotmentStatus(RoomAllotmentStatus.ON_NOTICE_PERIOD);
                    allotment.setSettlementApprovedAt(LocalDateTime.now());
                    allotment.setLastStatusChangedBy("OWNER");
                    allotment.setLastStatusChangedAt(LocalDateTime.now());
                    roomAllotmentRepository.save(allotment);
                    log.info("Allotment {} transitioned to ON_NOTICE_PERIOD", allotment.getAllotmentId());
                });
    }
    public SettlementResponseDto enrichWithAllotment(SettlementResponseDto dto, SettlementRequest settlement) {
        if (settlement.getTenant() == null || settlement.getAgreementId() == null) return dto;
        roomAllotmentRepository
                .findByTenant_UserIdAndAgreementId(settlement.getTenant().getUserId(), settlement.getAgreementId())
                .ifPresent(allotment -> {
                    dto.setAllotmentId(allotment.getAllotmentId());
                    dto.setAllotmentStatus(allotment.getRoomAllotmentStatus().name());
                    dto.setTenantMarkedLeft(allotment.isTenantMarkedLeft());
                    dto.setOwnerMarkedLeft(allotment.isOwnerMarkedLeft());
                });
        return dto;
    }

    public int updateEndDateByTenantAndAgreement(UUID tenantId, String allotmentId, LocalDate newEndDate) {
    return roomAllotmentRepository.updateEndDateByTenantAndAgreement(
            tenantId,
            allotmentId,
            newEndDate);
    }

    /**
     * Transitions the allotment from UPCOMING / ACTIVE / SETTLEMENT_PENDING
     * → SETTLEMENT_REQUESTED and sets earlyExit + audit fields.
     */
    public void transitionAllotmentOnSettlementRequest(Agreement agreement, UUID tenantId) {
        if (agreement.getRoomId() == null) return;

        roomAllotmentRepository
                .findByTenant_UserIdAndAgreementIdAndRoomAllotmentStatusIn(
                        tenantId,
                        agreement.getId(),
                        RoomAllotmentStatus.settlementRequestableStatuses())
                .ifPresent(allotment -> {
                    transitionValidator.validate(
                            allotment.getRoomAllotmentStatus(), RoomAllotmentStatus.SETTLEMENT_REQUESTED);

                    // Early exit: tenant requested before the notice-period window opened
                    if (allotment.getEndDate() != null && allotment.getNoticePeriodMonths() != null) {
                        LocalDate noticeWindowStart =
                                allotment.getEndDate().minusMonths(allotment.getNoticePeriodMonths());
                        allotment.setEarlyExit(LocalDate.now().isBefore(noticeWindowStart));
                    }

                    allotment.setRoomAllotmentStatus(RoomAllotmentStatus.SETTLEMENT_REQUESTED);
                    allotment.setSettlementRequestedAt(LocalDateTime.now());
                    allotment.setLastStatusChangedBy("TENANT");
                    allotment.setLastStatusChangedAt(LocalDateTime.now());
                    roomAllotmentRepository.save(allotment);
                    log.info("Allotment {} transitioned to SETTLEMENT_REQUESTED (earlyExit={})",
                            allotment.getAllotmentId(), allotment.isEarlyExit());
                });
    }

    public void markAllotmentLeft(UUID tenantId, UUID roomId, String agreementId) {
        roomAllotmentRepository.markAllotmentLeft(
                tenantId,
                roomId,
                agreementId);
    }

    public RoomAllotment getCurrentAllotment(
            UUID tenantId,
            String agreementId) {

        return roomAllotmentRepository
                .findByTenant_UserIdAndAgreementId(tenantId, agreementId)
                .orElseThrow(() ->
                        new NotFoundException(
                                "No room allotment found for selected agreement"
                        ));
    }

    public List<RoomAllotment> getAllotmentsByOwnerId(UUID ownerId) {
        return roomAllotmentRepository.findByRoom_Hostel_Owner_UserId(ownerId);
    }

    public void createRoomAllotment(
            Agreement agreement,
            User tenant,
            TenantPaymentPlan paymentPlan,
            Transaction depositTransaction
    ) {
        // WORKER agreements skip allotment creation entirely
        if (agreement.getType() == AgreementType.WORKER || agreement.getRoomId() == null) {
            return;
        }

        if (agreement.getType() == AgreementType.FLAT) {
            // FLAT path: one allotment for the primary tenant only; reject if room already occupied
            Room room = roomAvailabilityService.getRoomById(agreement.getRoomId());
            LocalDate startDate = agreement.getStartDate() != null ? agreement.getStartDate() : LocalDate.now();
            LocalDate endDate = agreement.getEndDate() != null ? agreement.getEndDate() : startDate.plusYears(1);
            roomAvailabilityService.validateRoomHasBeds(room.getRoomId(), startDate, endDate, 1);

            RoomAllotment allotment = RoomAllotment.builder()
                    .room(room)
                    .tenant(tenant)
                    .agreementId(agreement.getId())
                    .paymentPlanId(paymentPlan)
                    .depositTransactionId(depositTransaction)
                    .startDate(startDate)
                    .endDate(agreement.getEndDate())
                    .roomAllotmentStatus(resolveAllotmentStatus(startDate))
                    .noticePeriodMonths(resolveNoticePeriodMonths(agreement.getPlanSnapshot()))
                    .lastStatusChangedBy("SYSTEM")
                    .lastStatusChangedAt(LocalDateTime.now())
                    .build();

            roomAllotmentRepository.save(allotment);
            return;
        }

        // ROOM path (unchanged)
        if (agreement.getType() != AgreementType.PG_ROOM) {
            return;
        }

        if (roomAllotmentRepository.findByAgreementId(agreement.getId()).isPresent()) {
            log.error("Room allotment already exists for agreement ID: {}", agreement.getId());
            return;
        }

        Room room = roomAvailabilityService.getRoomById(agreement.getRoomId());

        LocalDate startDate = agreement.getStartDate() != null ? agreement.getStartDate() : LocalDate.now();
        LocalDate endDate = agreement.getEndDate() != null ? agreement.getEndDate() : startDate.plusYears(1);
        roomAvailabilityService.validateRoomHasBeds(room.getRoomId(), startDate, endDate, 1);

        RoomAllotment allotment = RoomAllotment.builder()
                .room(room)
                .tenant(tenant)
                .agreementId(agreement.getId())
                .paymentPlanId(paymentPlan)
                .depositTransactionId(depositTransaction)
                .startDate(startDate)
                .endDate(agreement.getEndDate())
                .roomAllotmentStatus(resolveAllotmentStatus(startDate))
                .noticePeriodMonths(resolveNoticePeriodMonths(agreement.getPlanSnapshot()))
                .lastStatusChangedBy("SYSTEM")
                .lastStatusChangedAt(LocalDateTime.now())
                .build();

        roomAllotmentRepository.save(allotment);
    }

    public void createExtensionRoomAllotment(
            ExtendAllotmentRequest extensionRequest,
            TenantPaymentPlan paymentPlan,
            Transaction depositTransaction
    ) {
        // Idempotency protects against a client retry after a successful acceptance.
        if (roomAllotmentRepository.findByAgreementId(extensionRequest.getNewAgreementId()).isPresent()) {
            return;
        }

        RoomAllotment parentAllotment = roomAllotmentRepository
                .findByAgreementId(extensionRequest.getCurrentAgreementId())
                .orElseThrow(() -> new NotFoundException("Original allotment not found for extension"));

        RoomAllotment extensionAllotment = parentAllotment.createExtension(
                extensionRequest,
                extensionRequest.getNewAgreementId(),
                paymentPlan,
                depositTransaction
        );
        roomAllotmentRepository.save(extensionAllotment);
    }

    private RoomAllotmentStatus resolveAllotmentStatus(LocalDate startDate) {
//        return startDate.isAfter(LocalDate.now())
//                ? RoomAllotmentStatus.UPCOMING
//                : RoomAllotmentStatus.ACTIVE;
        return RoomAllotmentStatus.UPCOMING;
    }
    private Integer resolveNoticePeriodMonths(com.krunity.HostelManagment.model.RoomAgreementPlan plan) {
        if (plan == null) return null;
        var rules = plan.getAgreementCancellationRules();
        if (rules == null || rules.getTenantCancellation() == null) return null;
        Integer days = rules.getTenantCancellation().getNoticePeriodDays();
        if (days == null || days <= 0) return null;
        return (int) Math.ceil(days / 30.0);
    }

    public List<UUID> getCurrentlyOccupiedTenants(UUID roomId)
    {
        LocalDate today = LocalDate.now();
        return roomAllotmentRepository
                .findByRoom_RoomIdAndRoomAllotmentStatusIn(roomId, RoomAllotmentStatus.occupyingStatuses())
                .stream()
                .filter(a -> a.getStartDate() != null
                        && ChronoUnit.DAYS.between(a.getStartDate(), today) >= Constants.MIN_OCCUPANCY_DAYS)
                .map(a -> a.getTenant().getUserId())
                .distinct()
                .toList();
    }


}
