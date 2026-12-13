package org.example.iotms;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReportIntegrationTest extends IntegrationTestBase {

    @Test
    void salesByDevice_countsOnlySuccessfulPaymentsAsRevenue() {
        UUID device = registerDevice();
        long product = createProduct("5.00");
        setStock(device, product, 20);
        sell(device, UUID.randomUUID(), product, 1, "SUCCESS");
        sell(device, UUID.randomUUID(), product, 2, "SUCCESS");
        sell(device, UUID.randomUUID(), product, 1, "FAILED");

        Map<String, Object> row = reportRows("/api/reports/sales-by-device").stream()
                .filter(r -> device.toString().equals(r.get("deviceId")))
                .findFirst().orElseThrow();

        assertThat(num(row, "successfulSales")).isEqualTo(2.0);
        assertThat(num(row, "unitsSold")).isEqualTo(3.0);
        assertThat(num(row, "failedPayments")).isEqualTo(1.0);
        assertThat(num(row, "revenue")).isEqualTo(15.0);
    }

    @Test
    void dailySales_returnsOneRowPerDay_withZerosForEmptyDays() {
        UUID device = registerDevice();
        long product = createProduct("4.00");
        setStock(device, product, 5);
        sell(device, UUID.randomUUID(), product, 1, "SUCCESS");

        var rows = reportRows("/api/reports/daily-sales?deviceId=" + device);

        assertThat(rows).hasSize(7);                         // default range: last 7 days
        assertThat(num(rows.get(6), "revenue")).isEqualTo(4.0); // today is the last row
        assertThat(rows.subList(0, 6)).allSatisfy(r -> assertThat(num(r, "revenue")).isZero());
    }

    @Test
    void salesJustAfterMidnightInRiyadh_belongToTheNewLocalDay() {
        UUID device = registerDevice();
        long product = createProduct("10.00");
        setStock(device, product, 5);

        // 21:30 UTC on Dec 5 is 00:30 on Dec 6 in Riyadh (UTC+3)
        var sale = post("/api/devices/" + device + "/transactions", Map.of(
                "id", UUID.randomUUID().toString(),
                "productId", product,
                "quantity", 1,
                "paymentStatus", "SUCCESS",
                "occurredAt", "2026-12-05T21:30:00Z"));
        assertThat(status(sale)).isEqualTo(201);

        var rows = reportRows("/api/reports/daily-sales?from=2026-12-05&to=2026-12-06&deviceId=" + device);

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).containsEntry("date", "2026-12-05");
        assertThat(num(rows.get(0), "revenue")).isZero();
        assertThat(rows.get(1)).containsEntry("date", "2026-12-06");
        assertThat(num(rows.get(1), "revenue")).isEqualTo(10.0);
    }

    @Test
    void invalidDateRanges_return400() {
        assertThat(status(get("/api/reports/summary?from=2026-12-06&to=2026-12-01"))).isEqualTo(400);
        assertThat(status(get("/api/reports/summary?from=abc"))).isEqualTo(400);
    }

    @Test
    void dailySalesForUnknownDevice_returns404() {
        assertThat(status(get("/api/reports/daily-sales?deviceId=" + UUID.randomUUID()))).isEqualTo(404);
    }
}