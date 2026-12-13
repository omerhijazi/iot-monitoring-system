package org.example.iotms;

import org.example.iotms.telemetry.TelemetryRetentionJob;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TelemetryRetentionIntegrationTest extends IntegrationTestBase {

    @Autowired TelemetryRetentionJob job;
    @Autowired JdbcClient jdbc;

    @Test
    void purge_removesOldHeartbeatsAndVeryOldEvents_butKeepsRecentOnes() {
        UUID device = registerDevice();
        insert(device, "HEARTBEAT", 10);  // older than 3 days: deleted
        insert(device, "HEARTBEAT", 1);   // recent: kept
        insert(device, "ERROR", 10);      // errors are kept 30 days: kept
        insert(device, "ERROR", 40);      // older than 30 days: deleted

        long removed = job.purge();

        assertThat(removed).isGreaterThanOrEqualTo(2);
        assertThat(count(device, "HEARTBEAT")).isEqualTo(1);
        assertThat(count(device, "ERROR")).isEqualTo(1);
    }

    private void insert(UUID device, String type, int daysAgo) {
        jdbc.sql("INSERT INTO telemetry_events (device_id, event_type, received_at) "
                        + "VALUES (:device, :type, now() - (:days * interval '1 day'))")
                .param("device", device)
                .param("type", type)
                .param("days", daysAgo)
                .update();
    }

    private long count(UUID device, String type) {
        return jdbc.sql("SELECT count(*) FROM telemetry_events WHERE device_id = :device AND event_type = :type")
                .param("device", device)
                .param("type", type)
                .query(Long.class)
                .single();
    }
}