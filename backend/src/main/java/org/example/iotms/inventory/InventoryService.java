package org.example.iotms.inventory;

import org.example.iotms.device.DeviceService;
import org.example.iotms.product.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class InventoryService {

    private static final int DEFAULT_LOW_STOCK_THRESHOLD = 3;

    private final DeviceInventoryRepository repository;
    private final DeviceService deviceService;
    private final ProductService productService;

    public InventoryService(DeviceInventoryRepository repository,
                            DeviceService deviceService,
                            ProductService productService) {
        this.repository = repository;
        this.deviceService = deviceService;
        this.productService = productService;
    }

    /** Create or replace the stock record for one product in one device. */
    @Transactional
    public void setStock(UUID deviceId, Long productId, StockRequest request) {
        deviceService.getById(deviceId);     // 404 if unknown
        productService.getById(productId);   // 404 if unknown

        if (request.quantity() > request.capacity()) {
            throw new InvalidStockException("Quantity cannot exceed capacity");
        }
        int threshold = request.lowStockThreshold() != null
                ? request.lowStockThreshold() : DEFAULT_LOW_STOCK_THRESHOLD;

        DeviceInventoryId id = new DeviceInventoryId(deviceId, productId);
        DeviceInventory inventory = repository.findById(id)
                .orElseGet(() -> new DeviceInventory(id, request.quantity(), request.capacity(), threshold));
        inventory.update(request.quantity(), request.capacity(), threshold);
        repository.save(inventory);
    }

    /**
     * Decrements stock atomically via {@link DeviceInventoryRepository#decrementStock} rather than
     * a read-check-save sequence, preventing overselling under concurrent purchases.
     *
     * @throws InsufficientStockException if the item does not exist or has fewer than {@code quantity} units
     */
    @Transactional
    public void dispense(UUID deviceId, Long productId, int quantity) {
        int updated = repository.decrementStock(deviceId, productId, quantity);
        if (updated == 0) {
            throw new InsufficientStockException(deviceId, productId, quantity);
        }
    }

    @Transactional(readOnly = true)
    public List<InventoryItemResponse> forDevice(UUID deviceId) {
        deviceService.getById(deviceId);
        return repository.findItemsByDevice(deviceId);
    }

    @Transactional(readOnly = true)
    public List<InventoryItemResponse> lowStock() {
        return repository.findLowStock();
    }
}