package org.example.iotms;

import org.example.iotms.device.DeviceStatusMonitor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class DeviceApiIntegrationTest extends IntegrationTestBase {

    @Autowired
    DeviceStatusMonitor monitor;

    @Test
    void newDevice_startsOffline() {
        UUID id = registerDevice();

        var response = get("/api/devices/" + id);

        assertThat(status(response)).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("status", "OFFLINE");
    }

    @Test
    void duplicateSerialNumber_returns409() {
        var body = Map.of("serialNumber", "DUP-" + UUID.randomUUID(), "name", "A", "location", "x");

        assertThat(status(post("/api/devices", body))).isEqualTo(201);
        assertThat(status(post("/api/devices", body))).isEqualTo(409);
    }

    @Test
    void blankSerialNumber_returns400() {
        var response = post("/api/devices", Map.of("serialNumber", "", "name", "A"));

        assertThat(status(response)).isEqualTo(400);
    }

    @Test
    void unknownDevice_returns404() {
        assertThat(status(get("/api/devices/" + UUID.randomUUID()))).isEqualTo(404);
    }

    @Test
    void telemetryMarksDeviceOnline_silenceMarksItOffline_andItRecovers() {
        UUID id = registerDevice();
        String telemetryPath = "/api/devices/" + id + "/telemetry";

        var heartbeat = post(telemetryPath, Map.of("eventType", "HEARTBEAT", "payload", Map.of("temperature", 4.5)));
        assertThat(status(heartbeat)).isEqualTo(201);
        assertThat(get("/api/devices/" + id).getBody()).containsEntry("status", "ONLINE");

        // offline-after-seconds is 1 in tests: run the monitor until it notices the silence
        await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(300)).untilAsserted(() -> {
            monitor.markStaleDevicesOffline();
            assertThat(get("/api/devices/" + id).getBody()).containsEntry("status", "OFFLINE");
        });

        // any telemetry, even an error report, proves the device is alive again
        post(telemetryPath, Map.of("eventType", "ERROR", "payload", Map.of("code", "E42")));
        assertThat(get("/api/devices/" + id).getBody()).containsEntry("status", "ONLINE");

        // the status history should show exactly one outage
        Map<String, Object> uptime = reportRows("/api/reports/uptime").stream()
                .filter(row -> id.toString().equals(row.get("deviceId")))
                .findFirst().orElseThrow();
        assertThat(num(uptime, "outages")).isEqualTo(1.0);
        assertThat(num(uptime, "uptimePercent")).isBetween(0.0, 100.0);
    }
}