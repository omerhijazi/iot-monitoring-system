package org.example.iotms.device;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceStatusMonitorTest {

    @Mock DeviceRepository devices;
    @Mock DeviceStatusChangeRepository statusChanges;

    @Test
    void markStaleDevicesOffline_marksOfflineAndRecordsHistoryAtLastSeenAt() {
        Device staleDevice = new Device("SN-1", "Kiosk 1", "Floor 1");
        Instant lastSeen = Instant.now().minusSeconds(120);
        staleDevice.markSeen(lastSeen);

        when(devices.findByStatusAndLastSeenAtBefore(eq(DeviceStatus.ONLINE), any(Instant.class)))
                .thenReturn(List.of(staleDevice));

        var monitor = new DeviceStatusMonitor(devices, statusChanges, 60);
        monitor.markStaleDevicesOffline();

        assertThat(staleDevice.getStatus()).isEqualTo(DeviceStatus.OFFLINE);
        ArgumentCaptor<DeviceStatusChange> captor = ArgumentCaptor.forClass(DeviceStatusChange.class);
        verify(statusChanges).save(captor.capture());
        assertThat(captor.getValue().getDeviceId()).isEqualTo(staleDevice.getId());
        assertThat(captor.getValue().getStatus()).isEqualTo(DeviceStatus.OFFLINE);
        assertThat(captor.getValue().getChangedAt()).isEqualTo(lastSeen);
    }

    @Test
    void markStaleDevicesOffline_whenNoneStale_doesNotSaveChanges() {
        when(devices.findByStatusAndLastSeenAtBefore(eq(DeviceStatus.ONLINE), any(Instant.class)))
                .thenReturn(List.of());

        var monitor = new DeviceStatusMonitor(devices, statusChanges, 60);
        monitor.markStaleDevicesOffline();

        verifyNoInteractions(statusChanges);
    }
}

