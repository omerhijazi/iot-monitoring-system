package org.example.iotms.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

@Embeddable
public record DeviceInventoryId(
        @Column(name = "device_id") UUID deviceId,
        @Column(name = "product_id") Long productId
) implements Serializable {}