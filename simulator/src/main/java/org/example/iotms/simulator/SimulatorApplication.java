package org.example.iotms.simulator;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class SimulatorApplication {

    private static final String[][] PRODUCTS = {
            {"COLA-330", "Cola 330ml", "5.00"},
            {"CHIPS-50", "Chips 50g", "3.50"},
            {"WATER-500", "Water 500ml", "2.00"},
            {"CHOC-45", "Chocolate Bar 45g", "4.00"}
    };

    private static final String[] LOCATIONS = {
            "Riyadh - Olaya Tower",
            "Riyadh - Kingdom Centre",
            "Riyadh - KAFD Metro Station",
            "Riyadh - Granada Mall",
            "Riyadh - King Khalid Airport"
    };

    public static void main(String[] args) throws Exception {
        String baseUrl = env("IOTMS_URL", "http://localhost:8080");
        int deviceCount = Integer.parseInt(env("SIM_DEVICES", "5"));
        long heartbeatMs = Long.parseLong(env("SIM_HEARTBEAT_SECONDS", "10")) * 1000;
        long saleMinMs = Long.parseLong(env("SIM_SALE_MIN_SECONDS", "3")) * 1000;
        long saleMaxMs = Math.max(saleMinMs, Long.parseLong(env("SIM_SALE_MAX_SECONDS", "12")) * 1000);

        ApiClient api = new ApiClient(baseUrl);
        Random random = new Random();

        System.out.println("Preparing products...");
        List<Long> productIds = ensureProducts(api);

        System.out.println("Preparing devices...");
        List<SimulatedDevice> devices = new ArrayList<>();
        for (int i = 1; i <= deviceCount; i++) {
            String serial = String.format("SIM-%04d", i);
            UUID deviceId = ensureDevice(api, serial,
                    "Simulated Machine " + i,
                    LOCATIONS[(i - 1) % LOCATIONS.length]);

            for (Long productId : productIds) {
                int quantity = 6 + random.nextInt(SimulatedDevice.CAPACITY - 5); // 6..12
                SimulatedDevice.setStock(api, deviceId, productId, quantity);
            }
            devices.add(new SimulatedDevice(api, deviceId, serial, productIds, heartbeatMs, saleMinMs, saleMaxMs));
        }

        for (SimulatedDevice device : devices) {
            Thread.ofVirtual().start(device);
        }
        System.out.println("Simulator running with " + deviceCount + " devices. Press Ctrl+C to stop.");
        Thread.currentThread().join();   // keep the program alive
    }

    private static List<Long> ensureProducts(ApiClient api) throws Exception {
        for (String[] p : PRODUCTS) {
            var response = api.post("/api/products",
                    Map.of("sku", p[0], "name", p[1], "price", new BigDecimal(p[2])));
            if (response.status() != 201 && response.status() != 409) {   // 409 = already exists
                throw new IllegalStateException("Could not create product " + p[0]
                        + ": HTTP " + response.status() + " " + response.body());
            }
        }
        List<Long> ids = new ArrayList<>();
        for (JsonNode node : api.get("/api/products").body()) {
            ids.add(node.get("id").asLong());
        }
        return ids;
    }

    private static UUID ensureDevice(ApiClient api, String serial, String name, String location) throws Exception {
        var created = api.post("/api/devices",
                Map.of("serialNumber", serial, "name", name, "location", location));

        if (created.status() == 201) {
            return UUID.fromString(created.body().get("id").asText());
        }
        if (created.status() == 409) {   // already registered on a previous run
            for (JsonNode node : api.get("/api/devices").body()) {
                if (serial.equals(node.get("serialNumber").asText())) {
                    return UUID.fromString(node.get("id").asText());
                }
            }
        }
        throw new IllegalStateException("Could not register " + serial
                + ": HTTP " + created.status() + " " + created.body());
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}