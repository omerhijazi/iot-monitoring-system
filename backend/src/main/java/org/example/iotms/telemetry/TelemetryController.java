package org.example.iotms.telemetry;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/devices/{deviceId}/telemetry")
public class TelemetryController {

    private final TelemetryService service;

    public TelemetryController(TelemetryService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TelemetryResponse record(@PathVariable UUID deviceId,
                                    @Valid @RequestBody TelemetryRequest request) {
        return TelemetryResponse.from(service.record(deviceId, request));
    }

    @GetMapping
    public List<TelemetryResponse> recent(@PathVariable UUID deviceId) {
        return service.recent(deviceId).stream().map(TelemetryResponse::from).toList();
    }
}