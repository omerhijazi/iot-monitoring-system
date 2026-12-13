package org.example.iotms.device;

import java.time.Instant;
import java.util.UUID;

public record DeviceResponse(
        UUID id,
        String serialNumber,
        String name,
        String location,
        DeviceStatus status,
        Instant lastSeenAt,
        Instant createdAt
) {
    public static DeviceResponse from(Device d) {
        return new DeviceResponse(d.getId(), d.getSerialNumber(), d.getName(),
                d.getLocation(), d.getStatus(), d.getLastSeenAt(), d.getCreatedAt());
    }
}
