package org.example.iotms.device;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DeviceService {

    private final DeviceRepository repository;
    private final DeviceStatusChangeRepository statusChanges;

    public DeviceService(DeviceRepository repository, DeviceStatusChangeRepository statusChanges) {
        this.repository = repository;
        this.statusChanges = statusChanges;
    }

    @Transactional
    public Device register(RegisterDeviceRequest request) {
        if (repository.existsBySerialNumber(request.serialNumber())) {
            throw new DuplicateDeviceException(request.serialNumber());
        }
        return repository.save(
                new Device(request.serialNumber(), request.name(), request.location()));
    }

    @Transactional(readOnly = true)
    public List<Device> findAll() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public Device getById(UUID id) {
        return repository.findById(id).orElseThrow(() -> new DeviceNotFoundException(id));
    }

    /**
     * Updates {@code lastSeenAt} on any device activity (telemetry or sale) and records an
     * {@link DeviceStatus#ONLINE} transition only when the device was previously {@link DeviceStatus#OFFLINE},
     * avoiding duplicate history rows on every heartbeat.
     */
    @Transactional
    public Device touch(UUID id) {
        Device device = getById(id);
        Instant now = Instant.now();
        if (device.markSeen(now)) {
            statusChanges.save(new DeviceStatusChange(id, DeviceStatus.ONLINE, now));
        }
        return device;
    }
}