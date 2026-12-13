package org.example.iotms.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaleTransactionResponse(
        UUID id,
        UUID deviceId,
        Long productId,
        int quantity,
        BigDecimal amount,
        PaymentStatus paymentStatus,
        Instant occurredAt,
        Instant receivedAt
) {
    public static SaleTransactionResponse from(SaleTransaction t) {
        return new SaleTransactionResponse(t.getId(), t.getDeviceId(), t.getProductId(),
                t.getQuantity(), t.getAmount(), t.getPaymentStatus(),
                t.getOccurredAt(), t.getReceivedAt());
    }
}