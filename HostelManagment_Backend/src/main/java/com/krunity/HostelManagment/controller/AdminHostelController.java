package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminHostelDto.ActionResponse;
import com.krunity.HostelManagment.dto.AdminHostelDto.ApproveRequest;
import com.krunity.HostelManagment.dto.AdminHostelDto.HealthResponse;
import com.krunity.HostelManagment.dto.AdminHostelDto.HostelDetail;
import com.krunity.HostelManagment.dto.AdminHostelDto.HostelFilter;
import com.krunity.HostelManagment.dto.AdminHostelDto.HostelListResponse;
import com.krunity.HostelManagment.dto.AdminHostelDto.ReactivateRequest;
import com.krunity.HostelManagment.dto.AdminHostelDto.SuspendRequest;
import com.krunity.HostelManagment.service.AdminHostelService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Admin Hostel Management Controller
 * Handles hostel list, filtering, details, approval, suspension, and reactivation
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/hostels")
@PreAuthorize("hasRole('ADMIN')")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class AdminHostelController {

    private final AdminHostelService adminHostelService;

//  Get list of all hostels with filtering and pagination
    @GetMapping("/list")
    public ResponseEntity<HostelListResponse> listHostels(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        HostelFilter filter = HostelFilter.builder()
                .search(search)
                .status(status)
                .ownerId(ownerId)
                .pageNumber(page)
                .pageSize(size)
                .sortBy(sortBy)
                .sortDirection(sortDir)
                .build();

        return ResponseEntity.ok(adminHostelService.getAllHostels(filter));
    }

    
//  Get hostels by status (ACTIVE, SUSPENDED, PENDING_APPROVAL)
    @GetMapping("/status/{status}")
    public ResponseEntity<HostelListResponse> getHostelsByStatus(
            @PathVariable String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "created_at") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        HostelFilter filter = HostelFilter.builder()
                .search(search)
                .pageNumber(page)
                .pageSize(size)
                .sortBy(sortBy)
                .sortDirection(sortDir)
                .build();

        return ResponseEntity.ok(adminHostelService.getHostelsByStatus(status, filter));
    }

//  Get hostel details by ID
    @GetMapping("/{hostelId}")
    public ResponseEntity<HostelDetail> getHostelDetail(@PathVariable UUID hostelId) {
        return ResponseEntity.ok(adminHostelService.getHostelDetail(hostelId));
    }

//  Approve a pending hostel
    @PostMapping("/{hostelId}/approve")
    public ResponseEntity<ActionResponse> approveHostel(
            @PathVariable UUID hostelId,
            @RequestBody(required = false) ApproveRequest body) {

        ApproveRequest request = ApproveRequest.builder()
                .hostelId(hostelId)
                .reason(body != null && body.getReason() != null ? body.getReason() : "Approved by admin")
                .build();

        return ResponseEntity.ok(adminHostelService.approveHostel(request));
    }

//  Suspend a hostel
    @PostMapping("/{hostelId}/suspend")
    public ResponseEntity<ActionResponse> suspendHostel(
            @PathVariable UUID hostelId,
            @RequestBody(required = false) SuspendRequest body) {

        SuspendRequest request = SuspendRequest.builder()
                .hostelId(hostelId)
                .reason(body != null && body.getReason() != null ? body.getReason() : "Suspended by admin")
                .build();

        return ResponseEntity.ok(adminHostelService.suspendHostel(request));
    }

//  Reactivate a suspended hostel
    @PostMapping("/{hostelId}/reactivate")
    public ResponseEntity<ActionResponse> reactivateHostel(
            @PathVariable UUID hostelId,
            @RequestBody(required = false) ReactivateRequest body) {

        ReactivateRequest request = ReactivateRequest.builder()
                .hostelId(hostelId)
                .reason(body != null && body.getReason() != null ? body.getReason() : "Reactivated by admin")
                .build();

        return ResponseEntity.ok(adminHostelService.reactivateHostel(request));
    }

//  Health check
    @GetMapping("/health")
    public ResponseEntity<HealthResponse> health() {
        HealthResponse response = HealthResponse.builder()
                .success(true)
                .status("UP")
                .module("ADMIN_HOSTELS")
                .timestamp(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(response);
    }
}
