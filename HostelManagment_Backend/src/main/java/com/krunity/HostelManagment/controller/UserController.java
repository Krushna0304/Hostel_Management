package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.CreateUserRequest;
import com.krunity.HostelManagment.dto.LoginRequest;
import com.krunity.HostelManagment.dto.LoginResponse;
import com.krunity.HostelManagment.dto.UpdateProfileRequest;
import com.krunity.HostelManagment.dto.UserResponse;
import com.krunity.HostelManagment.exception.AlreadyExistException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.service.UserService;
import com.krunity.HostelManagment.service.SecurityAuditService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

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
            return ResponseEntity.status(201).build();
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody @Valid LoginRequest loginRequest, HttpServletRequest request) {
        Object response;
        try {
            response = userService.loginUser(loginRequest);
            securityAuditService.recordLogin(loginRequest.getUsername(), true, request);
            return ResponseEntity.status(200).body(response);
        } catch (RuntimeException exception) {
            securityAuditService.recordLogin(loginRequest.getUsername(), false, request);
            throw exception;
        }
    }

    //Get User
    @GetMapping("/{username}")
    @PreAuthorize("authentication.principal.username == #username or hasRole('ADMIN')")
    public ResponseEntity<UserResponse> getUser(@PathVariable String username) {
        try{
            UserResponse userResponse = userService.getUser(username);
            return ResponseEntity.status(200).body(userResponse);
        }catch(Exception ex){
            return ResponseEntity.status(500).build();
        }
    }


    //Get user by username and role
    @GetMapping("/{username}/role/{roleName}")
    @PreAuthorize("authentication.principal.username == #username or hasRole('ADMIN')")
    public ResponseEntity<UserResponse> getUserBy(@PathVariable String username,@PathVariable String roleName) {
            UserResponse userResponse = userService.getUser(username,roleName);
            return ResponseEntity.status(200).body(userResponse);
    }

    @DeleteMapping("/{username}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> deleteUser(@PathVariable String username) {
        try{
            userService.deleteUser(username);
            return ResponseEntity.noContent().build();
        }catch(Exception ex){
            return ResponseEntity.status(500).build();
        }
    }

    // Update profile (displayName, phoneNumber, optional password)
    @PatchMapping("/{username}/profile")
    @PreAuthorize("authentication.principal.username == #username or hasRole('ADMIN')")
    public ResponseEntity<?> updateProfile(
            @PathVariable String username,
            @RequestBody @Valid UpdateProfileRequest request) {
        try {
            UserResponse userResponse = userService.updateProfile(username, request);
            return ResponseEntity.ok(userResponse);
        } catch (NotFoundException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        } catch (AlreadyExistException e) {
            return ResponseEntity.status(409).body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("message", "Failed to update profile: " + e.getMessage()));
        }
    }
}
