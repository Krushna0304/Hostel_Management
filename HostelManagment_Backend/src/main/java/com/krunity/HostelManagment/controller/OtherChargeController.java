package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.OtherChargeResponse;
import com.krunity.HostelManagment.service.OtherChargeService;
import com.krunity.HostelManagment.service.UserService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor 
@RequestMapping("/api/other-charges")
@PreAuthorize("hasAnyRole('OWNER', 'TENANT')")
public class OtherChargeController {

    private final UserService userService;
    private final OtherChargeService otherChargeService;

    @GetMapping("/{chargeId}")
    public ResponseEntity<OtherChargeResponse> getChargeById(
            @PathVariable UUID chargeId,
            Authentication authentication) {
        UUID userId = userService.getCurrentUserId(authentication);

        if (authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_OWNER".equals(authority.getAuthority()))) {
            OtherChargeResponse charge = otherChargeService.getChargeById(chargeId);
            if (!userId.equals(charge.getOwnerId())) {
                throw new AccessDeniedException("You are not authorized to view this charge");
            }
            return ResponseEntity.ok(charge);
        }

        return ResponseEntity.ok(otherChargeService.getChargeByIdForTenant(chargeId, userId));
    }
}
