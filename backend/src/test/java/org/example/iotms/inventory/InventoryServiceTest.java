package org.example.iotms.inventory;

import org.example.iotms.device.DeviceService;
import org.example.iotms.product.ProductService;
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
class InventoryServiceTest {

    private final UUID deviceId = UUID.randomUUID();
    private final Long productId = 10L;

    @Mock DeviceInventoryRepository repository;
    @Mock DeviceService deviceService;
    @Mock ProductService productService;
    @InjectMocks InventoryService service;

    @Test
    void setStock_createsNewRecordWithDefaultThresholdWhenOmitted() {
        when(repository.findById(new DeviceInventoryId(deviceId, productId))).thenReturn(Optional.empty());

        service.setStock(deviceId, productId, new StockRequest(5, 20, null));

        ArgumentCaptor<DeviceInventory> captor = ArgumentCaptor.forClass(DeviceInventory.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualTo(5);
        assertThat(captor.getValue().getCapacity()).isEqualTo(20);
        assertThat(captor.getValue().getLowStockThreshold()).isEqualTo(3);
    }

    @Test
    void setStock_updatesExistingRecordWithExplicitThreshold() {
        DeviceInventoryId id = new DeviceInventoryId(deviceId, productId);
        DeviceInventory existing = new DeviceInventory(id, 2, 10, 3);
        when(repository.findById(id)).thenReturn(Optional.of(existing));

        service.setStock(deviceId, productId, new StockRequest(12, 24, 6));

        verify(repository).save(existing);
        assertThat(existing.getQuantity()).isEqualTo(12);
        assertThat(existing.getCapacity()).isEqualTo(24);
        assertThat(existing.getLowStockThreshold()).isEqualTo(6);
    }

    @Test
    void setStock_quantityExceedingCapacity_throwsInvalidStockException() {
        assertThatThrownBy(() -> service.setStock(deviceId, productId, new StockRequest(21, 20, 3)))
                .isInstanceOf(InvalidStockException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void dispense_whenDecrementSucceeds_completes() {
        when(repository.decrementStock(deviceId, productId, 2)).thenReturn(1);

        service.dispense(deviceId, productId, 2);

        verify(repository).decrementStock(deviceId, productId, 2);
    }

    @Test
    void dispense_whenDecrementReturnsZero_throwsInsufficientStockException() {
        when(repository.decrementStock(deviceId, productId, 5)).thenReturn(0);

        assertThatThrownBy(() -> service.dispense(deviceId, productId, 5))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void forDevice_verifiesDeviceAndReturnsInventoryItems() {
        var item = new InventoryItemResponse(deviceId, "Kiosk", productId, "COLA", "Cola", 4, 10, 3, false);
        when(repository.findItemsByDevice(deviceId)).thenReturn(List.of(item));

        List<InventoryItemResponse> result = service.forDevice(deviceId);

        verify(deviceService).getById(deviceId);
        assertThat(result).containsExactly(item);
    }

    @Test
    void lowStock_returnsLowStockItems() {
        var item = new InventoryItemResponse(deviceId, "Kiosk", productId, "COLA", "Cola", 1, 10, 3, true);
        when(repository.findLowStock()).thenReturn(List.of(item));

        assertThat(service.lowStock()).containsExactly(item);
    }
}

