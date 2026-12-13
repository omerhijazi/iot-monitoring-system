package org.example.iotms.inventory;

import java.util.UUID;

public record InventoryItemResponse(
        UUID deviceId,
        String deviceName,
        Long productId,
        String sku,
        String productName,
        int quantity,
        int capacity,
        int lowStockThreshold,
        boolean lowStock
) {}