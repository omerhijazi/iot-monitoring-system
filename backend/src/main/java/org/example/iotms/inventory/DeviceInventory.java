package org.example.iotms.inventory;

import jakarta.persistence.*;

@Entity
@Table(name = "device_inventory")
public class DeviceInventory {

    @EmbeddedId
    private DeviceInventoryId id;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "low_stock_threshold", nullable = false)
    private int lowStockThreshold;

    protected DeviceInventory() {}

    public DeviceInventory(DeviceInventoryId id, int quantity, int capacity, int lowStockThreshold) {
        this.id = id;
        this.quantity = quantity;
        this.capacity = capacity;
        this.lowStockThreshold = lowStockThreshold;
    }

    public void update(int quantity, int capacity, int lowStockThreshold) {
        this.quantity = quantity;
        this.capacity = capacity;
        this.lowStockThreshold = lowStockThreshold;
    }

    public DeviceInventoryId getId() { return id; }
    public int getQuantity() { return quantity; }
    public int getCapacity() { return capacity; }
    public int getLowStockThreshold() { return lowStockThreshold; }
}