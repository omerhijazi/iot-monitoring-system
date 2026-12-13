package org.example.iotms.inventory;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @PutMapping("/api/devices/{deviceId}/inventory/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setStock(@PathVariable UUID deviceId,
                         @PathVariable Long productId,
                         @Valid @RequestBody StockRequest request) {
        service.setStock(deviceId, productId, request);
    }

    @GetMapping("/api/devices/{deviceId}/inventory")
    public List<InventoryItemResponse> forDevice(@PathVariable UUID deviceId) {
        return service.forDevice(deviceId);
    }

    @GetMapping("/api/inventory/low-stock")
    public List<InventoryItemResponse> lowStock() {
        return service.lowStock();
    }
}