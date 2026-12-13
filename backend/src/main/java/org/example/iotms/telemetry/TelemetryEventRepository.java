package org.example.iotms.telemetry;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;



public interface TelemetryEventRepository extends JpaRepository<TelemetryEvent, Long> {
    List<TelemetryEvent> findTop50ByDeviceIdOrderByReceivedAtDesc(UUID deviceId);

    @Modifying
    @Transactional
    @Query(value = """
        DELETE FROM telemetry_events WHERE id IN (
            SELECT id FROM telemetry_events
            WHERE event_type = 'HEARTBEAT' AND received_at < :cutoff
            LIMIT :batchSize)
        """, nativeQuery = true)
    int deleteOldHeartbeats(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);

    @Modifying
    @Transactional
    @Query(value = """
        DELETE FROM telemetry_events WHERE id IN (
            SELECT id FROM telemetry_events
            WHERE event_type <> 'HEARTBEAT' AND received_at < :cutoff
            LIMIT :batchSize)
        """, nativeQuery = true)
    int deleteOldEvents(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);
}