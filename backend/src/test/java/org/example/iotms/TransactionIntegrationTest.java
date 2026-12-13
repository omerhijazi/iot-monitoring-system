package org.example.iotms;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionIntegrationTest extends IntegrationTestBase {

    @Test
    void successfulSale_chargesServerSidePrice_andDecrementsStock() {
        UUID device = registerDevice();
        long product = createProduct("2.50");
        setStock(device, product, 10);

        var response = sell(device, UUID.randomUUID(), product, 4, "SUCCESS");

        assertThat(status(response)).isEqualTo(201);
        assertThat(num(response.getBody(), "amount")).isEqualTo(10.0);
        assertThat(stockOf(device, product)).isEqualTo(6);
    }

    @Test
    void failedPayment_isRecorded_butDoesNotConsumeStock() {
        UUID device = registerDevice();
        long product = createProduct("2.50");
        setStock(device, product, 10);

        var response = sell(device, UUID.randomUUID(), product, 1, "FAILED");

        assertThat(status(response)).isEqualTo(201);
        assertThat(stockOf(device, product)).isEqualTo(10);
        assertThat(getList("/api/devices/" + device + "/transactions")).hasSize(1);
    }

    @Test
    void retryingTheSameTransactionId_isIdempotent() {
        UUID device = registerDevice();
        long product = createProduct("1.00");
        setStock(device, product, 5);
        UUID transactionId = UUID.randomUUID();

        var first = sell(device, transactionId, product, 1, "SUCCESS");
        var retry = sell(device, transactionId, product, 1, "SUCCESS");

        assertThat(status(first)).isEqualTo(201);
        assertThat(status(retry)).isEqualTo(200);
        assertThat(retry.getBody()).containsEntry("id", transactionId.toString());
        assertThat(stockOf(device, product)).isEqualTo(4);
        assertThat(getList("/api/devices/" + device + "/transactions")).hasSize(1);
    }

    @Test
    void sellingMoreThanInStock_returns409_andChangesNothing() {
        UUID device = registerDevice();
        long product = createProduct("1.00");
        setStock(device, product, 2);

        var response = sell(device, UUID.randomUUID(), product, 3, "SUCCESS");

        assertThat(status(response)).isEqualTo(409);
        assertThat(stockOf(device, product)).isEqualTo(2);
        assertThat(getList("/api/devices/" + device + "/transactions")).isEmpty();
    }

    @Test
    void reusingATransactionIdOnAnotherDevice_returns409() {
        UUID deviceA = registerDevice();
        UUID deviceB = registerDevice();
        long product = createProduct("1.00");
        setStock(deviceA, product, 5);
        UUID transactionId = UUID.randomUUID();

        assertThat(status(sell(deviceA, transactionId, product, 1, "SUCCESS"))).isEqualTo(201);
        assertThat(status(sell(deviceB, transactionId, product, 1, "SUCCESS"))).isEqualTo(409);
    }

    @Test
    void unknownProduct_returns404() {
        UUID device = registerDevice();

        assertThat(status(sell(device, UUID.randomUUID(), 999_999L, 1, "SUCCESS"))).isEqualTo(404);
    }

    @Test
    void unknownDevice_returns404() {
        long product = createProduct("1.00");

        assertThat(status(sell(UUID.randomUUID(), UUID.randomUUID(), product, 1, "SUCCESS"))).isEqualTo(404);
    }

    @Test
    void zeroQuantity_returns400() {
        UUID device = registerDevice();
        long product = createProduct("1.00");
        setStock(device, product, 5);

        assertThat(status(sell(device, UUID.randomUUID(), product, 0, "SUCCESS"))).isEqualTo(400);
    }

    @Test
    void lowStockEndpoint_listsItemsAtOrBelowTheThreshold() {
        UUID device = registerDevice();
        long product = createProduct("1.00");
        setStock(device, product, 4); // threshold is 3

        assertThat(lowStockFor(device)).isEmpty();

        sell(device, UUID.randomUUID(), product, 1, "SUCCESS"); // 4 -> 3

        assertThat(lowStockFor(device)).hasSize(1);
        assertThat(lowStockFor(device).get(0)).containsEntry("lowStock", true);
    }

    @Test
    void concurrentPurchases_neverOversell() throws Exception {
        UUID device = registerDevice();
        long product = createProduct("1.00");
        setStock(device, product, 5);

        List<Integer> statuses = runConcurrently(20,
                i -> status(sell(device, UUID.randomUUID(), product, 1, "SUCCESS")));

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(5);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(15);
        assertThat(stockOf(device, product)).isZero();
        assertThat(getList("/api/devices/" + device + "/transactions")).hasSize(5);
    }

    @Test
    void sameSaleSentConcurrently_isCountedOnce() throws Exception {
        UUID device = registerDevice();
        long product = createProduct("1.00");
        setStock(device, product, 10);
        UUID transactionId = UUID.randomUUID();

        List<Integer> statuses = runConcurrently(10,
                i -> status(sell(device, transactionId, product, 1, "SUCCESS")));

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).allMatch(s -> s == 201 || s == 200 || s == 409);
        assertThat(stockOf(device, product)).isEqualTo(9);
        assertThat(getList("/api/devices/" + device + "/transactions")).hasSize(1);
    }

    private List<java.util.Map<String, Object>> lowStockFor(UUID device) {
        return getList("/api/inventory/low-stock").stream()
                .filter(item -> device.toString().equals(item.get("deviceId")))
                .toList();
    }

    /** Runs the task on N threads that all start at the same moment, and returns every result. */
    private <T> List<T> runConcurrently(int threads, IntFunction<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.apply(n);
                }));
            }
            ready.await();
            go.countDown();

            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}