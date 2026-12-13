package org.example.iotms.transaction;

import org.example.iotms.device.DeviceService;
import org.example.iotms.inventory.InventoryService;
import org.example.iotms.product.Product;
import org.example.iotms.product.ProductService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SaleTransactionServiceTest {

    private final UUID deviceId = UUID.randomUUID();

    @Mock SaleTransactionRepository repository;
    @Mock DeviceService deviceService;
    @Mock ProductService productService;
    @Mock InventoryService inventoryService;
    @InjectMocks SaleTransactionService service;

    private RecordTransactionRequest request(UUID id, int quantity, PaymentStatus status) {
        return new RecordTransactionRequest(id, 7L, quantity, status, null);
    }

    private void givenProductPricedAt(String price) {
        when(productService.getById(7L)).thenReturn(new Product("COLA", "Cola", new BigDecimal(price)));
    }

    private void givenInsertResult(int rows) {
        when(repository.insertIfAbsent(any(), any(), anyLong(), anyInt(), any(), any(), any())).thenReturn(rows);
    }

    @Test
    void successfulPayment_dispensesStock_andUsesTheServerPrice() {
        givenProductPricedAt("5.00");
        when(repository.findById(any())).thenReturn(Optional.empty());
        givenInsertResult(1);

        var result = service.record(deviceId, request(UUID.randomUUID(), 3, PaymentStatus.SUCCESS));

        assertThat(result.created()).isTrue();
        assertThat(result.transaction().getAmount()).isEqualByComparingTo("15.00");
        verify(inventoryService).dispense(deviceId, 7L, 3);
    }

    @Test
    void failedPayment_isRecorded_withoutTouchingStock() {
        givenProductPricedAt("5.00");
        when(repository.findById(any())).thenReturn(Optional.empty());
        givenInsertResult(1);

        var result = service.record(deviceId, request(UUID.randomUUID(), 3, PaymentStatus.FAILED));

        assertThat(result.created()).isTrue();
        assertThat(result.transaction().getPaymentStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(inventoryService, never()).dispense(any(), anyLong(), anyInt());
    }

    @Test
    void retryOfAnExistingTransaction_returnsTheOriginal_withoutInsertingOrTouchingStock() {
        UUID id = UUID.randomUUID();
        SaleTransaction existing = new SaleTransaction(id, deviceId, 7L, 1,
                new BigDecimal("5.00"), PaymentStatus.SUCCESS, Instant.now());
        when(repository.findById(id)).thenReturn(Optional.of(existing));

        var result = service.record(deviceId, request(id, 1, PaymentStatus.SUCCESS));

        assertThat(result.created()).isFalse();
        assertThat(result.transaction()).isSameAs(existing);
        verifyNoInteractions(inventoryService);
        verify(repository, never()).insertIfAbsent(any(), any(), anyLong(), anyInt(), any(), any(), any());
    }

    @Test
    void losingTheInsertRace_returnsTheWinnersTransaction_withoutTouchingStock() {
        UUID id = UUID.randomUUID();
        SaleTransaction winner = new SaleTransaction(id, deviceId, 7L, 1,
                new BigDecimal("5.00"), PaymentStatus.SUCCESS, Instant.now());
        givenProductPricedAt("5.00");
        // first lookup finds nothing (the winner hasn't committed yet); after the insert returns 0 it does
        when(repository.findById(id)).thenReturn(Optional.empty(), Optional.of(winner));
        givenInsertResult(0);

        var result = service.record(deviceId, request(id, 1, PaymentStatus.SUCCESS));

        assertThat(result.created()).isFalse();
        assertThat(result.transaction()).isSameAs(winner);
        verifyNoInteractions(inventoryService);
    }

    @Test
    void transactionIdBelongingToAnotherDevice_isRejected() {
        UUID id = UUID.randomUUID();
        SaleTransaction existing = new SaleTransaction(id, UUID.randomUUID(), 7L, 1,
                new BigDecimal("5.00"), PaymentStatus.SUCCESS, Instant.now());
        when(repository.findById(id)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.record(deviceId, request(id, 1, PaymentStatus.SUCCESS)))
                .isInstanceOf(TransactionIdConflictException.class);
        verifyNoInteractions(inventoryService);
    }

    @Test
    void recent_verifiesDeviceExistsAndReturnsRecentTransactions() {
        var tx = new SaleTransaction(UUID.randomUUID(), deviceId, 7L, 1,
                new BigDecimal("5.00"), PaymentStatus.SUCCESS, Instant.now());
        when(repository.findTop50ByDeviceIdOrderByOccurredAtDesc(deviceId)).thenReturn(java.util.List.of(tx));

        var result = service.recent(deviceId);

        verify(deviceService).getById(deviceId);
        assertThat(result).containsExactly(tx);
    }
}