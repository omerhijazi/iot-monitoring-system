package org.example.iotms.device;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock DeviceRepository repository;
    @Mock DeviceStatusChangeRepository statusChanges;
    @InjectMocks DeviceService service;

    @Test
    void register_savesNewDeviceAsOffline() {
        var request = new RegisterDeviceRequest("SN-100", "Lobby Machine", "Lobby");
        when(repository.existsBySerialNumber("SN-100")).thenReturn(false);
        when(repository.save(any(Device.class))).thenAnswer(inv -> inv.getArgument(0));

        Device saved = service.register(request);

        assertThat(saved.getSerialNumber()).isEqualTo("SN-100");
        assertThat(saved.getName()).isEqualTo("Lobby Machine");
        assertThat(saved.getLocation()).isEqualTo("Lobby");
        assertThat(saved.getStatus()).isEqualTo(DeviceStatus.OFFLINE);
    }

    @Test
    void register_duplicateSerialNumber_throwsDuplicateDeviceException() {
        var request = new RegisterDeviceRequest("SN-100", "Lobby Machine", "Lobby");
        when(repository.existsBySerialNumber("SN-100")).thenReturn(true);

        assertThatThrownBy(() -> service.register(request))
                .isInstanceOf(DuplicateDeviceException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void findAll_returnsAllDevices() {
        List<Device> devices = List.of(new Device("SN-1", "D1", "Loc 1"));
        when(repository.findAll()).thenReturn(devices);

        assertThat(service.findAll()).containsExactlyElementsOf(devices);
    }

    @Test
    void getById_missingDevice_throwsDeviceNotFoundException() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id))
                .isInstanceOf(DeviceNotFoundException.class);
    }

    @Test
    void touch_offlineDevice_marksOnlineAndRecordsStatusChange() {
        Device device = new Device("SN-1", "D1", "Loc 1");
        UUID id = device.getId();
        when(repository.findById(id)).thenReturn(Optional.of(device));

        Device touched = service.touch(id);

        assertThat(touched.getStatus()).isEqualTo(DeviceStatus.ONLINE);
        assertThat(touched.getLastSeenAt()).isNotNull();
        ArgumentCaptor<DeviceStatusChange> captor = ArgumentCaptor.forClass(DeviceStatusChange.class);
        verify(statusChanges).save(captor.capture());
        assertThat(captor.getValue().getDeviceId()).isEqualTo(id);
        assertThat(captor.getValue().getStatus()).isEqualTo(DeviceStatus.ONLINE);
    }

    @Test
    void touch_alreadyOnlineDevice_updatesLastSeenWithoutRecordingDuplicateChange() {
        Device device = new Device("SN-1", "D1", "Loc 1");
        UUID id = device.getId();
        when(repository.findById(id)).thenReturn(Optional.of(device));

        service.touch(id);
        service.touch(id);

        verify(statusChanges).save(any(DeviceStatusChange.class));
    }
}

