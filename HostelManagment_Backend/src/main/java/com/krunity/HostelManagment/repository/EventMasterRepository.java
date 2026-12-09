package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.EventMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventMasterRepository extends JpaRepository<EventMaster, UUID> {
    List<EventMaster> findAllByOrderByEventNameAsc();

    Optional<EventMaster> findByEventNameAndActiveTrue(String eventName);

    boolean existsByEventName(String eventName);
}
