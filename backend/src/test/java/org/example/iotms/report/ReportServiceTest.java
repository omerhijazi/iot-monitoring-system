package org.example.iotms.report;

import org.example.iotms.device.DeviceService;
import org.example.iotms.device.DeviceStatus;
import org.example.iotms.report.ReportRepository.DeviceRef;
import org.example.iotms.report.ReportRepository.StatusChange;
import org.example.iotms.report.ReportRows.DailySales;
import org.example.iotms.report.ReportRows.Summary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock ReportRepository repository;
    @Mock DeviceService deviceService;

    private ReportService service;

    @BeforeEach
    void setUp() {
        service = new ReportService(repository, deviceService, "UTC");
    }

    @Test
    void summary_withNullDates_defaultsToLast7DaysInclusive() {
        var expected = new Summary(10, 20, new BigDecimal("100.00"), 1, 2, 3);
        when(repository.summary(any(), any())).thenReturn(expected);

        var response = service.summary(null, null);

        assertThat(response.timeZone()).isEqualTo("UTC");
        assertThat(response.to()).isEqualTo(LocalDate.now(java.time.ZoneOffset.UTC));
        assertThat(response.from()).isEqualTo(response.to().minusDays(6));
        assertThat(response.data()).isEqualTo(expected);
    }

    @Test
    void range_fromAfterTo_throwsInvalidReportRangeException() {
        LocalDate from = LocalDate.of(2025, 2, 10);
        LocalDate to = LocalDate.of(2025, 2, 1);

        assertThatThrownBy(() -> service.summary(from, to))
                .isInstanceOf(InvalidReportRangeException.class);
    }

    @Test
    void range_exceeding366Days_throwsInvalidReportRangeException() {
        LocalDate from = LocalDate.of(2024, 1, 1);
        LocalDate to = LocalDate.of(2025, 1, 2);

        assertThatThrownBy(() -> service.summary(from, to))
                .isInstanceOf(InvalidReportRangeException.class);
    }

    @Test
    void dailySales_fillsDaysWithoutSalesWithZeros() {
        LocalDate from = LocalDate.of(2025, 1, 1);
        LocalDate to = LocalDate.of(2025, 1, 3);
        UUID deviceId = UUID.randomUUID();
        when(repository.dailySales(any(), any(), eq("UTC"), eq(deviceId)))
                .thenReturn(List.of(new DailySales("2025-01-02", 2, 4, new BigDecimal("12.00"))));

        var response = service.dailySales(from, to, deviceId);

        verify(deviceService).getById(deviceId);
        assertThat(response.data()).containsExactly(
                new DailySales("2025-01-01", 0, 0, BigDecimal.ZERO),
                new DailySales("2025-01-02", 2, 4, new BigDecimal("12.00")),
                new DailySales("2025-01-03", 0, 0, BigDecimal.ZERO)
        );
    }

    @Test
    void topProducts_clampsLimitBetween1And50() {
        LocalDate day = LocalDate.of(2025, 1, 1);
        when(repository.topProducts(any(), any(), eq(1))).thenReturn(List.of());
        when(repository.topProducts(any(), any(), eq(50))).thenReturn(List.of());

        service.topProducts(day, day, 0);
        service.topProducts(day, day, 200);

        verify(repository).topProducts(any(), any(), eq(1));
        verify(repository).topProducts(any(), any(), eq(50));
    }

    @Test
    void uptime_computesOnlineSecondsPercentageAndOutages() {
        LocalDate day = LocalDate.of(2025, 1, 1);
        Instant start = Instant.parse("2025-01-01T00:00:00Z");
        Instant end = Instant.parse("2025-01-02T00:00:00Z");

        UUID onlineDeviceId = UUID.randomUUID();
        UUID futureDeviceId = UUID.randomUUID();
        when(repository.devices()).thenReturn(List.of(
                new DeviceRef(onlineDeviceId, "D1", Instant.parse("2024-12-01T00:00:00Z")),
                new DeviceRef(futureDeviceId, "D2", Instant.parse("2025-02-01T00:00:00Z"))
        ));
        when(repository.statusAt(onlineDeviceId, start)).thenReturn(Optional.of(DeviceStatus.ONLINE));
        when(repository.changesBetween(onlineDeviceId, start, end)).thenReturn(List.of(
                new StatusChange(DeviceStatus.OFFLINE, Instant.parse("2025-01-01T12:00:00Z")),
                new StatusChange(DeviceStatus.ONLINE, Instant.parse("2025-01-01T18:00:00Z"))
        ));

        var result = service.uptime(day, day).data();

        assertThat(result).hasSize(2);
        var d1 = result.get(0);
        assertThat(d1.observedSeconds()).isEqualTo(86400);
        assertThat(d1.onlineSeconds()).isEqualTo(64800);
        assertThat(d1.uptimePercent()).isEqualTo(75.0);
        assertThat(d1.outages()).isEqualTo(1);

        var d2 = result.get(1);
        assertThat(d2.uptimePercent()).isNull();
        assertThat(d2.observedSeconds()).isZero();
    }
}

