package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.SystemConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemConfigurationRepository extends JpaRepository<SystemConfiguration, Long> {
}
