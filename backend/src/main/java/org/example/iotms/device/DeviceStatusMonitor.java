package org.example.iotms.device;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Periodically marks silent devices {@link DeviceStatus#OFFLINE} when they stop sending heartbeats or sales.
 */
@Component
public class DeviceStatusMonitor {

    private static final Logger log = LoggerFactory.getLogger(DeviceStatusMonitor.class);

    private final DeviceRepository devices;
    private final DeviceStatusChangeRepository statusChanges;
    private final Duration offlineAfter;

    public DeviceStatusMonitor(DeviceRepository devices,
                               DeviceStatusChangeRepository statusChanges,
                               @Value("${iotms.device.offline-after-seconds:60}") long offlineAfterSeconds) {
        this.devices = devices;
        this.statusChanges = statusChanges;
        this.offlineAfter = Duration.ofSeconds(offlineAfterSeconds);
    }

    /**
     * Finds {@link DeviceStatus#ONLINE} devices whose {@code lastSeenAt} is older than {@code offlineAfter}
     * and records the {@link DeviceStatus#OFFLINE} transition at {@code lastSeenAt} (when the device actually
     * went quiet) rather than the poll time, keeping uptime calculations accurate.
     */
    @Scheduled(fixedDelayString = "${iotms.device.offline-check-interval-ms:15000}")
    @Transactional
    public void markStaleDevicesOffline() {
        Instant cutoff = Instant.now().minus(offlineAfter);
        List<Device> stale = devices.findByStatusAndLastSeenAtBefore(DeviceStatus.ONLINE, cutoff);
        for (Device device : stale) {
            device.markOffline();
            // the device actually went quiet at lastSeenAt, not when we noticed
            statusChanges.save(new DeviceStatusChange(device.getId(), DeviceStatus.OFFLINE, device.getLastSeenAt()));
        }
        if (!stale.isEmpty()) {
            log.info("Marked {} device(s) OFFLINE", stale.size());
        }
    }
}