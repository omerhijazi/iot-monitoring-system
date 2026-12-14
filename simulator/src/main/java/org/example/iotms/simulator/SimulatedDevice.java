package org.example.iotms.simulator;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class SimulatedDevice implements Runnable {

    public static final int CAPACITY = 12;
    private static final int LOW_STOCK_THRESHOLD = 3;

    private static final String[][] ERRORS = {
            {"E42", "Coin jam"},
            {"E17", "Motor stalled"},
            {"E08", "Card reader timeout"}
    };

    private final ApiClient api;
    private final UUID deviceId;
    private final String serial;
    private final List<Long> productIds;
    private final long heartbeatMs;
    private final long saleMinMs;
    private final long saleMaxMs;
    private final Random random = new Random();

    public SimulatedDevice(ApiClient api, UUID deviceId, String serial,
                           List<Long> productIds, long heartbeatMs,
                           long saleMinMs, long saleMaxMs) {
        this.api = api;
        this.deviceId = deviceId;
        this.serial = serial;
        this.productIds = productIds;
        this.heartbeatMs = heartbeatMs;
        this.saleMinMs = saleMinMs;
        this.saleMaxMs = saleMaxMs;
    }

    @Override
    public void run() {
        long now = System.currentTimeMillis();
        long nextHeartbeat = now + random.nextInt((int) heartbeatMs); // stagger the machines
        long nextSale = now + between(saleMinMs, saleMaxMs);
        long nextOutage = now + between(90_000, 240_000);
        long offlineUntil = 0;

        log("started");
        while (!Thread.currentThread().isInterrupted()) {
            try {
                now = System.currentTimeMillis();

                if (now < offlineUntil) {          // pretend the network is down
                    pause(1_000);
                    continue;
                }
                if (now >= nextOutage) {
                    long outageMs = between(35_000, 50_000);
                    offlineUntil = now + outageMs;
                    nextOutage = offlineUntil + between(90_000, 240_000);
                    log("lost connection for " + outageMs / 1000 + "s");
                    continue;
                }
                if (now >= nextHeartbeat) {
                    sendHeartbeat();
                    nextHeartbeat = now + heartbeatMs;
                }
                if (now >= nextSale) {
                    attemptSale();
                    nextSale = now + between(saleMinMs, saleMaxMs);
                }
                pause(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log("request failed: " + e.getMessage());
                pause(3_000);                       // server down? keep retrying
            }
        }
    }

    private void sendHeartbeat() throws IOException, InterruptedException {
        double temperature = Math.round((3 + random.nextDouble() * 4) * 10) / 10.0;
        int signal = -(50 + random.nextInt(40));

        var response = api.post(path("/telemetry"), Map.of(
                "eventType", "HEARTBEAT",
                "payload", Map.of("temperature", temperature, "signal", signal)));
        if (!response.isSuccess()) {
            log("heartbeat rejected: HTTP " + response.status());
        }
        if (random.nextInt(100) < 4) {
            sendError();
        }
    }

    private void sendError() throws IOException, InterruptedException {
        String[] error = ERRORS[random.nextInt(ERRORS.length)];
        api.post(path("/telemetry"), Map.of(
                "eventType", "ERROR",
                "payload", Map.of("code", error[0], "message", error[1])));
        log("reported error " + error[0] + " (" + error[1] + ")");
    }

    private void attemptSale() throws IOException, InterruptedException {
        long productId = productIds.get(random.nextInt(productIds.size()));
        int quantity = random.nextInt(10) == 0 ? 2 : 1;
        String paymentStatus = random.nextInt(100) < 10 ? "FAILED" : "SUCCESS";

        Map<String, Object> sale = Map.of(
                "id", UUID.randomUUID().toString(),
                "productId", productId,
                "quantity", quantity,
                "paymentStatus", paymentStatus,
                "occurredAt", Instant.now().toString());

        var response = api.post(path("/transactions"), sale);
        switch (response.status()) {
            case 201 -> {
                log(paymentStatus + " sale: product " + productId + " x" + quantity);
                if (random.nextInt(100) < 8) {      // simulate a network retry of the SAME sale
                    var retry = api.post(path("/transactions"), sale);
                    log("retried same sale -> HTTP " + retry.status() + " (expected 200)");
                }
            }
            case 409 -> {
                log("product " + productId + " out of stock, technician refills it");
                setStock(api, deviceId, productId, CAPACITY);
            }
            default -> log("unexpected response " + response.status() + ": " + response.body());
        }
    }

    public static void setStock(ApiClient api, UUID deviceId, long productId, int quantity)
            throws IOException, InterruptedException {
        var response = api.put("/api/devices/" + deviceId + "/inventory/" + productId, Map.of(
                "quantity", quantity,
                "capacity", CAPACITY,
                "lowStockThreshold", LOW_STOCK_THRESHOLD));
        if (response.status() != 204) {
            throw new IllegalStateException("Could not set stock: HTTP " + response.status() + " " + response.body());
        }
    }

    private String path(String suffix) {
        return "/api/devices/" + deviceId + suffix;
    }

    private long between(long min, long max) {
        return min + (long) (random.nextDouble() * (max - min));
    }

    private void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void log(String message) {
        System.out.printf("[%s] %s%n", serial, message);
    }
}