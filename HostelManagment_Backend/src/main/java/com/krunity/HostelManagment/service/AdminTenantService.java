package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminTenantDto.ActionResponse;
import com.krunity.HostelManagment.dto.AdminTenantDto.OwnerOption;
import com.krunity.HostelManagment.dto.AdminTenantDto.TenantAccountActivity;
import com.krunity.HostelManagment.dto.AdminTenantDto.TenantDetail;
import com.krunity.HostelManagment.dto.AdminTenantDto.TenantFilter;
import com.krunity.HostelManagment.dto.AdminTenantDto.TenantListResponse;
import com.krunity.HostelManagment.dto.AdminTenantDto.TenantSummary;
import com.krunity.HostelManagment.enums.RoomAllotmentStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.RoomAllotment;
import com.krunity.HostelManagment.model.TenantAccountAudit;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.RoomAllotmentRepository;
import com.krunity.HostelManagment.repository.TenantAccountAuditRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import com.krunity.HostelManagment.util.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Administrative tenant directory and account-access operations. */
@Service
public class AdminTenantService {

    private static final Collection<RoomAllotmentStatus> LIVE_ALLOTMENT_STATUSES =
            EnumSet.copyOf(RoomAllotmentStatus.occupyingStatuses());

    private final UserRepository userRepository;
    private final RoomAllotmentRepository roomAllotmentRepository;
    private final TenantAccountAuditRepository tenantAccountAuditRepository;

    public AdminTenantService(
            UserRepository userRepository,
            RoomAllotmentRepository roomAllotmentRepository,
            TenantAccountAuditRepository tenantAccountAuditRepository) {
        this.userRepository = userRepository;
        this.roomAllotmentRepository = roomAllotmentRepository;
        this.tenantAccountAuditRepository = tenantAccountAuditRepository;
    }

    @Transactional(readOnly = true)
    public TenantListResponse getTenants(TenantFilter requestedFilter) {
        TenantFilter filter = normalizeFilter(requestedFilter);
        Page<User> tenantPage = userRepository.findAdminTenants(
                filter.getSearch(),
                filter.getAccountStatus(),
                filter.getAssociation(),
                filter.getOwnerId(),
                LIVE_ALLOTMENT_STATUSES,
                PageRequest.of(filter.getPageNumber(), filter.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt")));

        Map<UUID, RoomAllotment> currentAllotments = currentAllotments(tenantPage.getContent());
        List<TenantSummary> tenants = tenantPage.getContent().stream()
                .map(tenant -> toTenantSummary(tenant, currentAllotments.get(tenant.getUserId())))
                .toList();

        return TenantListResponse.builder()
                .tenants(tenants)
                .totalElements(tenantPage.getTotalElements())
                .totalPages(tenantPage.getTotalPages())
                .currentPage(tenantPage.getNumber())
                .pageSize(tenantPage.getSize())
                .hasPreviousPage(tenantPage.hasPrevious())
                .hasNextPage(tenantPage.hasNext())
                .build();
    }

    @Transactional(readOnly = true)
    public List<OwnerOption> getOwnersWithCurrentTenants() {
        return roomAllotmentRepository.findOwnersWithLiveTenantAllotments(LIVE_ALLOTMENT_STATUSES).stream()
                .map(owner -> OwnerOption.builder()
                        .ownerId(owner.getUserId())
                        .ownerName(owner.getDisplayName())
                        .username(owner.getUsername())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public TenantDetail getTenantDetail(UUID tenantId) {
        User tenant = findTenant(tenantId);
        RoomAllotment currentAllotment = currentAllotments(List.of(tenant)).get(tenantId);
        List<TenantAccountActivity> activity = tenantAccountAuditRepository
                .findByTenant_UserIdOrderByCreatedAtDesc(tenantId)
                .stream()
                .map(audit -> TenantAccountActivity.builder()
                        .auditId(audit.getAuditId())
                        .action(audit.getAction())
                        .reason(audit.getReason())
                        .previousActive(audit.isPreviousActive())
                        .currentActive(audit.isCurrentActive())
                        .createdAt(audit.getCreatedAt())
                        .build())
                .toList();

        return TenantDetail.builder()
                .tenant(toTenantSummary(tenant, currentAllotment))
                .accountActivity(activity)
                .build();
    }

    @Transactional
    public ActionResponse suspendTenant(UUID tenantId, String reason) {
        return updateAccountStatus(tenantId, false, reason);
    }

    @Transactional
    public ActionResponse reactivateTenant(UUID tenantId, String reason) {
        return updateAccountStatus(tenantId, true, reason);
    }

    private ActionResponse updateAccountStatus(UUID tenantId, boolean nextActive, String providedReason) {
        User tenant = findTenant(tenantId);
        if (tenant.isActive() == nextActive) {
            return ActionResponse.builder()
                    .success(true)
                    .message(nextActive ? "Tenant account is already active." : "Tenant account is already suspended.")
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        String reason = normalizeReason(providedReason, nextActive ? "Reactivated by administrator" : "Suspended by administrator");
        boolean previousActive = tenant.isActive();
        tenant.setActive(nextActive);
        userRepository.save(tenant);
        tenantAccountAuditRepository.save(TenantAccountAudit.builder()
                .tenant(tenant)
                .action(nextActive ? "REACTIVATED" : "SUSPENDED")
                .reason(reason)
                .previousActive(previousActive)
                .currentActive(nextActive)
                .performedBy(SecurityUtils.getCurrentUserId())
                .build());

        return ActionResponse.builder()
                .success(true)
                .message(nextActive ? "Tenant account reactivated." : "Tenant account suspended. Existing allotments were not changed.")
                .timestamp(LocalDateTime.now())
                .build();
    }

    private User findTenant(UUID tenantId) {
        User user = userRepository.findById(tenantId)
                .orElseThrow(() -> new NotFoundException("Tenant not found."));
        if (user.getRole() == null || !"TENANT".equalsIgnoreCase(user.getRole().getName()) || user.isAdmin()) {
            throw new NotFoundException("Tenant not found.");
        }
        return user;
    }

    private Map<UUID, RoomAllotment> currentAllotments(List<User> tenants) {
        if (tenants.isEmpty()) {
            return Map.of();
        }
        List<UUID> tenantIds = tenants.stream().map(User::getUserId).toList();
        Comparator<RoomAllotment> newestFirst = Comparator
                .comparing(RoomAllotment::getStartDate, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(RoomAllotment::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));

        Map<UUID, RoomAllotment> current = new HashMap<>();
        for (RoomAllotment allotment : roomAllotmentRepository.findLiveAllotmentsForTenants(tenantIds, LIVE_ALLOTMENT_STATUSES)) {
            UUID tenantId = allotment.getTenant().getUserId();
            RoomAllotment existing = current.get(tenantId);
            if (existing == null || newestFirst.compare(allotment, existing) < 0) {
                current.put(tenantId, allotment);
            }
        }
        return current;
    }

    private TenantSummary toTenantSummary(User tenant, RoomAllotment allotment) {
        if (allotment == null) {
            return TenantSummary.builder()
                    .userId(tenant.getUserId())
                    .displayName(tenant.getDisplayName())
                    .username(tenant.getUsername())
                    .phoneNumber(tenant.getPhoneNumber())
                    .active(tenant.isActive())
                    .createdAt(tenant.getCreatedAt())
                    .association("INDEPENDENT")
                    .build();
        }

        User owner = allotment.getRoom().getHostel().getOwner();
        return TenantSummary.builder()
                .userId(tenant.getUserId())
                .displayName(tenant.getDisplayName())
                .username(tenant.getUsername())
                .phoneNumber(tenant.getPhoneNumber())
                .active(tenant.isActive())
                .createdAt(tenant.getCreatedAt())
                .association("OWNER_LINKED")
                .ownerId(owner.getUserId())
                .ownerName(owner.getDisplayName())
                .hostelId(allotment.getRoom().getHostel().getHostelId())
                .hostelName(allotment.getRoom().getHostel().getHostelName())
                .roomNumber(allotment.getRoom().getRoomNumber())
                .allotmentStatus(allotment.getRoomAllotmentStatus().name())
                .allotmentStartDate(allotment.getStartDate())
                .allotmentEndDate(allotment.getEndDate())
                .build();
    }

    private TenantFilter normalizeFilter(TenantFilter filter) {
        TenantFilter source = Objects.requireNonNullElseGet(filter, TenantFilter::new);
        String association = normalizeEnum(source.getAssociation(), List.of("ALL", "OWNER_LINKED", "INDEPENDENT"), "ALL");
        UUID ownerId = source.getOwnerId();
        if (ownerId != null) {
            association = "OWNER_LINKED";
        }
        return TenantFilter.builder()
                .search(source.getSearch() == null ? "" : source.getSearch().trim())
                .accountStatus(normalizeEnum(source.getAccountStatus(), List.of("ACTIVE", "SUSPENDED"), ""))
                .association(association)
                .ownerId(ownerId)
                .pageNumber(Math.max(0, source.getPageNumber() == null ? 0 : source.getPageNumber()))
                .pageSize(Math.min(100, Math.max(1, source.getPageSize() == null ? 20 : source.getPageSize())))
                .build();
    }

    private String normalizeEnum(String value, List<String> allowed, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return allowed.contains(normalized) ? normalized : fallback;
    }

    private String normalizeReason(String reason, String fallback) {
        String normalized = reason == null ? "" : reason.trim();
        if (normalized.isEmpty()) {
            return fallback;
        }
        if (normalized.length() > 1000) {
            throw new IllegalArgumentException("Reason cannot exceed 1000 characters.");
        }
        return normalized;
    }
}
