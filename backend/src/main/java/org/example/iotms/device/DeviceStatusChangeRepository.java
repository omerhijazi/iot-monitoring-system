package org.example.iotms.device;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceStatusChangeRepository extends JpaRepository<DeviceStatusChange, Long> {}