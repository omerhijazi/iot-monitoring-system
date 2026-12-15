package org.example.iotms.telemetry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.function.IntSupplier;

/**
 * Scheduled cleanup job that enforces tiered retention: high-volume {@code HEARTBEAT} rows expire
 * sooner (default 3 days) than rarer operational events like {@code ERROR} (default 30 days).
 */
@Component
public class TelemetryRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(TelemetryRetentionJob.class);

    private final TelemetryEventRepository repository;
    private final Duration heartbeatRetention;
    private final Duration eventRetention;
    private final int batchSize;

    public TelemetryRetentionJob(TelemetryEventRepository repository,
                                 @Value("${iotms.telemetry.heartbeat-retention-days:3}") long heartbeatDays,
                                 @Value("${iotms.telemetry.event-retention-days:30}") long eventDays,
                                 @Value("${iotms.telemetry.cleanup-batch-size:5000}") int batchSize) {
        this.repository = repository;
        this.heartbeatRetention = Duration.ofDays(heartbeatDays);
        this.eventRetention = Duration.ofDays(eventDays);
        this.batchSize = batchSize;
    }

    /** Runs nightly at 03:00 Riyadh time. Set the cron to "-" to disable it. */
    @Scheduled(cron = "${iotms.telemetry.cleanup-cron:0 0 3 * * *}", zone = "Asia/Riyadh")
    public long purge() {
        Instant now = Instant.now();
        long heartbeats = drain(() -> repository.deleteOldHeartbeats(now.minus(heartbeatRetention), batchSize));
        long events = drain(() -> repository.deleteOldEvents(now.minus(eventRetention), batchSize));
        if (heartbeats + events > 0) {
            log.info("Telemetry cleanup removed {} heartbeat(s) and {} other event(s)", heartbeats, events);
        }
        return heartbeats + events;
    }

    /** Repeats a batch delete until a batch comes back smaller than the batch size. */
    private long drain(IntSupplier deleteBatch) {
        long total = 0;
        int deleted;
        do {
            deleted = deleteBatch.getAsInt();
            total += deleted;
        } while (deleted == batchSize);
        return total;
    }
}