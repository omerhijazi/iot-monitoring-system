package org.example.iotms.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface DeviceInventoryRepository extends JpaRepository<DeviceInventory, DeviceInventoryId> {

    /**
     * Atomic conditional decrement that prevents overselling and lost updates under concurrency.
     * Instead of reading stock in Java, checking {@code quantity >= qty}, and saving (which races when
     * multiple buyers hit the same item simultaneously), PostgreSQL evaluates and updates in one statement.
     *
     * @return {@code 1} if stock was sufficient and decremented, or {@code 0} if missing/insufficient
     */
    @Modifying
    @Query("""
            UPDATE DeviceInventory i SET i.quantity = i.quantity - :qty
            WHERE i.id.deviceId = :deviceId
              AND i.id.productId = :productId
              AND i.quantity >= :qty
            """)
    int decrementStock(@Param("deviceId") UUID deviceId,
                       @Param("productId") Long productId,
                       @Param("qty") int qty);

    @Query("""
            SELECT new org.example.iotms.inventory.InventoryItemResponse(
                d.id, d.name, p.id, p.sku, p.name,
                i.quantity, i.capacity, i.lowStockThreshold,
                CASE WHEN i.quantity <= i.lowStockThreshold THEN true ELSE false END)
            FROM DeviceInventory i
            JOIN Device d ON d.id = i.id.deviceId
            JOIN Product p ON p.id = i.id.productId
            WHERE i.id.deviceId = :deviceId
            ORDER BY p.name
            """)
    List<InventoryItemResponse> findItemsByDevice(@Param("deviceId") UUID deviceId);

    @Query("""
            SELECT new org.example.iotms.inventory.InventoryItemResponse(
                d.id, d.name, p.id, p.sku, p.name,
                i.quantity, i.capacity, i.lowStockThreshold,
                CASE WHEN i.quantity <= i.lowStockThreshold THEN true ELSE false END)
            FROM DeviceInventory i
            JOIN Device d ON d.id = i.id.deviceId
            JOIN Product p ON p.id = i.id.productId
            WHERE i.quantity <= i.lowStockThreshold
            ORDER BY d.name, p.name
            """)
    List<InventoryItemResponse> findLowStock();
}