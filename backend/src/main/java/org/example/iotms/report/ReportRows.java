package org.example.iotms.report;

import java.math.BigDecimal;
import java.util.UUID;

public final class ReportRows {

    private ReportRows() {}

    public record Summary(long successfulSales, long unitsSold, BigDecimal revenue,
                          long failedPayments, long devicesOnline, long devicesTotal) {}

    public record DeviceSales(UUID deviceId, String deviceName, String location,
                              long successfulSales, long unitsSold, BigDecimal revenue,
                              long failedPayments) {}

    public record DailySales(String date, long successfulSales, long unitsSold, BigDecimal revenue) {}

    public record TopProduct(Long productId, String sku, String name, long unitsSold, BigDecimal revenue) {}

    public record DeviceUptime(UUID deviceId, String deviceName, Double uptimePercent,
                               long onlineSeconds, long observedSeconds, int outages) {}
}