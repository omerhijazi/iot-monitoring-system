package org.example.iotms.transaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SaleTransactionRepository extends JpaRepository<SaleTransaction, UUID> {

    List<SaleTransaction> findTop50ByDeviceIdOrderByOccurredAtDesc(UUID deviceId);

    /**
     * Idempotent insert settled by the database primary key ({@code id}).
     * Fixes a race in a read-then-insert check where concurrent retries could both pass the read
     * and collide on insert; with {@code ON CONFLICT (id) DO NOTHING}, exactly one caller wins.
     *
     * @return {@code 1} if this call inserted the row, or {@code 0} if a row with {@code id} already exists
     */
    @Modifying
    @Query(value = """
            INSERT INTO transactions (id, device_id, product_id, quantity, amount, payment_status, occurred_at, received_at)
            VALUES (:id, :deviceId, :productId, :quantity, :amount, :paymentStatus, :occurredAt, now())
            ON CONFLICT (id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id,
                       @Param("deviceId") UUID deviceId,
                       @Param("productId") Long productId,
                       @Param("quantity") int quantity,
                       @Param("amount") BigDecimal amount,
                       @Param("paymentStatus") String paymentStatus,
                       @Param("occurredAt") Instant occurredAt);
}