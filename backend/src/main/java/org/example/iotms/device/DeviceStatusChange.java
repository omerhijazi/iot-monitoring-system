package org.example.iotms.device;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "device_status_history")
public class DeviceStatusChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false)
    private UUID deviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeviceStatus status;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected DeviceStatusChange() {}

    public DeviceStatusChange(UUID deviceId, DeviceStatus status, Instant changedAt) {
        this.deviceId = deviceId;
        this.status = status;
        this.changedAt = changedAt;
    }

    public Long getId() { return id; }
    public UUID getDeviceId() { return deviceId; }
    public DeviceStatus getStatus() { return status; }
    public Instant getChangedAt() { return changedAt; }
}