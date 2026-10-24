package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.AdminUserDto.CreateUserRequest;
import com.krunity.HostelManagment.dto.AdminUserDto.UserFilter;
import com.krunity.HostelManagment.exception.AlreadyExistException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.service.AdminUserService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Platform account administration. Every operation is restricted to administrators. */
@RestController
@RequestMapping("/admin/users")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
@PreAuthorize("hasRole('ADMIN')")
@Slf4j
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ResponseEntity<?> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String accountStatus,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        try {
            return ok(adminUserService.getUsers(UserFilter.builder()
                    .search(search)
                    .role(role)
                    .accountStatus(accountStatus)
                    .pageNumber(page)
                    .pageSize(size)
                    .build()));
        } catch (Exception exception) {
            return failure("Failed to list users", exception);
        }
    }

    @GetMapping("/roles")
    public ResponseEntity<?> creatableRoles() {
        try {
            return ok(adminUserService.getCreatableRoles());
        } catch (Exception exception) {
            return failure("Failed to load user roles", exception);
        }
    }

    @PostMapping
    public ResponseEntity<?> createUser(@Valid @RequestBody CreateUserRequest request) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(success(
                    "User account created successfully.", adminUserService.createUser(request)));
        } catch (AlreadyExistException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(message(false, exception.getMessage()));
        } catch (NotFoundException | IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(message(false, exception.getMessage()));
        } catch (Exception exception) {
            return failure("Failed to create user", exception);
        }
    }

    @PostMapping("/{userId}/activate")
    public ResponseEntity<?> activateUser(@PathVariable UUID userId) {
        return updateAccountStatus(userId, true);
    }

    @PostMapping("/{userId}/deactivate")
    public ResponseEntity<?> deactivateUser(@PathVariable UUID userId) {
        return updateAccountStatus(userId, false);
    }

    private ResponseEntity<?> updateAccountStatus(UUID userId, boolean active) {
        try {
            return ResponseEntity.ok(success(
                    active ? "User account activated." : "User account deactivated.",
                    adminUserService.updateAccountStatus(userId, active)));
        } catch (NotFoundException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(message(false, exception.getMessage()));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(message(false, exception.getMessage()));
        } catch (Exception exception) {
            return failure("Failed to update user account", exception);
        }
    }

    private ResponseEntity<?> ok(Object data) {
        return ResponseEntity.ok(success(null, data));
    }

    private Map<String, Object> success(String message, Object data) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        if (message != null) {
            response.put("message", message);
        }
        response.put("data", data);
        response.put("timestamp", LocalDateTime.now());
        return response;
    }

    private Map<String, Object> message(boolean success, String message) {
        return Map.of("success", success, "message", message, "timestamp", LocalDateTime.now());
    }

    private ResponseEntity<?> failure(String message, Exception exception) {
        log.error(message, exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(message(false, message));
    }
}
