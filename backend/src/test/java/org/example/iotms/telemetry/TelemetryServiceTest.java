package org.example.iotms.telemetry;

import org.example.iotms.device.DeviceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelemetryServiceTest {

    private final UUID deviceId = UUID.randomUUID();

    @Mock TelemetryEventRepository repository;
    @Mock DeviceService deviceService;
    @InjectMocks TelemetryService service;

    @Test
    void record_touchesDeviceAndSavesTelemetryEvent() {
        var request = new TelemetryRequest(TelemetryType.TEMPERATURE, Map.of("celsius", 4.2));
        when(repository.save(any(TelemetryEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        TelemetryEvent saved = service.record(deviceId, request);

        verify(deviceService).touch(deviceId);
        assertThat(saved.getDeviceId()).isEqualTo(deviceId);
        assertThat(saved.getEventType()).isEqualTo(TelemetryType.TEMPERATURE);
        assertThat(saved.getPayload()).containsEntry("celsius", 4.2);
    }

    @Test
    void recent_verifiesDeviceExistsAndReturnsRecentEvents() {
        var event = new TelemetryEvent(deviceId, TelemetryType.HEARTBEAT, Map.of());
        when(repository.findTop50ByDeviceIdOrderByReceivedAtDesc(deviceId)).thenReturn(List.of(event));

        List<TelemetryEvent> result = service.recent(deviceId);

        verify(deviceService).getById(deviceId);
        assertThat(result).containsExactly(event);
    }
}

