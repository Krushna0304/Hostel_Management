package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminAgreementMonitoringDto;
import com.krunity.HostelManagment.model.Agreement;
import com.krunity.HostelManagment.model.Room;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.AgreementRepository;
import com.krunity.HostelManagment.repository.RoomRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Read-only platform-wide agreement monitoring for administrators. */
@RestController
@RequestMapping("/admin/agreements")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class AdminAgreementController {

    private final AgreementRepository agreementRepository;
    private final UserRepository userRepository;
    private final RoomRepository roomRepository;

    public AdminAgreementController(AgreementRepository agreementRepository,
                                    UserRepository userRepository,
                                    RoomRepository roomRepository) {
        this.agreementRepository = agreementRepository;
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
    }

    /** Returns agreements across every owner; this controller exposes no mutations. */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public java.util.List<AdminAgreementMonitoringDto> listAllAgreements() {
        var agreements = agreementRepository.findAll();
        var userIds = agreements.stream().map(Agreement::getUserId).filter(id -> id != null).collect(Collectors.toSet());
        agreements.stream().map(Agreement::getOwnerId).filter(id -> id != null).forEach(userIds::add);
        var roomIds = agreements.stream().map(Agreement::getRoomId).filter(id -> id != null).collect(Collectors.toSet());

        Map<UUID, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getUserId, Function.identity()));
        Map<UUID, Room> rooms = roomRepository.findAllById(roomIds).stream()
                .collect(Collectors.toMap(Room::getRoomId, Function.identity()));

        return agreements.stream().map(agreement -> {
            User tenant = users.get(agreement.getUserId());
            User owner = users.get(agreement.getOwnerId());
            Room room = rooms.get(agreement.getRoomId());
            String hostelName = room != null && room.getHostel() != null ? room.getHostel().getHostelName() : null;
            String roomNumber = room != null ? room.getRoomNumber() : null;
            return new AdminAgreementMonitoringDto(
                    agreement.getId(), agreement.getType(), agreement.getStatus(), agreement.getOwnerId(),
                    owner == null ? null : owner.getDisplayName(), agreement.getUserId(),
                    tenant == null ? null : tenant.getDisplayName(), tenant == null ? null : tenant.getPhoneNumber(),
                    hostelName, roomNumber, agreement.getStartDate(), agreement.getEndDate(), agreement.getRent(),
                    agreement.getDeposit(), agreement.getCreatedAt(), agreement.getActivatedAt());
        }).toList();
    }
}
