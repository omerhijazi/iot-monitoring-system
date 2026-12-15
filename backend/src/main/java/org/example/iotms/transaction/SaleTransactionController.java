package org.example.iotms.transaction;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/devices/{deviceId}/transactions")
public class SaleTransactionController {

    private final SaleTransactionService service;

    public SaleTransactionController(SaleTransactionService service) {
        this.service = service;
    }

    /** Returns {@code 201 Created} for a new sale, or {@code 200 OK} when returning an idempotent retry. */
    @PostMapping
    public ResponseEntity<SaleTransactionResponse> record(@PathVariable UUID deviceId,
                                                          @Valid @RequestBody RecordTransactionRequest request) {
        var result = service.record(deviceId, request);
        return ResponseEntity
                .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(SaleTransactionResponse.from(result.transaction()));
    }

    @GetMapping
    public List<SaleTransactionResponse> recent(@PathVariable UUID deviceId) {
        return service.recent(deviceId).stream().map(SaleTransactionResponse::from).toList();
    }
}