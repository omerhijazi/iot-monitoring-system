package org.example.iotms.telemetry;

import org.example.iotms.device.DeviceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TelemetryService {

    private final TelemetryEventRepository repository;
    private final DeviceService deviceService;

    public TelemetryService(TelemetryEventRepository repository, DeviceService deviceService) {
        this.repository = repository;
        this.deviceService = deviceService;
    }

    @Transactional
    public TelemetryEvent record(UUID deviceId, TelemetryRequest request) {
        deviceService.touch(deviceId); // 404 if unknown device, otherwise marks it ONLINE
        return repository.save(new TelemetryEvent(deviceId, request.eventType(), request.payload()));
    }

    @Transactional(readOnly = true)
    public List<TelemetryEvent> recent(UUID deviceId) {
        deviceService.getById(deviceId); // 404 if unknown device
        return repository.findTop50ByDeviceIdOrderByReceivedAtDesc(deviceId);
    }
}