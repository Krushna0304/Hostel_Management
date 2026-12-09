package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminHostelDto.*;
import com.krunity.HostelManagment.enums.AgreementStatus;
import com.krunity.HostelManagment.enums.RoomAllotmentStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.InvalidStatusTransitionException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import com.krunity.HostelManagment.util.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
public class AdminHostelService {

    private static final List<RoomAllotmentStatus> ACTIVE_ALLOTMENT_STATUSES = List.of(
            RoomAllotmentStatus.ACTIVE,
            RoomAllotmentStatus.UPCOMING
    );

    private final HostelRepository hostelRepository;
    private final RoomRepository roomRepository;
    private final RoomAllotmentRepository roomAllotmentRepository;
    private final UserRepository userRepository;
    private final AgreementRepository agreementRepository;

    public AdminHostelService(
            HostelRepository hostelRepository,
            RoomRepository roomRepository,
            RoomAllotmentRepository roomAllotmentRepository,
            UserRepository userRepository,
            AgreementRepository agreementRepository
    ) {
        this.hostelRepository = hostelRepository;
        this.roomRepository = roomRepository;
        this.roomAllotmentRepository = roomAllotmentRepository;
        this.userRepository = userRepository;
        this.agreementRepository = agreementRepository;
    }

    public HostelListResponse getAllHostels(HostelFilter filter) {

        List<Hostel> allHostels = hostelRepository.filterHostels(
                filter.getSearch(),
                filter.getStatus(),
                filter.getOwnerId()
        );

        allHostels = applySorting(allHostels, filter.getSortBy(), filter.getSortDirection());

        int pageSize = filter.getPageSize() != null ? Math.max(filter.getPageSize(), 1) : 10;

        int pageNumber = filter.getPageNumber() != null ? Math.max(filter.getPageNumber(), 0) : 0;

        int start = pageNumber * pageSize;

        if (start >= allHostels.size()) {
            return HostelListResponse.builder()
                    .hostels(List.of())
                    .totalElements(allHostels.size())
                    .totalPages(calculateTotalPages(allHostels.size(), pageSize))
                    .currentPage(pageNumber)
                    .pageSize(pageSize)
                    .build();
        }

        int end = Math.min(start + pageSize, allHostels.size());

        List<HostelSummary> paginated = allHostels
                .subList(start, end)
                .stream()
                .map(this::toHostelSummary)
                .toList();

        return HostelListResponse.builder()
                .hostels(paginated)
                .totalElements(allHostels.size())
                .totalPages(calculateTotalPages(allHostels.size(), pageSize))
                .currentPage(pageNumber)
                .pageSize(pageSize)
                .build();
    }

    @Transactional(readOnly = true)
    public HostelListResponse getHostelsByStatus(
            String status,
            HostelFilter filter
    ) {
        filter.setStatus(status);
        return getAllHostels(filter);
    }

    @Transactional(readOnly = true)
    public HostelDetail getHostelDetail(UUID hostelId) {

        Hostel hostel = getHostelById(hostelId);
        List<Room> rooms = roomRepository.findByHostel_HostelId(hostelId);
        OccupancyInfo occupancy = calculateOccupancy(rooms);
        List<RoomAllotment> activeAllotments =
                roomAllotmentRepository
                        .findByRoom_Hostel_HostelIdAndRoomAllotmentStatusIn(
                                hostelId,
                                List.copyOf(RoomAllotmentStatus.occupyingStatuses())
                        );

        long activeTenants = activeAllotments.stream()
                .map(RoomAllotment::getTenant)
                .distinct()
                .count();

        // Agreements are linked to rooms, not directly to hostels.
        // Resolve the set of room IDs for this hostel first.
        List<UUID> hostelRoomIds = rooms.stream()
                .map(Room::getRoomId)
                .toList();

        long activeAgreements = agreementRepository.countByHostelRoomIdsAndStatuses(
                hostelRoomIds,
                AgreementStatus.occupyingStatuses()
        );

        long totalAgreements = agreementRepository.countByHostelRoomIds(hostelRoomIds);

        List<RoomInfo> roomInfos = rooms.stream()
                .map(this::toRoomInfo)
                .toList();

        List<TenantInfo> tenantInfos = activeAllotments.stream()
                .map(this::toTenantInfo)
                .toList();

        List<AgreementSummaryInfo> agreementInfos =
                agreementRepository.findByHostelRoomIds(hostelRoomIds)
                        .stream()
                        .map(this::toAgreementSummaryInfo)
                        .toList();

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
                .activeAgreements((int) activeAgreements)
                .totalAgreements((int) totalAgreements)
                .isSuspended("SUSPENDED".equals(hostel.getAdminStatus()))
                .suspendedAt(hostel.getAdminSuspendedAt())
                .suspensionReason(hostel.getAdminSuspensionReason())
                .approvedAt(hostel.getAdminApprovedAt())
                .rooms(roomInfos)
                .tenants(tenantInfos)
                .agreements(agreementInfos)
                .build();
    }

    @Transactional
    public ActionResponse approveHostel(ApproveRequest request) {

        Hostel hostel = getHostelById(request.getHostelId());

        if ("ACTIVE".equals(hostel.getAdminStatus())) {
            throw new InvalidStatusTransitionException("Hostel is already active");
        }

        hostel.setAdminStatus("ACTIVE");
        hostel.setAdminApprovedAt(LocalDateTime.now());
        hostel.setAdminApprovedBy(getCurrentAdminId());

        hostelRepository.save(hostel);

        log.info(
                "Hostel approved: {} by admin: {}",
                request.getHostelId(),
                SecurityUtils.getCurrentUsername()
        );

        return buildActionResponse(
                hostel,"Hostel approved successfully","ACTIVE"
        );
    }

    @Transactional
    public ActionResponse suspendHostel(SuspendRequest request) {

        Hostel hostel = getHostelById(request.getHostelId());

        if ("SUSPENDED".equals(hostel.getAdminStatus())) {
            throw new InvalidStatusTransitionException(
                    "Hostel is already suspended"
            );
        }

        hostel.setAdminStatus("SUSPENDED");
        hostel.setAdminSuspendedAt(LocalDateTime.now());
        hostel.setAdminSuspensionReason(request.getReason());
        hostel.setAdminSuspendedBy(getCurrentAdminId());

        hostelRepository.save(hostel);

        log.info(
                "Hostel suspended: {} by admin: {} - Reason: {}",
                request.getHostelId(),
                SecurityUtils.getCurrentUsername(),
                request.getReason()
        );

        return buildActionResponse(
                hostel,
                "Hostel suspended successfully",
                "SUSPENDED"
        );
    }

    @Transactional
    public ActionResponse reactivateHostel(ReactivateRequest request) {

        Hostel hostel = getHostelById(request.getHostelId());

        if (!"SUSPENDED".equals(hostel.getAdminStatus())) {
            throw new InvalidStatusTransitionException(
                    "Only suspended hostels can be reactivated"
            );
        }

        hostel.setAdminStatus("ACTIVE");
        hostel.setAdminSuspendedAt(null);
        hostel.setAdminSuspensionReason(null);

        hostelRepository.save(hostel);

        log.info(
                "Hostel reactivated: {} by admin: {}",
                request.getHostelId(),
                SecurityUtils.getCurrentUsername()
        );

        return buildActionResponse(
                hostel,
                "Hostel reactivated successfully",
                "ACTIVE"
        );
    }

    private HostelSummary toHostelSummary(Hostel hostel) {

        OccupancyInfo occupancy =
                calculateOccupancy(
                        roomRepository.findByHostel_HostelId(
                                hostel.getHostelId()
                        )
                );

        List<RoomAllotment> activeAllotments =
                roomAllotmentRepository
                        .findByRoom_Hostel_HostelIdAndRoomAllotmentStatusIn(
                                hostel.getHostelId(),
                                ACTIVE_ALLOTMENT_STATUSES
                        );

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

    private RoomInfo toRoomInfo(Room room) {

        return RoomInfo.builder()
                .roomId(room.getRoomId())
                .roomNumber(room.getRoomNumber())
                .floor(
                        room.getFloor() != null
                                ? room.getFloor().getFloorNumber()
                                : null
                )
                .roomType(
                        room.getRoomType() != null
                                ? room.getRoomType().name()
                                : null
                )
                .totalBeds(room.getTotalBeds())
                .occupiedBeds((int)
                        roomRepository.countOccupiedBeds(room.getRoomId(), LocalDate.now(), LocalDate.now(), RoomAllotmentStatus.occupyingStatuses())
                )
                .isActive(room.getIsActive())
                .build();
    }

    private TenantInfo toTenantInfo(RoomAllotment allotment) {

        User tenant = allotment.getTenant();
        Room room = allotment.getRoom();

        return TenantInfo.builder()
                .tenantId(tenant.getUserId())
                .tenantName(tenant.getDisplayName())
                .phoneNumber(tenant.getPhoneNumber())
                .roomNumber(room.getRoomNumber())
                .checkInDate(
                        allotment.getStartDate() != null
                                ? allotment.getStartDate().atStartOfDay()
                                : null
                )
                .expectedCheckOutDate(
                        allotment.getEndDate() != null
                                ? allotment.getEndDate().atStartOfDay()
                                : null
                )
                .status(allotment.getRoomAllotmentStatus().name())
                .build();
    }

    private AgreementSummaryInfo toAgreementSummaryInfo(
            Agreement agreement
    ) {

        String tenantName = userRepository
                .findById(agreement.getUserId())
                .map(User::getDisplayName)
                .orElse("Unknown");

        String roomNumber = agreement.getRoomId() != null
                ? roomRepository.findById(agreement.getRoomId())
                .map(Room::getRoomNumber)
                .orElse("N/A")
                : "N/A";

        return AgreementSummaryInfo.builder()
                .agreementId(agreement.getId())   // MongoDB ObjectId — keep as String
                .tenantId(agreement.getUserId())
                .tenantName(tenantName)
                .roomNumber(roomNumber)
                .status(agreement.getStatus().name())
                .startDate(
                        agreement.getStartDate() != null
                                ? agreement.getStartDate().atStartOfDay()
                                : null
                )
                .endDate(
                        agreement.getEndDate() != null
                                ? agreement.getEndDate().atStartOfDay()
                                : null
                )
                .monthlyRent(
                        agreement.getRent() != null
                                ? agreement.getRent().doubleValue()
                                : 0.0
                )
                .build();
    }

    private OccupancyInfo calculateOccupancy(List<Room> rooms) {

        int totalRooms = rooms.size();
        int occupiedRooms = 0;
        int totalBeds = 0;
        int occupiedBeds = 0;



        for (Room room : rooms) {

            totalBeds += room.getTotalBeds();

            long occupiedBed = roomRepository.countOccupiedBeds(
                    room.getRoomId(),
                    LocalDate.now(),
                    LocalDate.now(),
                    RoomAllotmentStatus.occupyingStatuses());
           occupiedBeds += (int) occupiedBed;

            if (occupiedBed > 0) {
                occupiedRooms++;
            }
        }

        double roomOccupancyRate =
                totalRooms > 0
                        ? (double) occupiedRooms / totalRooms * 100
                        : 0;

        double bedOccupancyRate =
                totalBeds > 0
                        ? (double) occupiedBeds / totalBeds * 100
                        : 0;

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

    private List<Hostel> applySorting(
            List<Hostel> hostels,
            String sortBy,
            String sortDirection
    ) {

        String sortField =
                sortBy != null ? sortBy : "created_at";

        boolean ascending =
                "ASC".equalsIgnoreCase(
                        sortDirection != null
                                ? sortDirection
                                : "DESC"
                );

        return hostels.stream()
                .sorted((h1, h2) -> {

                    int comparison = switch (
                            sortField.toLowerCase()
                            ) {

                        case "name" ->
                                compareNullable(
                                        h1.getHostelName(),
                                        h2.getHostelName()
                                );

                        case "address" ->
                                compareNullable(
                                        h1.getHostelAddress(),
                                        h2.getHostelAddress()
                                );

                        case "occupancy_rate" -> {

                            double rate1 =
                                    calculateOccupancy(
                                            roomRepository.findByHostel_HostelId(
                                                    h1.getHostelId()
                                            )
                                    ).getRoomOccupancyRate();

                            double rate2 =
                                    calculateOccupancy(
                                            roomRepository.findByHostel_HostelId(
                                                    h2.getHostelId()
                                            )
                                    ).getRoomOccupancyRate();

                            yield Double.compare(rate1, rate2);
                        }

                        default ->
                                h1.getCreatedAt()
                                        .compareTo(h2.getCreatedAt());
                    };

                    return ascending
                            ? comparison
                            : -comparison;
                })
                .toList();
    }

    private int compareNullable(
            String first,
            String second
    ) {

        if (first == null && second == null) {
            return 0;
        }

        if (first == null) {
            return -1;
        }

        if (second == null) {
            return 1;
        }

        return first.compareToIgnoreCase(second);
    }

    private Hostel getHostelById(UUID hostelId) {

        return hostelRepository.findById(hostelId)
                .orElseThrow(
                        () -> new NotFoundException(
                                "Hostel not found"
                        )
                );
    }

    private ActionResponse buildActionResponse(Hostel hostel,String message,String newStatus) {
        return ActionResponse.builder()
                .success(true)
                .message(message)
                .timestamp(LocalDateTime.now())
                .hostelId(hostel.getHostelId())
                .newStatus(newStatus)
                .build();
    }
    private int calculateTotalPages(int totalElements,int pageSize) {
        return totalElements == 0 ? 0 : (totalElements + pageSize - 1) / pageSize;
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
