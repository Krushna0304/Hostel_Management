package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminOwnerDto.*;
import com.krunity.HostelManagment.enums.RoomAllotmentStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.UnauthorizedException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import com.krunity.HostelManagment.util.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AdminOwnerService {

    private final UserRepository userRepository;
    private final HostelRepository hostelRepository;
    private final RoomRepository roomRepository;
    private final RoomAllotmentRepository roomAllotmentRepository;
    private final OwnerSubscriptionRepository subscriptionRepository;
    private final TransactionRepository transactionRepository;
    private final AgreementRepository agreementRepository;
    private final SubscriptionAuditTrailService auditService;

    public AdminOwnerService(
            UserRepository userRepository,
            HostelRepository hostelRepository,
            RoomRepository roomRepository,
            RoomAllotmentRepository roomAllotmentRepository,
            OwnerSubscriptionRepository subscriptionRepository,
            TransactionRepository transactionRepository,
            AgreementRepository agreementRepository,
            SubscriptionAuditTrailService auditService) {
        this.userRepository = userRepository;
        this.hostelRepository = hostelRepository;
        this.roomRepository = roomRepository;
        this.roomAllotmentRepository = roomAllotmentRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.transactionRepository = transactionRepository;
        this.agreementRepository = agreementRepository;
        this.auditService = auditService;
    }

    public OwnerListResponse getAllOwners(OwnerFilter filter) {
        // Get all non-admin owners
        List<User> allOwners = userRepository.findByRole_NameAndIsAdminFalse("OWNER");

        // Apply filters
        List<User> filtered = allOwners.stream()
                .filter(owner -> applyStatusFilter(owner, filter.getStatus()))
                .filter(owner -> applySearchFilter(owner, filter.getSearch()))
                .collect(Collectors.toList());

        // Apply sorting
        filtered = applySorting(filtered, filter.getSortBy(), filter.getSortDirection());

        // Apply pagination
        int pageSize = filter.getPageSize() != null ? filter.getPageSize() : 10;
        int pageNumber = filter.getPageNumber() != null ? filter.getPageNumber() : 0;
        int start = pageNumber * pageSize;
        int end = Math.min(start + pageSize, filtered.size());

        List<OwnerSummary> paginated = filtered.subList(start, end).stream()
                .map(this::toOwnerSummary)
                .collect(Collectors.toList());

        return OwnerListResponse.builder()
                .owners(paginated)
                .totalElements(filtered.size())
                .totalPages((filtered.size() + pageSize - 1) / pageSize)
                .currentPage(pageNumber)
                .pageSize(pageSize)
                .build();
    }

    public OwnerDetail getOwnerDetail(UUID ownerId) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Owner not found"));

        if (!owner.getRole().getName().equals("OWNER")) {
            throw new UnauthorizedException("User is not an owner");
        }

        // Get subscription
        OwnerSubscription subscription = subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(ownerId)
                .orElse(null);

        // Get statistics
        List<Hostel> hostels = hostelRepository.findByOwner_UserId(ownerId);
        long totalHostels = hostels.size();

        long totalRooms = hostels.stream()
                .flatMap(h -> roomRepository.findByHostel_HostelId(h.getHostelId()).stream())
                .count();

        List<RoomAllotment> activeAllotments = roomAllotmentRepository
                .findByRoom_Hostel_Owner_UserIdAndRoomAllotmentStatusIn(ownerId,
                        List.of(RoomAllotmentStatus.ACTIVE, RoomAllotmentStatus.UPCOMING));

        long totalTenants = activeAllotments.stream()
                .map(RoomAllotment::getTenant)
                .distinct()
                .count();

        long totalAgreements = agreementRepository.countByOwnerId(ownerId);

        List<Transaction> payments = transactionRepository.findByToUser_UserId(ownerId);
        long totalPayments = payments.size();
        long totalRevenue = payments.stream()
                .filter(t -> t.getStatus().name().equals("COMPLETED"))
                .mapToLong(Transaction::getAmount)
                .sum();

        return OwnerDetail.builder()
                .userId(owner.getUserId())
                .displayName(owner.getDisplayName())
                .username(owner.getUsername())
                .phoneNumber(owner.getPhoneNumber())
                .isActive(owner.isActive())
                .createdAt(owner.getCreatedAt())
                .subscriptionStartDate(subscription != null ? subscription.getStartDate() : null)
                .subscriptionEndDate(subscription != null ? subscription.getEndDate() : null)
                .subscriptionActive(subscription != null && subscription.getIsActive())
                .totalHostels(totalHostels)
                .totalRooms(totalRooms)
                .totalTenants(totalTenants)
                .totalAgreements(totalAgreements)
                .totalPayments(totalPayments)
                .totalRevenue(totalRevenue)
                .suspended(!owner.isActive())
                .build();
    }

    /**
     * Suspend an owner account
     */
    @Transactional
    public ActionResponse suspendOwner(SuspendRequest request) {
        User owner = userRepository.findById(request.getOwnerId())
                .orElseThrow(() -> new NotFoundException("Owner not found"));

        if (!owner.isActive()) {
            throw new UnauthorizedException("Owner is already suspended");
        }

        // Suspend owner
        owner.setActive(false);
        userRepository.save(owner);
        subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(request.getOwnerId()).ifPresent(subscription -> {
            subscription.setStatus(com.krunity.HostelManagment.enums.SubscriptionStatus.SUSPENDED);
            subscription.setSuspendedAt(LocalDateTime.now());
            subscription.setSuspendedReason(request.getReason());
            subscriptionRepository.save(subscription);
            auditService.logTransition(subscription.getOwnerSubscriptionId(), owner.getUserId(), "SUSPENDED",
                    subscription.getVersion().getVersionId(), subscription.getVersion().getVersionId(),
                    subscription.getPricePaid(), subscription.getPricePaid(), BigDecimal.ZERO,
                    request.getReason(), "ADMIN");
        });

        log.info("Owner suspended: {} by {}", request.getOwnerId(), SecurityUtils.getCurrentUsername());

        return ActionResponse.builder()
                .success(true)
                .message("Owner suspended successfully")
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Transactional
    public ActionResponse reactivateOwner(ReactivateRequest request) {
        User owner = userRepository.findById(request.getOwnerId())
                .orElseThrow(() -> new NotFoundException("Owner not found"));

        if (owner.isActive()) {
            throw new UnauthorizedException("Owner is already active");
        }

        // Reactivate owner
        owner.setActive(true);
        userRepository.save(owner);
        subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(request.getOwnerId()).ifPresent(subscription -> {
            if (subscription.getStatus() != com.krunity.HostelManagment.enums.SubscriptionStatus.SUSPENDED) return;
            boolean trialStillValid = subscription.getTrialEndsAt() != null && LocalDateTime.now().isBefore(subscription.getTrialEndsAt());
            boolean paidPeriodEnded = subscription.getEndDate() != null && !LocalDateTime.now().isBefore(subscription.getEndDate());
            subscription.setStatus(trialStillValid ? com.krunity.HostelManagment.enums.SubscriptionStatus.TRIAL
                    : paidPeriodEnded ? com.krunity.HostelManagment.enums.SubscriptionStatus.EXPIRED
                    : com.krunity.HostelManagment.enums.SubscriptionStatus.ACTIVE);
            subscription.setIsActive(!paidPeriodEnded);
            subscription.setSuspendedAt(null);
            subscription.setSuspendedReason(null);
            subscriptionRepository.save(subscription);
            auditService.logTransition(subscription.getOwnerSubscriptionId(), owner.getUserId(),
                    paidPeriodEnded ? "SUBSCRIPTION_EXPIRED" : "REACTIVATED",
                    subscription.getVersion().getVersionId(), subscription.getVersion().getVersionId(),
                    subscription.getPricePaid(), subscription.getPricePaid(), BigDecimal.ZERO,
                    request.getReason(), "ADMIN");
        });

        log.info("Owner reactivated: {} by {}", request.getOwnerId(), SecurityUtils.getCurrentUsername());

        return ActionResponse.builder()
                .success(true)
                .message("Owner reactivated successfully")
                .timestamp(LocalDateTime.now())
                .build();
    }

    // ─── HELPER METHODS ────────────────────────────────────────

    private boolean applyStatusFilter(User owner, String status) {
        if (status == null || status.isEmpty()) {
            return true;
        }

        return switch (status.toUpperCase()) {
            case "ACTIVE" -> owner.isActive();
            case "SUSPENDED" -> !owner.isActive();
            case "PENDING_VERIFICATION" -> false; // Placeholder for future feature
            default -> true;
        };
    }

    private boolean applySearchFilter(User owner, String search) {
        if (search == null || search.trim().isEmpty()) {
            return true;
        }

        String query = search.toLowerCase();
        return owner.getDisplayName().toLowerCase().contains(query) ||
                owner.getUsername().toLowerCase().contains(query) ||
                owner.getPhoneNumber().contains(query);
    }


    private List<User> applySorting(List<User> owners, String sortBy, String sortDirection) {
        String sortField = sortBy != null ? sortBy : "created_at";
        String direction = sortDirection != null ? sortDirection : "DESC";
        boolean ascending = direction.equalsIgnoreCase("ASC");

        return owners.stream()
                .sorted((o1, o2) -> {
                    int comparison = switch (sortField.toLowerCase()) {
                        case "name" -> o1.getDisplayName().compareTo(o2.getDisplayName());
                        case "username" -> o1.getUsername().compareTo(o2.getUsername());
                        default -> o1.getCreatedAt().compareTo(o2.getCreatedAt());
                    };
                    return ascending ? comparison : -comparison;
                })
                .collect(Collectors.toList());
    }

    private OwnerSummary toOwnerSummary(User owner) {
        return OwnerSummary.builder()
                .userId(owner.getUserId())
                .displayName(owner.getDisplayName())
                .username(owner.getUsername())
                .phoneNumber(owner.getPhoneNumber())
                .isActive(owner.isActive())
                .createdAt(owner.getCreatedAt())
                .suspendedAt(owner.isActive() ? null : LocalDateTime.now())
                .build();
    }
}
