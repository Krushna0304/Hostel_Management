package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.SubscriptionAccessDecision;
import com.krunity.HostelManagment.enums.SubscriptionAccessResult;
import com.krunity.HostelManagment.Mapper.UserMapper;
import com.krunity.HostelManagment.security.JwtUtils;
import com.krunity.HostelManagment.dto.LoginRequest;
import com.krunity.HostelManagment.dto.CreateUserRequest;
import com.krunity.HostelManagment.dto.LoginResponse;
import com.krunity.HostelManagment.dto.MfaChallengeTokenResponse;
import com.krunity.HostelManagment.dto.UpdateProfileRequest;
import com.krunity.HostelManagment.dto.UserResponse;
import com.krunity.HostelManagment.exception.AlreadyExistException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.UnauthorizedException;
import com.krunity.HostelManagment.exception.SubscriptionRequiredException;
import com.krunity.HostelManagment.model.Role;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.RoleRepository;
import com.krunity.HostelManagment.repository.UserRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.Locale;
import java.util.Set;

@Service
public class UserService {
    private static final Set<String> SELF_SERVICE_ROLES = Set.of("OWNER", "TENANT");
    private final JwtUtils jwtUtils;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CashPaymentOtpService cashPaymentOtpService;
    private final SubscriptionService subscriptionService;

    public UserService( UserRepository userRepository, RoleRepository roleRepository,
                        JwtUtils jwtUtils, PasswordEncoder passwordEncoder,
                        CashPaymentOtpService cashPaymentOtpService,
                        SubscriptionService subscriptionService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.jwtUtils = jwtUtils;
        this.passwordEncoder = passwordEncoder;
        this.cashPaymentOtpService = cashPaymentOtpService;
        this.subscriptionService = subscriptionService;
    }

    public UUID getCurrentUserId(Authentication authentication) {
        String username = authentication.getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
        return user.getUserId();
    }

    public User getUserById(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found with ID: " + userId));
    }
    
    public UserResponse getUser(String username) {
        User user = userRepository.findByUsername(username).orElseThrow(
                () -> new NotFoundException("User not found with username: " + username)
        );
        return UserMapper.toResponse(user);
    }

    public UserResponse getUser(String username, String roleName) {
        Role role = roleRepository.findByName(roleName).orElseThrow(
                () -> new NotFoundException("Role not found")
        );
        User user = userRepository.findByUsernameAndRole(username, role).orElseThrow(
                () -> new NotFoundException("User not found")
        );
        return UserMapper.toResponse(user);
    }

    @Transactional
    public void createUser(CreateUserRequest createUserRequest) {
        String roleName = createUserRequest.getRole().trim().toUpperCase(Locale.ROOT);
        if (!SELF_SERVICE_ROLES.contains(roleName)) {
            throw new UnauthorizedException("Administrator accounts can only be created by an existing administrator.");
        }
        if (userRepository.existsByUsername(createUserRequest.getUsername()))
            throw new AlreadyExistException("Username already exists");

        if (userRepository.existsByPhoneNumber(createUserRequest.getPhoneNumber()))
            throw new AlreadyExistException("Phone Number already exists");

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new NotFoundException("Role not found"));

        String hashedPassword = passwordEncoder.encode(createUserRequest.getPassword());
        User user = UserMapper.toEntity(createUserRequest, role, hashedPassword);
        userRepository.save(user);

        if ("OWNER".equalsIgnoreCase(role.getName())) {
            cashPaymentOtpService.seedDefaultsForOwner(user.getUserId());
            subscriptionService.assignDefaultSubscriptionPlan(user);
        }
    }

    public UserResponse updateUser(String username, CreateUserRequest createUserRequest) {
        User user = userRepository.findByUsername(username).orElseThrow(
                () -> new NotFoundException()
        );
        Role role = roleRepository.findByName(createUserRequest.getRole()).orElseThrow(
                () -> new NotFoundException("Role not found with role Name: " + createUserRequest.getRole())
        );

        user.setUsername(createUserRequest.getUsername());
        user.setActive(createUserRequest.getIsActive());
        user.setDisplayName(createUserRequest.getDisplayName());
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode(createUserRequest.getPassword()));
        userRepository.save(user);
        return UserMapper.toResponse(user);
    }

    public void deleteUser(String username) {
        User user = userRepository.findByUsername(username).orElseThrow(
                () -> new NotFoundException("User not found with username: " + username)
        );
        userRepository.delete(user);
    }

    public UserResponse updateProfile(String username, UpdateProfileRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found with username: " + username));

        if (!user.getPhoneNumber().equals(request.getPhoneNumber())) {
            if (userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
                throw new AlreadyExistException("Phone number already exists");
            }
        }

        user.setDisplayName(request.getDisplayName());
        user.setPhoneNumber(request.getPhoneNumber());

        if (request.getNewPassword() != null && !request.getNewPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        }

        userRepository.save(user);
        return UserMapper.toResponse(user);
    }


    public Object loginUser(LoginRequest loginRequest) {
            User user = userRepository.findByUsername(loginRequest.getUsername()).orElseThrow(
                    () -> new NotFoundException("User not found")
            );

            boolean passwordMatch = passwordEncoder.matches(loginRequest.getPassword(), user.getPasswordHash());
            boolean roleMatch = user.getRole().getName().equals(loginRequest.getRole());

            if (!passwordMatch || !roleMatch) {
                throw new NotFoundException("Invalid Credentials");
            }

            if (!user.isActive()) {
                throw new UnauthorizedException("Not Active User");
            }

            // Check if MFA is enabled
            if (user.isMfaEnabled()) {
                String challengeToken = jwtUtils.generateMfaChallengeToken(user.getUsername());
                return MfaChallengeTokenResponse.builder()
                        .challengeToken(challengeToken)
                        .mfaMethod(user.getMfaMethod())
                        .build();
            }

            // Check subscription for OWNER role
            if ("OWNER".equalsIgnoreCase(user.getRole().getName())) {
                SubscriptionAccessDecision decision = subscriptionService.checkAccess(user.getUserId());

                // Recoverable subscription states receive a token restricted by the client to checkout.
                // A suspended account may inspect its status but cannot purchase a plan.
                if (!decision.allowed()) {
                    String token = jwtUtils.generateToken(loginRequest.getUsername());
                    return LoginResponse.builder()
                            .token(token)
                            .subscriptionStatus(decision.result().name())
                            .paymentRequired(decision.result() != SubscriptionAccessResult.SUSPENDED)
                            .build();
                }

                // Allow login with active subscription
                String token = jwtUtils.generateToken(loginRequest.getUsername());
                return LoginResponse.builder()
                        .token(token)
                        .subscriptionStatus(decision.result().name())
                        .paymentRequired(false)
                        .build();
            }

            // Non-OWNER users don't need subscription check
            String token = jwtUtils.generateToken(loginRequest.getUsername());
            return LoginResponse.builder()
                    .token(token)
                    .subscriptionStatus(null)
                    .paymentRequired(false)
                    .build();
        }
}
