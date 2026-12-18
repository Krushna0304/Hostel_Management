package com.krunity.HostelManagment.security;

import com.krunity.HostelManagment.security.JwtUtils;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
public class JwtFilter extends OncePerRequestFilter {
    private final JwtUtils jwtUtil;
    private final UserRepository userRepository;
    public JwtFilter(JwtUtils jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil; this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        String authHeader = req.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
                
        String requestURI = req.getRequestURI();
        
        log.debug("Request URI: {}, Auth header present: {}", requestURI, authHeader != null);

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            log.debug("Token extracted, length: {}", token.length());

            if (jwtUtil.validateToken(token)) {
                String username = jwtUtil.getSubjectFromToken(token);
                log.debug("Token valid for user: {}", username);
                
                // Check if this is an MFA challenge token
                if (jwtUtil.isMfaChallengeToken(token)) {
                    String requestPath = req.getRequestURI();
                    log.debug("MFA challenge token detected for path: {}", requestPath);
                    
                    // Only allow access to MFA verification endpoints
                    if (!isVerificationEndpoint(requestPath)) {
                        res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        res.setContentType("application/json");
                        res.getWriter().write("{\"error\":\"Full authentication required for MFA management operations\"}");
                        log.warn("Challenge token blocked from management endpoint: {}", requestPath);
                        return;
                    }
                    
                    // Set minimal auth context for MFA verification endpoints
                    var userOpt = userRepository.findByUsername(username);
                    if (userOpt.isPresent()) {
                        User user = userOpt.get();
                        if (rejectInactiveUser(user, res, requestURI)) {
                            return;
                        }
                        UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                user, null, List.of(new SimpleGrantedAuthority("ROLE_MFA_PENDING")));
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(req));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                        log.debug("MFA challenge authentication set for user: {}", username);
                    }
                    chain.doFilter(req, res);
                    return;
                }
                
                // Normal token processing
                var userOpt = userRepository.findByUsername(username);

                if (userOpt.isPresent()) {
                    User user = userOpt.get();
                    if (rejectInactiveUser(user, res, requestURI)) {
                        return;
                    }
                    log.debug("User authenticated: {}, role: {}", user.getUsername(), user.getRole());

                    String roleName = user.getRole() != null ? user.getRole().getName() : null;
                    List<SimpleGrantedAuthority> authorities = roleName == null
                        ? List.of()
                        : List.of(new SimpleGrantedAuthority(
                            roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName));

                    // Preserve the User principal so existing helpers can read the user id.
                    UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(user, null, authorities);

                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(req));

                    // Set the authentication in SecurityContext
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    log.debug("Authentication set successfully for user: {}", username);
                } else {
                    log.warn("User not found for username: {}", username);
                }
            } else {
                log.warn("JWT token validation failed for URI: {}", requestURI);
            }
        } else {
            log.trace("No Authorization header for URI: {}", requestURI);
        }

        // Continue with the filter chain
        chain.doFilter(req, res);
    }

    private boolean rejectInactiveUser(User user, HttpServletResponse res, String requestURI) throws IOException {
        if (user.isActive()) {
            return false;
        }

        SecurityContextHolder.clearContext();
        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        res.setContentType("application/json");
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write("{\"message\":\"This account is inactive. Please contact your administrator.\"}");
        log.warn("Blocked request from inactive user: username={}, uri={}", user.getUsername(), requestURI);
        return true;
    }

    /**
     * Check if the request path is one of the allowed verification endpoints
     */
    private boolean isVerificationEndpoint(String path) {
        return path.equals("/api/mfa/verify") ||
               path.equals("/api/mfa/sms/send") ||
               path.equals("/api/mfa/sms/verify");
    }

}
