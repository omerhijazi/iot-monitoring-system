package org.example.iotms.common;

import org.example.iotms.device.DeviceNotFoundException;
import org.example.iotms.device.DuplicateDeviceException;
import org.example.iotms.inventory.InsufficientStockException;
import org.example.iotms.inventory.InvalidStockException;
import org.example.iotms.product.DuplicateProductException;
import org.example.iotms.product.ProductNotFoundException;
import org.example.iotms.report.InvalidReportRangeException;
import org.example.iotms.transaction.TransactionIdConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void notFoundExceptions_mapTo404ProblemDetail() {
        UUID deviceId = UUID.randomUUID();

        ProblemDetail deviceProblem = handler.notFound(new DeviceNotFoundException(deviceId));
        ProblemDetail productProblem = handler.notFound(new ProductNotFoundException(42L));

        assertThat(deviceProblem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(deviceProblem.getDetail()).contains(deviceId.toString());
        assertThat(productProblem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(productProblem.getDetail()).contains("42");
    }

    @Test
    void conflictExceptions_mapTo409ProblemDetail() {
        UUID deviceId = UUID.randomUUID();
        UUID txId = UUID.randomUUID();

        assertThat(handler.conflict(new DuplicateDeviceException("SN-1")).getStatus())
                .isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(handler.conflict(new DuplicateProductException("SKU-1")).getStatus())
                .isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(handler.conflict(new InsufficientStockException(deviceId, 1L, 5)).getStatus())
                .isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(handler.conflict(new TransactionIdConflictException(txId)).getStatus())
                .isEqualTo(HttpStatus.CONFLICT.value());
    }

    @Test
    void badRequestExceptions_mapTo400ProblemDetail() {
        ProblemDetail stockProblem = handler.badRequest(new InvalidStockException("Quantity cannot exceed capacity"));
        ProblemDetail rangeProblem = handler.badRequest(new InvalidReportRangeException("'from' must not be after 'to'"));

        assertThat(stockProblem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(stockProblem.getDetail()).isEqualTo("Quantity cannot exceed capacity");
        assertThat(rangeProblem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(rangeProblem.getDetail()).isEqualTo("'from' must not be after 'to'");
    }

    @Test
    void dataIntegrityViolation_mapsTo409WithGenericRetryMessage() {
        ProblemDetail problem = handler.integrity(new DataIntegrityViolationException("duplicate key"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getDetail()).isEqualTo("Conflicting data; please retry");
    }
}

