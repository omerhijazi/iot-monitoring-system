package org.example.iotms.report;

import org.example.iotms.device.DeviceStatus;
import org.example.iotms.report.ReportRows.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only reporting queries executed via {@link JdbcClient} against PostgreSQL.
 * Uses native SQL for PostgreSQL-specific aggregates ({@code FILTER}, {@code AT TIME ZONE})
 * and to keep dashboard aggregations in a single round-trip.
 */
@Repository
public class ReportRepository {

    public record DeviceRef(UUID id, String name, Instant createdAt) {}
    public record StatusChange(DeviceStatus status, Instant at) {}

    private final JdbcClient jdbc;

    public ReportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Summary summary(Instant start, Instant end) {
        return jdbc.sql("""
                SELECT
                  COUNT(*) FILTER (WHERE payment_status = 'SUCCESS') AS successful_sales,
                  COALESCE(SUM(quantity) FILTER (WHERE payment_status = 'SUCCESS'), 0) AS units_sold,
                  COALESCE(SUM(amount) FILTER (WHERE payment_status = 'SUCCESS'), 0) AS revenue,
                  COUNT(*) FILTER (WHERE payment_status = 'FAILED') AS failed_payments,
                  (SELECT COUNT(*) FROM devices WHERE status = 'ONLINE') AS devices_online,
                  (SELECT COUNT(*) FROM devices) AS devices_total
                FROM transactions
                WHERE occurred_at >= :start AND occurred_at < :end
                """)
                .param("start", utc(start))
                .param("end", utc(end))
                .query((rs, n) -> new Summary(
                        rs.getLong("successful_sales"), rs.getLong("units_sold"),
                        rs.getBigDecimal("revenue"), rs.getLong("failed_payments"),
                        rs.getLong("devices_online"), rs.getLong("devices_total")))
                .single();
    }

    public List<DeviceSales> salesByDevice(Instant start, Instant end) {
        return jdbc.sql("""
                SELECT d.id AS device_id, d.name AS device_name, d.location,
                       COUNT(t.id) FILTER (WHERE t.payment_status = 'SUCCESS') AS successful_sales,
                       COALESCE(SUM(t.quantity) FILTER (WHERE t.payment_status = 'SUCCESS'), 0) AS units_sold,
                       COALESCE(SUM(t.amount) FILTER (WHERE t.payment_status = 'SUCCESS'), 0) AS revenue,
                       COUNT(t.id) FILTER (WHERE t.payment_status = 'FAILED') AS failed_payments
                FROM devices d
                LEFT JOIN transactions t ON t.device_id = d.id
                     AND t.occurred_at >= :start AND t.occurred_at < :end
                GROUP BY d.id, d.name, d.location
                ORDER BY revenue DESC, d.name
                """)
                .param("start", utc(start))
                .param("end", utc(end))
                .query((rs, n) -> new DeviceSales(
                        rs.getObject("device_id", UUID.class), rs.getString("device_name"),
                        rs.getString("location"), rs.getLong("successful_sales"),
                        rs.getLong("units_sold"), rs.getBigDecimal("revenue"),
                        rs.getLong("failed_payments")))
                .list();
    }

    /**
     * Buckets successful sales by local calendar day in {@code zone} rather than UTC so sales near
     * midnight (e.g. 00:30 Riyadh time) land on the correct local day.
     */
    public List<DailySales> dailySales(Instant start, Instant end, String zone, UUID deviceId) {
        String deviceFilter = deviceId != null ? "AND t.device_id = :deviceId" : "";
        var spec = jdbc.sql("""
                SELECT to_char(t.occurred_at AT TIME ZONE :zone, 'YYYY-MM-DD') AS day,
                       COUNT(*) AS successful_sales,
                       SUM(t.quantity) AS units_sold,
                       SUM(t.amount) AS revenue
                FROM transactions t
                WHERE t.payment_status = 'SUCCESS'
                  AND t.occurred_at >= :start AND t.occurred_at < :end
                  %s
                GROUP BY 1
                ORDER BY 1
                """.formatted(deviceFilter))
                .param("zone", zone)
                .param("start", utc(start))
                .param("end", utc(end));
        if (deviceId != null) {
            spec = spec.param("deviceId", deviceId);
        }
        return spec.query((rs, n) -> new DailySales(
                        rs.getString("day"), rs.getLong("successful_sales"),
                        rs.getLong("units_sold"), rs.getBigDecimal("revenue")))
                .list();
    }

    public List<TopProduct> topProducts(Instant start, Instant end, int limit) {
        return jdbc.sql("""
                SELECT p.id, p.sku, p.name,
                       SUM(t.quantity) AS units_sold,
                       SUM(t.amount) AS revenue
                FROM transactions t
                JOIN products p ON p.id = t.product_id
                WHERE t.payment_status = 'SUCCESS'
                  AND t.occurred_at >= :start AND t.occurred_at < :end
                GROUP BY p.id, p.sku, p.name
                ORDER BY units_sold DESC, p.name
                LIMIT :limit
                """)
                .param("start", utc(start))
                .param("end", utc(end))
                .param("limit", limit)
                .query((rs, n) -> new TopProduct(
                        rs.getLong("id"), rs.getString("sku"), rs.getString("name"),
                        rs.getLong("units_sold"), rs.getBigDecimal("revenue")))
                .list();
    }

    public List<DeviceRef> devices() {
        return jdbc.sql("SELECT id, name, created_at FROM devices ORDER BY name")
                .query((rs, n) -> new DeviceRef(
                        rs.getObject("id", UUID.class), rs.getString("name"),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant()))
                .list();
    }

    /**
     * Returns the most recent status recorded at or before {@code at}.
     * Uses {@code id DESC} as a deterministic tie-breaker when two transitions share the same timestamp.
     */
    public Optional<DeviceStatus> statusAt(UUID deviceId, Instant at) {
        return jdbc.sql("""
                SELECT status FROM device_status_history
                WHERE device_id = :id AND changed_at <= :at
                ORDER BY changed_at DESC, id DESC
                LIMIT 1
                """)
                .param("id", deviceId)
                .param("at", utc(at))
                .query((rs, n) -> DeviceStatus.valueOf(rs.getString("status")))
                .optional();
    }

    public List<StatusChange> changesBetween(UUID deviceId, Instant after, Instant before) {
        return jdbc.sql("""
                SELECT status, changed_at FROM device_status_history
                WHERE device_id = :id AND changed_at > :after AND changed_at < :before
                ORDER BY changed_at, id
                """)
                .param("id", deviceId)
                .param("after", utc(after))
                .param("before", utc(before))
                .query((rs, n) -> new StatusChange(
                        DeviceStatus.valueOf(rs.getString("status")),
                        rs.getObject("changed_at", OffsetDateTime.class).toInstant()))
                .list();
    }

    // The PostgreSQL JDBC driver doesn't accept java.time.Instant as a parameter, so we convert.
    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}