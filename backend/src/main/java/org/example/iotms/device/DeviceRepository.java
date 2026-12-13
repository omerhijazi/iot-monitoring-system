package org.example.iotms.device;

import org.springframework.data.jpa.repository.JpaRepository;


import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface DeviceRepository extends JpaRepository<Device, UUID> {
    boolean existsBySerialNumber(String serialNumber);

    List<Device> findByStatusAndLastSeenAtBefore(DeviceStatus status, Instant cutoff);
}
