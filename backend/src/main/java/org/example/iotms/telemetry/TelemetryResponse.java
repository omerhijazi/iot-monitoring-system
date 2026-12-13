package org.example.iotms.telemetry;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record TelemetryResponse(
        Long id,
        UUID deviceId,
        TelemetryType eventType,
        Map<String, Object> payload,
        Instant receivedAt
) {
    public static TelemetryResponse from(TelemetryEvent e) {
        return new TelemetryResponse(e.getId(), e.getDeviceId(), e.getEventType(),
                e.getPayload(), e.getReceivedAt());
    }
}