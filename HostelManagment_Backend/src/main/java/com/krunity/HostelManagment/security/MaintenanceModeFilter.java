package com.krunity.HostelManagment.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krunity.HostelManagment.service.SystemManagementService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

/**
 * Enforces the maintenance policy configured from the System Management module.
 * Administrators retain access so they can verify and end a maintenance window.
 */
@Component
public class MaintenanceModeFilter extends OncePerRequestFilter {
    private static final String LOGIN_PATH = "/users/login";
    private static final String SUBSCRIPTION_WEBHOOK_PATH = "/api/subscriptions/webhook";

    private final SystemManagementService systemManagementService;
    private final ObjectMapper objectMapper;

    public MaintenanceModeFilter(SystemManagementService systemManagementService, ObjectMapper objectMapper) {
        this.systemManagementService = systemManagementService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "GET".equalsIgnoreCase(request.getMethod())
                && "/".equals(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!systemManagementService.isMaintenanceModeEnabled()
                || isAllowedDuringMaintenance(request)
                || isAdministrator()) {
            filterChain.doFilter(request, response);
            return;
        }

        String message = systemManagementService.getMaintenanceSettings().message();
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType("application/json");
        objectMapper.writeValue(response.getOutputStream(), Map.of(
                "maintenanceMode", true,
                "message", message == null ? "The platform is currently undergoing scheduled maintenance." : message
        ));
    }

    private boolean isAllowedDuringMaintenance(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return HttpMethod.OPTIONS.matches(request.getMethod())
                || LOGIN_PATH.equals(uri)
                || SUBSCRIPTION_WEBHOOK_PATH.equals(uri)
                // A public outage or account-access request must remain possible during maintenance.
                || uri.startsWith("/api/support/external/");
    }

    private boolean isAdministrator() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
