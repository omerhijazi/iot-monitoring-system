package org.example.iotms.transaction;

import org.example.iotms.device.DeviceService;
import org.example.iotms.inventory.InventoryService;
import org.example.iotms.product.Product;
import org.example.iotms.product.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SaleTransactionService {

    public record Result(SaleTransaction transaction, boolean created) {}

    private final SaleTransactionRepository repository;
    private final DeviceService deviceService;
    private final ProductService productService;
    private final InventoryService inventoryService;

    public SaleTransactionService(SaleTransactionRepository repository,
                                  DeviceService deviceService,
                                  ProductService productService,
                                  InventoryService inventoryService) {
        this.repository = repository;
        this.deviceService = deviceService;
        this.productService = productService;
        this.inventoryService = inventoryService;
    }

    @Transactional
    public Result record(UUID deviceId, RecordTransactionRequest request) {
        // Fast path: an ordinary retry of a sale that is already stored.
        Optional<SaleTransaction> existing = repository.findById(request.id());
        if (existing.isPresent()) {
            return duplicate(existing.get(), deviceId);
        }

        deviceService.touch(deviceId); // 404 if unknown; also proves the device is alive
        Product product = productService.getById(request.productId());

        // The server computes the amount, so a device can't send a wrong price.
        BigDecimal amount = product.getPrice().multiply(BigDecimal.valueOf(request.quantity()));
        Instant occurredAt = request.occurredAt() != null ? request.occurredAt() : Instant.now();

        // Concurrent copies of the same sale can all pass the check above. The primary key settles it:
        // exactly one insert wins, and the others wait for it to commit and then get 0 rows back.
        int inserted = repository.insertIfAbsent(request.id(), deviceId, request.productId(),
                request.quantity(), amount, request.paymentStatus().name(), occurredAt);
        if (inserted == 0) {
            return duplicate(repository.findById(request.id()).orElseThrow(), deviceId);
        }

        // Only the winner reaches this point. If stock is insufficient this throws,
        // and the insert above is rolled back together with everything else.
        if (request.paymentStatus() == PaymentStatus.SUCCESS) {
            inventoryService.dispense(deviceId, request.productId(), request.quantity());
        }

        return new Result(new SaleTransaction(request.id(), deviceId, request.productId(),
                request.quantity(), amount, request.paymentStatus(), occurredAt), true);
    }

    private Result duplicate(SaleTransaction existing, UUID deviceId) {
        if (!existing.getDeviceId().equals(deviceId)) {
            throw new TransactionIdConflictException(existing.getId());
        }
        return new Result(existing, false);
    }

    @Transactional(readOnly = true)
    public List<SaleTransaction> recent(UUID deviceId) {
        deviceService.getById(deviceId);
        return repository.findTop50ByDeviceIdOrderByOccurredAtDesc(deviceId);
    }
}