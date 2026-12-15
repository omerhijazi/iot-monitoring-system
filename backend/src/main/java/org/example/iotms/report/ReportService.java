package org.example.iotms.report;

import org.example.iotms.device.DeviceService;
import org.example.iotms.device.DeviceStatus;
import org.example.iotms.report.ReportRepository.DeviceRef;
import org.example.iotms.report.ReportRepository.StatusChange;
import org.example.iotms.report.ReportRows.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ReportService {

    private static final int MAX_DAYS = 366;

    private record Range(LocalDate from, LocalDate to, Instant start, Instant end) {}

    private final ReportRepository repository;
    private final DeviceService deviceService;
    private final ZoneId zone;

    public ReportService(ReportRepository repository, DeviceService deviceService,
                         @Value("${iotms.report.zone:Asia/Riyadh}") String zoneId) {
        this.repository = repository;
        this.deviceService = deviceService;
        this.zone = ZoneId.of(zoneId);
    }

    public ReportResponse<Summary> summary(LocalDate from, LocalDate to) {
        Range r = range(from, to);
        return response(r, repository.summary(r.start(), r.end()));
    }

    public ReportResponse<List<DeviceSales>> salesByDevice(LocalDate from, LocalDate to) {
        Range r = range(from, to);
        return response(r, repository.salesByDevice(r.start(), r.end()));
    }

    public ReportResponse<List<DailySales>> dailySales(LocalDate from, LocalDate to, UUID deviceId) {
        Range r = range(from, to);
        if (deviceId != null) {
            deviceService.getById(deviceId); // 404 if unknown
        }
        Map<String, DailySales> byDay = new HashMap<>();
        for (DailySales row : repository.dailySales(r.start(), r.end(), zone.getId(), deviceId)) {
            byDay.put(row.date(), row);
        }
        // fill days without sales with zeros so charts have no gaps
        List<DailySales> rows = new ArrayList<>();
        for (LocalDate day = r.from(); !day.isAfter(r.to()); day = day.plusDays(1)) {
            rows.add(byDay.getOrDefault(day.toString(), new DailySales(day.toString(), 0, 0, BigDecimal.ZERO)));
        }
        return response(r, rows);
    }

    public ReportResponse<List<TopProduct>> topProducts(LocalDate from, LocalDate to, int limit) {
        Range r = range(from, to);
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return response(r, repository.topProducts(r.start(), r.end(), safeLimit));
    }

    /**
     * Computes each device's uptime from its status-change history rather than a single status column.
     * Clamps {@code windowEnd} to {@code now} (future hours aren't observed yet) and starts at
     * {@code device.createdAt} so newly registered devices aren't penalized for time before they existed.
     */
    public ReportResponse<List<DeviceUptime>> uptime(LocalDate from, LocalDate to) {
        Range r = range(from, to);
        Instant now = Instant.now();
        Instant windowEnd = r.end().isBefore(now) ? r.end() : now; // can't observe the future
        List<DeviceUptime> rows = new ArrayList<>();
        for (DeviceRef device : repository.devices()) {
            rows.add(uptimeFor(device, r.start(), windowEnd));
        }
        return response(r, rows);
    }

    private DeviceUptime uptimeFor(DeviceRef device, Instant windowStart, Instant windowEnd) {
        // don't count time before the device existed as downtime
        Instant start = device.createdAt().isAfter(windowStart) ? device.createdAt() : windowStart;
        if (!start.isBefore(windowEnd)) {
            return new DeviceUptime(device.id(), device.name(), null, 0, 0, 0);
        }

        DeviceStatus status = repository.statusAt(device.id(), start).orElse(DeviceStatus.OFFLINE);
        Instant cursor = start;
        Duration online = Duration.ZERO;
        int outages = 0;

        for (StatusChange change : repository.changesBetween(device.id(), start, windowEnd)) {
            if (status == DeviceStatus.ONLINE) {
                online = online.plus(Duration.between(cursor, change.at()));
                if (change.status() == DeviceStatus.OFFLINE) {
                    outages++;
                }
            }
            cursor = change.at();
            status = change.status();
        }
        if (status == DeviceStatus.ONLINE) {
            online = online.plus(Duration.between(cursor, windowEnd));
        }

        long observed = Duration.between(start, windowEnd).toSeconds();
        double percent = observed == 0 ? 0 : Math.round(online.toSeconds() * 10000.0 / observed) / 100.0;
        return new DeviceUptime(device.id(), device.name(), percent, online.toSeconds(), observed, outages);
    }

    /**
     * Converts inclusive local dates in {@code zone} into half-open UTC instants {@code [start, end)}
     * so boundary queries don't drop or double-count midnight events. Defaults to the last 7 days.
     */
    private Range range(LocalDate from, LocalDate to) {
        LocalDate toDate = to != null ? to : LocalDate.now(zone);
        LocalDate fromDate = from != null ? from : toDate.minusDays(6);
        if (fromDate.isAfter(toDate)) {
            throw new InvalidReportRangeException("'from' must not be after 'to'");
        }
        if (ChronoUnit.DAYS.between(fromDate, toDate) >= MAX_DAYS) {
            throw new InvalidReportRangeException("Range cannot exceed " + MAX_DAYS + " days");
        }
        return new Range(fromDate, toDate,
                fromDate.atStartOfDay(zone).toInstant(),
                toDate.plusDays(1).atStartOfDay(zone).toInstant());
    }

    private <T> ReportResponse<T> response(Range r, T data) {
        return new ReportResponse<>(r.from(), r.to(), zone.getId(), data);
    }
}