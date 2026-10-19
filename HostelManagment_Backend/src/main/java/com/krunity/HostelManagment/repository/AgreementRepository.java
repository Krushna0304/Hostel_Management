package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.enums.AgreementStatus;
import com.krunity.HostelManagment.model.Agreement;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AgreementRepository extends MongoRepository<Agreement, String> {
    Optional<Agreement> findByQrTokenAndQrUsedFalse(String token);
    Optional<Agreement> findByQrTokenAndQrUsedFalseAndQrExpiryAfter(String token, Instant now);
    List<Agreement> findByOwnerId(UUID ownerId);
    List<Agreement> findByUserId(UUID userId);
    Optional<Agreement> findByIdAndOwnerId(String id, UUID ownerId);
    List<Agreement> findByRoomIdAndStatusIn(UUID roomId, List<AgreementStatus> statuses);
    Optional<Agreement> findByRoomIdAndStatus(UUID roomId, AgreementStatus status);
    long countByRoomIdAndStatus(UUID roomId, AgreementStatus status);
    
    // Helper method to count agreements by owner
    default long countByOwnerId(UUID ownerId) {
        return findByOwnerId(ownerId).size();
    }
    
    // Helper method to find active agreement for a room
    default Optional<Agreement> findActiveAgreementByRoomId(UUID roomId) {
        return findByRoomIdAndStatus(roomId, AgreementStatus.ACTIVE);
    }

    // Admin Hostel Management Methods — look up by roomId set (agreements have no hostelId field)
    List<Agreement> findByRoomIdIn(Collection<UUID> roomIds);

    long countByRoomIdIn(Collection<UUID> roomIds);

    long countByRoomIdInAndStatusIn(Collection<UUID> roomIds, Collection<AgreementStatus> statuses);

    /**
     * Returns all agreements whose room belongs to the given hostel.
     * Callers must resolve hostelId → roomIds via RoomRepository first.
     */
    default List<Agreement> findByHostelRoomIds(Collection<UUID> roomIds) {
        if (roomIds == null || roomIds.isEmpty()) return List.of();
        return findByRoomIdIn(roomIds);
    }

    default long countByHostelRoomIds(Collection<UUID> roomIds) {
        if (roomIds == null || roomIds.isEmpty()) return 0;
        return countByRoomIdIn(roomIds);
    }

    default long countByHostelRoomIdsAndStatuses(Collection<UUID> roomIds, Collection<AgreementStatus> statuses) {
        if (roomIds == null || roomIds.isEmpty()) return 0;
        return countByRoomIdInAndStatusIn(roomIds, statuses);
    }
    
    // ─── Admin Report Queries (Optimized) ────────────────────────────────────
    
    /**
     * Find agreements created within date range for reporting
     */
    List<Agreement> findByCreatedAtBetween(Instant dateFrom, Instant dateTo);
    
    /**
     * Count agreements by status within date range
     */
    long countByCreatedAtBetweenAndStatus(Instant dateFrom, Instant dateTo, AgreementStatus status);
    
    /**
     * Find agreements by status
     */
    List<Agreement> findByStatus(AgreementStatus status);
}


