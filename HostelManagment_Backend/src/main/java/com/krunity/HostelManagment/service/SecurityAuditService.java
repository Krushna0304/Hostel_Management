package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.Mapper.SecurityEventMapper;
import com.krunity.HostelManagment.dto.SecurityEventDto;
import com.krunity.HostelManagment.model.SecurityAuditEvent;
import com.krunity.HostelManagment.repository.SecurityAuditEventRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class SecurityAuditService {
    private final SecurityAuditEventRepository repository;
    private final UserRepository userRepository;

    @Transactional
    public void recordLogin(String username, boolean success, HttpServletRequest request) {
        try {
            var user = username == null ? null : userRepository.findByUsername(username).orElse(null);
            String safeUsername = username == null ? null : username.substring(0, Math.min(username.length(), 100));
            String agent = request == null ? null : request.getHeader("User-Agent");
            if (agent != null && agent.length() > 500) agent = agent.substring(0, 500);
            repository.save(SecurityAuditEvent.builder()
                    .userId(user == null ? null : user.getUserId())
                    .username(safeUsername)
                    .eventType("LOGIN")
                    .success(success)
                    .ipAddress(request == null ? null : request.getRemoteAddr())
                    .userAgent(agent)
                    .build());
        } catch (Exception exception) {
            // Audit persistence must not change authentication behavior.
            log.error("Unable to persist login audit event", exception);
        }
    }

    @Transactional(readOnly = true)
    public Page<SecurityEventDto> search(String query, Boolean success, String eventType,
                                         LocalDateTime fromTime, LocalDateTime toTime, Pageable pageable) {
        Specification<SecurityAuditEvent> filters = (root, criteriaQuery, builder) -> builder.conjunction();
        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim().toLowerCase() + "%";
            filters = filters.and((root, criteriaQuery, builder) ->
                    builder.like(builder.lower(root.get("username")), pattern));
        }
        if (success != null) {
            filters = filters.and((root, criteriaQuery, builder) -> builder.equal(root.get("success"), success));
        }
        if (eventType != null && !eventType.isBlank()) {
            filters = filters.and((root, criteriaQuery, builder) -> builder.equal(root.get("eventType"), eventType));
        }
        if (fromTime != null) {
            filters = filters.and((root, criteriaQuery, builder) -> builder.greaterThanOrEqualTo(root.get("createdAt"), fromTime));
        }
        if (toTime != null) {
            filters = filters.and((root, criteriaQuery, builder) -> builder.lessThan(root.get("createdAt"), toTime));
        }
        return repository.findAll(filters, pageable).map(SecurityEventMapper::toDto);
    }


}
