package org.example.iotms.telemetry;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record TelemetryRequest(
        @NotNull TelemetryType eventType,
        Map<String, Object> payload
) {}