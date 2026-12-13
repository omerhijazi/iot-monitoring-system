package org.example.iotms.telemetry;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "telemetry_events")
public class TelemetryEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false)
    private UUID deviceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private TelemetryType eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt = Instant.now();

    protected TelemetryEvent() {}

    public TelemetryEvent(UUID deviceId, TelemetryType eventType, Map<String, Object> payload) {
        this.deviceId = deviceId;
        this.eventType = eventType;
        this.payload = payload;
    }

    public Long getId() { return id; }
    public UUID getDeviceId() { return deviceId; }
    public TelemetryType getEventType() { return eventType; }
    public Map<String, Object> getPayload() { return payload; }
    public Instant getReceivedAt() { return receivedAt; }
}