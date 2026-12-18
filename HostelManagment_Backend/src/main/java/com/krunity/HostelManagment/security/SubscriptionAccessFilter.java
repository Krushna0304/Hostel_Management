package com.krunity.HostelManagment.security;

import com.krunity.HostelManagment.enums.SubscriptionAccessDecision;
import com.krunity.HostelManagment.service.SubscriptionService;
import com.krunity.HostelManagment.model.User;
import org.springframework.beans.factory.ObjectProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Prevents an expired owner JWT from being used outside subscription recovery. */
@Component
public class SubscriptionAccessFilter extends OncePerRequestFilter {

    private final ObjectProvider<SubscriptionService> subscriptionServiceProvider;

    public SubscriptionAccessFilter(ObjectProvider<SubscriptionService> subscriptionServiceProvider) {
        this.subscriptionServiceProvider = subscriptionServiceProvider;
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
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String requestUri = request.getRequestURI();

        if (authentication != null
                && authentication.getPrincipal() instanceof User user
                && user.getRole() != null
                && "OWNER".equalsIgnoreCase(user.getRole().getName())
                && !isRecoveryRequest(requestUri)) {
            // Resolve the service only after SecurityConfig and its PasswordEncoder are initialized.
            SubscriptionAccessDecision decision = subscriptionServiceProvider.getObject().checkAccess(user.getUserId());
            if (!decision.allowed()) {
                response.setStatus(HttpServletResponse.SC_PAYMENT_REQUIRED);
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"" + decision.message() + "\",\"subscriptionStatus\":\""
                        + decision.result().name() + "\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean isRecoveryRequest(String requestUri) {
        return requestUri.startsWith("/api/subscriptions/")
                || requestUri.startsWith("/api/support/")
                || requestUri.startsWith("/users/")
                || requestUri.equals("/api/owner/subscription/current")
                || requestUri.equals("/api/owner/subscription/summary")
                || requestUri.equals("/api/owner/subscription/create-payment-order")
                || requestUri.equals("/api/owner/subscription/verify-payment")
                || requestUri.equals("/api/owner/subscription/payment-failed")
                || requestUri.equals("/api/owner/subscription/activate-free");
    }
}
