package org.example.iotms.report;

import java.time.LocalDate;

public record ReportResponse<T>(LocalDate from, LocalDate to, String timeZone, T data) {}