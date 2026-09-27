package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminHostelDto;
import com.krunity.HostelManagment.dto.AdminHostelDto.*;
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
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AdminHostelService {

    private final AdminHostelRepository adminHostelRepository;
    private final HostelRepository hostelRepository;
    private final RoomRepository roomRepository;
    private final RoomAllotmentRepository roomAllotmentRepository;
    private final UserRepository userRepository;
    private final AgreementRepository agreementRepository;

    public AdminHostelService(
            AdminHostelRepository adminHostelRepository,
            HostelRepository hostelRepository,
            RoomRepository roomRepository,
            RoomAllotmentRepository roomAllotmentRepository,
            UserRepository userRepository,
            AgreementRepository agreementRepository) {
        this.adminHostelRepository = adminHostelRepository;
        this.hostelRepository = hostelRepository;
        this.roomRepository = roomRepository;
        this.roomAllotmentRepository = roomAllotmentRepository;
        this.userRepository = userRepository;
        this.agreementRepository = agreementRepository;
    }

    /**
     * Get paginated list of hostels with filtering
     */
    public HostelListResponse getAllHostels(HostelFilter filter) {
        // Get all hostels based on filters
        List<Hostel> allHostels = adminHostelRepository.filterHostels(
                filter.getSearch(),
                filter.getStatus(),
                filter.getOwnerId()
        );

        // Apply sorting
        allHostels = applySorting(allHostels, filter.getSortBy(), filter.getSortDirection());

        // Apply pagination
        int pageSize = filter.getPageSize() != null ? filter.getPageSize() : 10;
        int pageNumber = filter.getPageNumber() != null ? filter.getPageNumber() : 0;
        int start = pageNumber * pageSize;
        int end = Math.min(start + pageSize, allHostels.size());

        List<HostelSummary> paginated = allHostels.subList(start, end).stream()
                .map(this::toHostelSummary)
                .collect(Collectors.toList());

        return HostelListResponse.builder()
                .hostels(paginated)
                .totalElements(allHostels.size())
                .totalPages((allHostels.size() + pageSize - 1) / pageSize)
                .currentPage(pageNumber)
                .pageSize(pageSize)
                .build();
    }

    /**
     * Get hostels by specific admin status
     */
    public HostelListResponse getHostelsByStatus(String status, HostelFilter filter) {
        filter.setStatus(status);
        return getAllHostels(filter);
    }

    /**
     * Get detailed hostel information
     */
    public HostelDetail getHostelDetail(UUID hostelId) {
        Hostel hostel = adminHostelRepository.findById(hostelId)
                .orElseThrow(() -> new NotFoundException("Hostel not found"));

        // Get rooms
        List<Room> rooms = roomRepository.findByHostel_HostelId(hostelId);
        
        // Get occupancy info
        OccupancyInfo occupancy = calculateOccupancy(hostelId);

        // Get active tenants
        List<RoomAllotment> activeAllotments = roomAllotmentRepository
                .findByRoom_Hostel_Owner_UserId(hostel.getOwner().getUserId()).stream()
                .filter(ra -> ra.getRoom().getHostel().getHostelId().equals(hostelId))
                .filter(ra -> List.of(RoomAllotmentStatus.ACTIVE, RoomAllotmentStatus.UPCOMING)
                        .contains(ra.getRoomAllotmentStatus()))
                .collect(Collectors.toList());

        long activeTenants = activeAllotments.stream()
                .map(RoomAllotment::getTenant)
                .distinct()
                .count();

        long activeAgreements = agreementRepository.countByHostelIdAndStatus(hostelId, "APPROVED");
        long settledAgreements = agreementRepository.countByHostelIdAndStatus(hostelId, "SETTLED");

        // Build room list
        List<RoomInfo> roomInfos = rooms.stream()
                .map(room -> {
                    List<RoomAllotment> roomAllotments = roomAllotmentRepository
                            .findByRoom_Hostel_Owner_UserId(hostel.getOwner().getUserId()).stream()
                            .filter(ra -> ra.getRoom().getRoomId().equals(room.getRoomId()))
                            .filter(ra -> List.of(RoomAllotmentStatus.ACTIVE, RoomAllotmentStatus.UPCOMING)
                                    .contains(ra.getRoomAllotmentStatus()))
                            .collect(Collectors.toList());
                    
                    return RoomInfo.builder()
                            .roomId(room.getRoomId())
                            .roomNumber(room.getRoomNumber())
                            .floor(room.getFloor() != null ? room.getFloor().getFloorNumber() : null)
                            .roomType(room.getRoomType() != null ? room.getRoomType().name() : null)
                            .totalBeds(room.getTotalBeds())
                            .occupiedBeds(room.getTotalBeds() - room.getAvailableBeds())
                            .availableBeds(room.getAvailableBeds())
                            .isActive(room.getIsActive())
                            .build();
                })
                .collect(Collectors.toList());

        // Build tenant list
        List<TenantInfo> tenantInfos = activeAllotments.stream()
                .map(allotment -> {
                    User tenant = allotment.getTenant();
                    Room room = allotment.getRoom();
                    return TenantInfo.builder()
                            .tenantId(tenant.getUserId())
                            .tenantName(tenant.getDisplayName())
                            .phoneNumber(tenant.getPhoneNumber())
                            .roomNumber(room.getRoomNumber())
                            .checkInDate(allotment.getStartDate() != null ? allotment.getStartDate().atStartOfDay() : null)
                            .expectedCheckOutDate(allotment.getEndDate() != null ? allotment.getEndDate().atStartOfDay() : null)
                            .status(allotment.getRoomAllotmentStatus().name())
                            .build();
                })
                .collect(Collectors.toList());

        // Build agreement list
        List<AgreementSummaryInfo> agreementInfos = agreementRepository.findByHostelId(hostelId)
                .stream()
                .map(agreement -> AgreementSummaryInfo.builder()
                        .agreementId(UUID.fromString(agreement.getId()))
                        .tenantId(agreement.getUserId())
                        .tenantName(userRepository.findById(agreement.getUserId()).map(User::getDisplayName).orElse("Unknown"))
                        .roomNumber(agreement.getRoomId() != null ? 
                                roomRepository.findById(agreement.getRoomId()).map(Room::getRoomNumber).orElse("N/A") : "N/A")
                        .status(agreement.getStatus().name())
                        .startDate(agreement.getStartDate() != null ? agreement.getStartDate().atStartOfDay() : null)
                        .endDate(agreement.getEndDate() != null ? agreement.getEndDate().atStartOfDay() : null)
                        .monthlyRent(agreement.getRent() != null ? agreement.getRent().doubleValue() : 0.0)
                        .build())
                .collect(Collectors.toList());

        return HostelDetail.builder()
                .hostelId(hostel.getHostelId())
                .hostelName(hostel.getHostelName())
                .hostelAddress(hostel.getHostelAddress())
                .ownerId(hostel.getOwner().getUserId())
                .ownerName(hostel.getOwner().getDisplayName())
                .ownerPhoneNumber(hostel.getOwner().getPhoneNumber())
                .status(hostel.getAdminStatus())
                .createdAt(hostel.getCreatedAt())
                .totalRooms(rooms.size())
                .occupiedRooms(occupancy.getOccupiedRooms())
                .availableRooms(rooms.size() - occupancy.getOccupiedRooms())
                .totalBeds(occupancy.getTotalBeds())
                .occupiedBeds(occupancy.getOccupiedBeds())
                .availableBeds(occupancy.getAvailableBeds())
                .occupancyRate(occupancy.getRoomOccupancyRate())
                .activeTenants((int) activeTenants)
                .activeAgreements((int)activeAgreements)
                .settledAgreements((int)settledAgreements)
                .isSuspended("SUSPENDED".equals(hostel.getAdminStatus()))
                .suspendedAt(hostel.getAdminSuspendedAt())
                .suspensionReason(hostel.getAdminSuspensionReason())
                .approvedAt(hostel.getAdminApprovedAt())
                .rooms(roomInfos)
                .tenants(tenantInfos)
                .agreements(agreementInfos)
                .build();
    }

    /**
     * Approve a pending hostel
     */
    @Transactional
    public ActionResponse approveHostel(ApproveRequest request) {
        Hostel hostel = adminHostelRepository.findById(request.getHostelId())
                .orElseThrow(() -> new NotFoundException("Hostel not found"));

        if ("ACTIVE".equals(hostel.getAdminStatus())) {
            throw new UnauthorizedException("Hostel is already active");
        }

        // Update hostel status
        hostel.setAdminStatus("ACTIVE");
        hostel.setAdminApprovedAt(LocalDateTime.now());
        hostel.setAdminApprovedBy(getCurrentAdminId());
        adminHostelRepository.save(hostel);

        log.info("Hostel approved: {} by admin: {}", request.getHostelId(), SecurityUtils.getCurrentUsername());

        return ActionResponse.builder()
                .success(true)
                .message("Hostel approved successfully")
                .timestamp(LocalDateTime.now())
                .hostelId(hostel.getHostelId())
                .newStatus("ACTIVE")
                .build();
    }

    /**
     * Suspend a hostel
     */
    @Transactional
    public ActionResponse suspendHostel(SuspendRequest request) {
        Hostel hostel = adminHostelRepository.findById(request.getHostelId())
                .orElseThrow(() -> new NotFoundException("Hostel not found"));

        if ("SUSPENDED".equals(hostel.getAdminStatus())) {
            throw new UnauthorizedException("Hostel is already suspended");
        }

        // Update hostel status
        hostel.setAdminStatus("SUSPENDED");
        hostel.setAdminSuspendedAt(LocalDateTime.now());
        hostel.setAdminSuspensionReason(request.getReason());
        hostel.setAdminSuspendedBy(getCurrentAdminId());
        adminHostelRepository.save(hostel);

        log.info("Hostel suspended: {} by admin: {} - Reason: {}", 
                request.getHostelId(), SecurityUtils.getCurrentUsername(), request.getReason());

        return ActionResponse.builder()
                .success(true)
                .message("Hostel suspended successfully")
                .timestamp(LocalDateTime.now())
                .hostelId(hostel.getHostelId())
                .newStatus("SUSPENDED")
                .build();
    }

    /**
     * Reactivate a suspended hostel
     */
    @Transactional
    public ActionResponse reactivateHostel(ReactivateRequest request) {
        Hostel hostel = adminHostelRepository.findById(request.getHostelId())
                .orElseThrow(() -> new NotFoundException("Hostel not found"));

        if (!"SUSPENDED".equals(hostel.getAdminStatus())) {
            throw new UnauthorizedException("Only suspended hostels can be reactivated");
        }

        // Update hostel status
        hostel.setAdminStatus("ACTIVE");
        hostel.setAdminSuspendedAt(null);
        hostel.setAdminSuspensionReason(null);
        adminHostelRepository.save(hostel);

        log.info("Hostel reactivated: {} by admin: {}", request.getHostelId(), SecurityUtils.getCurrentUsername());

        return ActionResponse.builder()
                .success(true)
                .message("Hostel reactivated successfully")
                .timestamp(LocalDateTime.now())
                .hostelId(hostel.getHostelId())
                .newStatus("ACTIVE")
                .build();
    }

    // ─── HELPER METHODS ────────────────────────────────────────

    private HostelSummary toHostelSummary(Hostel hostel) {
        OccupancyInfo occupancy = calculateOccupancy(hostel.getHostelId());

        List<RoomAllotment> activeAllotments = roomAllotmentRepository
                .findByRoom_Hostel_Owner_UserId(hostel.getOwner().getUserId()).stream()
                .filter(ra -> ra.getRoom().getHostel().getHostelId().equals(hostel.getHostelId()))
                .filter(ra -> List.of(RoomAllotmentStatus.ACTIVE, RoomAllotmentStatus.UPCOMING)
                        .contains(ra.getRoomAllotmentStatus()))
                .collect(Collectors.toList());

        long activeTenants = activeAllotments.stream()
                .map(RoomAllotment::getTenant)
                .distinct()
                .count();

        return HostelSummary.builder()
                .hostelId(hostel.getHostelId())
                .hostelName(hostel.getHostelName())
                .hostelAddress(hostel.getHostelAddress())
                .ownerId(hostel.getOwner().getUserId())
                .ownerName(hostel.getOwner().getDisplayName())
                .status(hostel.getAdminStatus())
                .totalRooms(occupancy.getTotalRooms())
                .occupiedRooms(occupancy.getOccupiedRooms())
                .totalBeds(occupancy.getTotalBeds())
                .occupiedBeds(occupancy.getOccupiedBeds())
                .occupancyRate(occupancy.getRoomOccupancyRate())
                .activeTenants((int) activeTenants)
                .createdAt(hostel.getCreatedAt())
                .suspendedAt(hostel.getAdminSuspendedAt())
                .suspensionReason(hostel.getAdminSuspensionReason())
                .build();
    }

    private OccupancyInfo calculateOccupancy(UUID hostelId) {
        List<Room> rooms = roomRepository.findByHostel_HostelId(hostelId);

        int totalRooms = rooms.size();
        int occupiedRooms = 0;
        int totalBeds = 0;
        int occupiedBeds = 0;

        for (Room room : rooms) {
            totalBeds += room.getTotalBeds();
            occupiedBeds += (room.getTotalBeds() - room.getAvailableBeds());

            if (room.getAvailableBeds() < room.getTotalBeds()) {
                occupiedRooms++;
            }
        }

        double roomOccupancyRate = totalRooms > 0 ? (double) occupiedRooms / totalRooms * 100 : 0;
        double bedOccupancyRate = totalBeds > 0 ? (double) occupiedBeds / totalBeds * 100 : 0;

        return OccupancyInfo.builder()
                .totalRooms(totalRooms)
                .occupiedRooms(occupiedRooms)
                .availableRooms(totalRooms - occupiedRooms)
                .totalBeds(totalBeds)
                .occupiedBeds(occupiedBeds)
                .availableBeds(totalBeds - occupiedBeds)
                .roomOccupancyRate(roomOccupancyRate)
                .bedOccupancyRate(bedOccupancyRate)
                .build();
    }

    private List<Hostel> applySorting(List<Hostel> hostels, String sortBy, String sortDirection) {
        String sortField = sortBy != null ? sortBy : "created_at";
        String direction = sortDirection != null ? sortDirection : "DESC";
        boolean ascending = direction.equalsIgnoreCase("ASC");

        return hostels.stream()
                .sorted((h1, h2) -> {
                    int comparison = switch (sortField.toLowerCase()) {
                        case "name" -> h1.getHostelName().compareTo(h2.getHostelName());
                        case "address" -> h1.getHostelAddress().compareTo(h2.getHostelAddress());
                        case "occupancy_rate" -> {
                            double rate1 = calculateOccupancy(h1.getHostelId()).getRoomOccupancyRate();
                            double rate2 = calculateOccupancy(h2.getHostelId()).getRoomOccupancyRate();
                            yield Double.compare(rate1, rate2);
                        }
                        default -> h1.getCreatedAt().compareTo(h2.getCreatedAt());
                    };
                    return ascending ? comparison : -comparison;
                })
                .collect(Collectors.toList());
    }

    private UUID getCurrentAdminId() {
        try {
            String username = SecurityUtils.getCurrentUsername();
            return userRepository.findByUsername(username)
                    .map(User::getUserId)
                    .orElse(null);
        } catch (Exception e) {
            log.warn("Could not get current admin ID", e);
            return null;
        }
    }
}
