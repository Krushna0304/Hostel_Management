package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.annotation.QuotaLimit;
import com.krunity.HostelManagment.dto.CreateHostelRequest;
import com.krunity.HostelManagment.dto.HostelResponse;
import com.krunity.HostelManagment.dto.RoomResponse;
import com.krunity.HostelManagment.dto.UserResponse;
import com.krunity.HostelManagment.service.HostelService;
import com.krunity.HostelManagment.service.RoomService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor 
@PreAuthorize("hasRole('OWNER')")
public class OwnerHostelController {

    private final HostelService hostelService;
    private final RoomService roomService;

    @GetMapping({"/hostels", "/owner/hostels"})
    public ResponseEntity<List<HostelResponse>> getOwnerHostels() {
        List<HostelResponse> hostels = hostelService.getAllHostelsForCurrentUser();
        return ResponseEntity.ok(hostels);
    }

    @QuotaLimit("HOSTELS")
    @PostMapping("/hostels")
    public ResponseEntity<Void> createHostel(@RequestBody @Valid CreateHostelRequest createHostelRequest) {
        hostelService.createHostel(createHostelRequest);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/hostels/{hostelId}")
    public ResponseEntity<HostelResponse> getMyHostelDetails(@PathVariable @NotBlank @Size(min = 36, max = 36) String hostelId) {
        HostelResponse hostelResponse = hostelService.getMyHostelDetails(hostelId);
        return ResponseEntity.ok(hostelResponse);
    }

    @PutMapping("/hostels/{hostelId}")
    public ResponseEntity<HostelResponse> updateHostel(
            @PathVariable @NotBlank @Size(min = 36, max = 36) String hostelId,
            @RequestBody @Valid CreateHostelRequest createHostelRequest
    ) {
        HostelResponse hostelResponse = hostelService.updateHostel(hostelId, createHostelRequest);
        return ResponseEntity.ok(hostelResponse);
    }

    @DeleteMapping("/hostels/{hostelId}")
    public ResponseEntity<Void> deleteHostel(@PathVariable @NotBlank @Size(min = 36, max = 36) String hostelId) {
        hostelService.deleteHostel(hostelId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @GetMapping("/owner/hostels/{hostelId}/rooms")
    public ResponseEntity<List<RoomResponse>> getHostelRooms(@PathVariable @NotBlank @Size(min = 36, max = 36) String hostelId) {
        UUID hostelUuid = UUID.fromString(hostelId);
        hostelService.getMyHostelDetails(hostelId);

        List<RoomResponse> rooms = roomService.getRoomsByHostel(hostelUuid);
        return ResponseEntity.ok(rooms);
    }

    @GetMapping("/owner/hostels/{hostelId}/tenants")
    public ResponseEntity<List<UserResponse>> getHostelTenants(@PathVariable @NotBlank @Size(min = 36, max = 36) String hostelId) {
        UUID hostelUuid = UUID.fromString(hostelId);
        hostelService.getMyHostelDetails(hostelId);

        List<UserResponse> tenants = roomService.getTenantsByHostel(hostelUuid);
        return ResponseEntity.ok(tenants);
    }
}
