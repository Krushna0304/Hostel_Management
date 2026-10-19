package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.model.MfaAuditEvent;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.MfaAuditEventRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MfaAuditService {
    
    private final MfaAuditEventRepository auditEventRepository;
    
    /**
     * Log an MFA audit event
     * @param userId User ID
     * @param eventType Type of event (TOTP_ENROLL, TOTP_VERIFY, SMS_SEND, SMS_VERIFY, RECOVERY_USE, MFA_DISABLE, etc.)
     * @param success Whether the operation succeeded
     * @param request HTTP request for IP and user agent (can be null)
     */
    @Transactional
    public void logEvent(UUID userId, String eventType, boolean success, HttpServletRequest request) {
        String ipAddress = null;
        String userAgent = null;
        
        if (request != null) {
            ipAddress = extractIpAddress(request);
            userAgent = request.getHeader("User-Agent");
            if (userAgent != null && userAgent.length() > 500) {
                userAgent = userAgent.substring(0, 500); // Truncate long user agents
            }
        }
        
        MfaAuditEvent event = MfaAuditEvent.builder()
                .userId(userId)
                .eventType(eventType)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .success(success)
                .build();
        
        auditEventRepository.save(event);
        log.info("MFA audit event logged: user={}, event={}, success={}, ip={}", 
                userId, eventType, success, ipAddress);
    }
    
    /**
     * Convenience method for logging events for a User object
     */
    @Transactional
    public void logEvent(User user, String eventType, boolean success, HttpServletRequest request) {
        logEvent(user.getUserId(), eventType, success, request);
    }
    
    /**
     * Extract real IP address from request, considering proxy headers
     */
    private String extractIpAddress(HttpServletRequest request) {
        String[] headerNames = {
            "X-Forwarded-For",
            "Proxy-Client-IP",
            "WL-Proxy-Client-IP",
            "HTTP_X_FORWARDED_FOR",
            "HTTP_X_FORWARDED",
            "HTTP_X_CLUSTER_CLIENT_IP",
            "HTTP_CLIENT_IP",
            "HTTP_FORWARDED_FOR",
            "HTTP_FORWARDED",
            "HTTP_VIA",
            "REMOTE_ADDR"
        };
        
        for (String header : headerNames) {
            String ip = request.getHeader(header);
            if (ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
                // X-Forwarded-For can contain multiple IPs, take the first one
                if (ip.contains(",")) {
                    ip = ip.split(",")[0].trim();
                }
                return ip;
            }
        }
        
        return request.getRemoteAddr();
    }
}
