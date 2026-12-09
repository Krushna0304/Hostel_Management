package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.CreateUserRequest;
import com.krunity.HostelManagment.dto.LoginRequest;
import com.krunity.HostelManagment.dto.UpdateProfileRequest;
import com.krunity.HostelManagment.dto.UserResponse;
import com.krunity.HostelManagment.service.UserService;
import com.krunity.HostelManagment.service.SecurityAuditService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/users")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class UserController {

    //CURD operations for User

    private final UserService userService;
    private final SecurityAuditService securityAuditService;
    public UserController(UserService userService, SecurityAuditService securityAuditService) {
        this.userService = userService;
        this.securityAuditService = securityAuditService;
    }

    //create User
    @PostMapping
    public ResponseEntity<?> createUser(@RequestBody @Valid CreateUserRequest createUserRequest) {
            userService.createUser(createUserRequest);
            return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody @Valid LoginRequest request, HttpServletRequest httpRequest) {
        try{
            var response = userService.loginUser(request);
            securityAuditService.recordLogin(request.getUsername(), true, httpRequest);
            return ResponseEntity.ok(response);
        } catch (RuntimeException exception) {
            securityAuditService.recordLogin(request.getUsername(), false, httpRequest);
            throw exception;
        }
    }

    //Get User
    @GetMapping("/{username}")
    @PreAuthorize("authentication.principal.username == #username or hasAnyRole('ADMIN', 'OWNER')")
    public ResponseEntity<UserResponse> getUser(@PathVariable @NotBlank @Size(min = 2, max = 100) String username) {
            return ResponseEntity.ok(userService.getUser(username));
    }

    //Get user by username and role
    @GetMapping("/{username}/role/{roleName}")
    @PreAuthorize("authentication.principal.username == #username or hasAnyRole('ADMIN', 'OWNER')")
    public ResponseEntity<UserResponse> getUserBy(@PathVariable @NotBlank @Size(min = 2, max = 100) String username,@PathVariable @NotBlank @Size(min = 2, max = 100) String roleName) {
            return ResponseEntity.ok(userService.getUser(username,roleName));
    }

    @DeleteMapping("/{username}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deleteUser(@PathVariable @NotBlank @Size(min = 2, max = 100) String username) {
            userService.deleteUser(username);
            return ResponseEntity.noContent().build();
    }

    // Update profile (displayName, phoneNumber, optional password)
    @PatchMapping("/{username}/profile")
    @PreAuthorize("authentication.principal.username == #username or hasRole('ADMIN')")
    public ResponseEntity<?> updateProfile(
            @PathVariable @NotBlank @Size(min = 2, max = 100) String username,
            @RequestBody @Valid UpdateProfileRequest request) {
            UserResponse userResponse = userService.updateProfile(username, request);
            return ResponseEntity.ok(userResponse);
    }
}
