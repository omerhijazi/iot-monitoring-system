package org.example.iotms.device;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "devices")
public class Device {

    @Id
    private UUID id;

    @Column(name = "serial_number", nullable = false, unique = true, length = 64)
    private String serialNumber;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 200)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeviceStatus status = DeviceStatus.OFFLINE;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Device() {} // required by JPA

    public Device(String serialNumber, String name, String location) {
        this.id = UUID.randomUUID();
        this.serialNumber = serialNumber;
        this.name = name;
        this.location = location;
    }

    public UUID getId() { return id; }
    public String getSerialNumber() { return serialNumber; }
    public String getName() { return name; }
    public String getLocation() { return location; }
    public DeviceStatus getStatus() { return status; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public Instant getCreatedAt() { return createdAt; }

    /** Returns true if the device just came back ONLINE (a status change). */
    public boolean markSeen(Instant when) {
        boolean cameOnline = this.status != DeviceStatus.ONLINE;
        this.lastSeenAt = when;
        this.status = DeviceStatus.ONLINE;
        return cameOnline;
    }

    public void markOffline() {
        this.status = DeviceStatus.OFFLINE;
    }
}
