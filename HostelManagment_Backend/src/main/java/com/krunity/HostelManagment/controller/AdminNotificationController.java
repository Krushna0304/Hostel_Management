package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.enums.NotificationType;
import com.krunity.HostelManagment.model.PlanExpiryNotification;
import com.krunity.HostelManagment.repository.PlanExpiryNotificationRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Read-only platform-wide notification delivery monitoring for administrators. */
@RestController
@RequestMapping("/admin/notifications")
@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")
public class AdminNotificationController {
    private final PlanExpiryNotificationRepository repository;

    public AdminNotificationController(PlanExpiryNotificationRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasRole('ADMIN')")
    public DeliverySummary summary() {
        return new DeliverySummary(repository.count(), count(PlanExpiryNotification.DeliveryStatus.PENDING),
                count(PlanExpiryNotification.DeliveryStatus.SENT), count(PlanExpiryNotification.DeliveryStatus.DELIVERED),
                count(PlanExpiryNotification.DeliveryStatus.FAILED), count(PlanExpiryNotification.DeliveryStatus.CANCELLED));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public DeliveryPage list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) PlanExpiryNotification.DeliveryStatus status,
            @RequestParam(required = false) NotificationType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        if (page < 0) throw new IllegalArgumentException("page must be zero or greater");
        int safeSize = Math.min(Math.max(size, 1), 100);
        if (from != null && to != null && from.isAfter(to)) throw new IllegalArgumentException("from must not be after to");

        Specification<PlanExpiryNotification> filters = (root, queryRoot, cb) -> cb.conjunction();
        if (status != null) filters = filters.and((root, queryRoot, cb) -> cb.equal(root.get("deliveryStatus"), status));
        if (type != null) filters = filters.and((root, queryRoot, cb) -> cb.equal(root.get("notificationType"), type));
        if (from != null) filters = filters.and((root, queryRoot, cb) -> cb.greaterThanOrEqualTo(root.get("scheduledDate"), from));
        if (to != null) filters = filters.and((root, queryRoot, cb) -> cb.lessThanOrEqualTo(root.get("scheduledDate"), to));
        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim().toLowerCase() + "%";
            filters = filters.and((root, queryRoot, cb) -> cb.or(
                    cb.like(cb.lower(root.join("tenant").get("displayName")), pattern),
                    cb.like(cb.lower(root.get("agreementId")), pattern)));
        }

        var result = repository.findAll(filters, PageRequest.of(page, safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("scheduledDate"))));
        List<DeliveryRecord> records = result.getContent().stream().map(record -> new DeliveryRecord(
                record.getNotificationId(), record.getTenant() == null ? null : record.getTenant().getDisplayName(),
                record.getAgreementId(), record.getNotificationType(), record.getScheduledDate(), record.getSentAt(),
                record.getDeliveryStatus(), record.getRetryCount(), record.getMaxRetries(), record.getCreatedAt(),
                record.getUpdatedAt())).toList();
        return new DeliveryPage(records, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.hasNext(), result.hasPrevious());
    }

    private long count(PlanExpiryNotification.DeliveryStatus status) {
        return repository.countByDeliveryStatus(status);
    }

    public record DeliverySummary(long total, long pending, long sent, long delivered, long failed, long cancelled) {}
    public record DeliveryRecord(UUID notificationId, String tenantName, String agreementId,
                                 NotificationType type, LocalDate scheduledDate, LocalDateTime sentAt,
                                 PlanExpiryNotification.DeliveryStatus status, Integer retryCount,
                                 Integer maxRetries, LocalDateTime createdAt, LocalDateTime updatedAt) {}
    public record DeliveryPage(List<DeliveryRecord> notifications, int currentPage, int pageSize,
                               long totalElements, int totalPages, boolean hasNextPage,
                               boolean hasPreviousPage) {}
}
