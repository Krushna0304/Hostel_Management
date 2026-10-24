package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AdminUserDto.CreateUserRequest;
import com.krunity.HostelManagment.dto.AdminUserDto.UserFilter;
import com.krunity.HostelManagment.dto.AdminUserDto.UserListResponse;
import com.krunity.HostelManagment.dto.AdminUserDto.UserSummary;
import com.krunity.HostelManagment.exception.AlreadyExistException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.Role;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.RoleRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import com.krunity.HostelManagment.util.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Administrative account directory and controlled account provisioning. */
@Service
public class AdminUserService {

    private static final Set<String> MANAGEABLE_ROLES = Set.of("ADMIN", "OWNER", "TENANT");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final CashPaymentOtpService cashPaymentOtpService;
    private final SubscriptionService subscriptionService;

    public AdminUserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            CashPaymentOtpService cashPaymentOtpService,
            SubscriptionService subscriptionService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.cashPaymentOtpService = cashPaymentOtpService;
        this.subscriptionService = subscriptionService;
    }

    @Transactional(readOnly = true)
    public UserListResponse getUsers(UserFilter requestedFilter) {
        UserFilter filter = normalizeFilter(requestedFilter);
        Page<User> userPage = userRepository.findAdminUsers(
                filter.getSearch(),
                filter.getRole(),
                filter.getAccountStatus(),
                PageRequest.of(filter.getPageNumber(), filter.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt")));

        return UserListResponse.builder()
                .users(userPage.getContent().stream().map(this::toSummary).toList())
                .totalElements(userPage.getTotalElements())
                .totalPages(userPage.getTotalPages())
                .currentPage(userPage.getNumber())
                .pageSize(userPage.getSize())
                .hasPreviousPage(userPage.hasPrevious())
                .hasNextPage(userPage.hasNext())
                .build();
    }

    @Transactional(readOnly = true)
    public List<String> getCreatableRoles() {
        return MANAGEABLE_ROLES.stream()
                .filter(role -> roleRepository.findByName(role).isPresent())
                .sorted()
                .toList();
    }

    @Transactional
    public UserSummary createUser(CreateUserRequest request) {
        String username = request.getUsername().trim();
        String phoneNumber = request.getPhoneNumber().trim();
        String roleName = normalizeRole(request.getRole());
        if (userRepository.existsByUsername(username)) {
            throw new AlreadyExistException("Username already exists.");
        }
        if (userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new AlreadyExistException("Phone number already exists.");
        }

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new NotFoundException("The selected role is not available."));
        User user = User.builder()
                .displayName(request.getDisplayName().trim())
                .username(username)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .phoneNumber(phoneNumber)
                .role(role)
                .isActive(request.isActive())
                .isAdmin("ADMIN".equals(roleName))
                .mfaEnabled(false)
                .build();
        User savedUser = userRepository.save(user);

        // Admin-provisioned owners need the same operational defaults as self-registered owners.
        if ("OWNER".equals(roleName)) {
            cashPaymentOtpService.seedDefaultsForOwner(savedUser.getUserId());
            subscriptionService.assignDefaultSubscriptionPlan(savedUser);
        }
        return toSummary(savedUser);
    }

    @Transactional
    public UserSummary updateAccountStatus(UUID userId, boolean active) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found."));
        if (user.isActive() == active) {
            return toSummary(user);
        }

        if (!active && userId.equals(SecurityUtils.getCurrentUserId())) {
            throw new IllegalArgumentException("You cannot deactivate your own administrator account.");
        }
        if (!active && isAdministrator(user) && userRepository.findActiveAdministratorsForUpdate().size() <= 1) {
            throw new IllegalArgumentException("At least one active administrator account must remain enabled.");
        }

        user.setActive(active);
        return toSummary(userRepository.save(user));
    }

    private UserSummary toSummary(User user) {
        return UserSummary.builder()
                .userId(user.getUserId())
                .displayName(user.getDisplayName())
                .username(user.getUsername())
                .phoneNumber(user.getPhoneNumber())
                .role(user.getRole() == null ? "" : user.getRole().getName())
                .active(user.isActive())
                .admin(user.isAdmin())
                .createdAt(user.getCreatedAt())
                .build();
    }

    private boolean isAdministrator(User user) {
        return user.isAdmin()
                || (user.getRole() != null && "ADMIN".equalsIgnoreCase(user.getRole().getName()));
    }

    private UserFilter normalizeFilter(UserFilter requestedFilter) {
        UserFilter filter = Objects.requireNonNullElseGet(requestedFilter, UserFilter::new);
        return UserFilter.builder()
                .search(filter.getSearch() == null ? "" : filter.getSearch().trim())
                .role(normalizeOptionalRole(filter.getRole()))
                .accountStatus(normalizeEnum(filter.getAccountStatus(), List.of("ACTIVE", "SUSPENDED"), ""))
                .pageNumber(Math.max(0, filter.getPageNumber() == null ? 0 : filter.getPageNumber()))
                .pageSize(Math.min(100, Math.max(1, filter.getPageSize() == null ? 20 : filter.getPageSize())))
                .build();
    }

    private String normalizeRole(String role) {
        String normalized = normalizeOptionalRole(role);
        if (normalized.isEmpty() || !MANAGEABLE_ROLES.contains(normalized)) {
            throw new IllegalArgumentException("Role must be ADMIN, OWNER, or TENANT.");
        }
        return normalized;
    }

    private String normalizeOptionalRole(String role) {
        String normalized = role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
        return MANAGEABLE_ROLES.contains(normalized) ? normalized : "";
    }

    private String normalizeEnum(String value, List<String> allowed, String fallback) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        return allowed.contains(normalized) ? normalized : fallback;
    }
}
