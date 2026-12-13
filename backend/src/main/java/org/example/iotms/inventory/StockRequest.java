package org.example.iotms.inventory;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StockRequest(
        @NotNull @Min(0) Integer quantity,
        @NotNull @Min(1) Integer capacity,
        @Min(0) Integer lowStockThreshold   // optional, defaults to 3
) {}