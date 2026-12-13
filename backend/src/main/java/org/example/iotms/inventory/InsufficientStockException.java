package org.example.iotms.inventory;

import java.util.UUID;

public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(UUID deviceId, Long productId, int requested) {
        super("Device " + deviceId + " cannot dispense " + requested
                + " of product " + productId + " (insufficient or no stock recorded)");
    }
}