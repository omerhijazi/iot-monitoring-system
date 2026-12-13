package org.example.iotms.transaction;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record RecordTransactionRequest(
        @NotNull UUID id,
        @NotNull Long productId,
        @NotNull @Min(1) Integer quantity,
        @NotNull PaymentStatus paymentStatus,
        Instant occurredAt   // optional; defaults to server time
) {}