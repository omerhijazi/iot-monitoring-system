package org.example.iotms.common;

import org.example.iotms.device.DeviceNotFoundException;
import org.example.iotms.device.DuplicateDeviceException;
import org.example.iotms.inventory.InsufficientStockException;
import org.example.iotms.inventory.InvalidStockException;
import org.example.iotms.product.DuplicateProductException;
import org.example.iotms.product.ProductNotFoundException;
import org.example.iotms.report.InvalidReportRangeException;
import org.example.iotms.transaction.TransactionIdConflictException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Translates domain and persistence exceptions into RFC 9457 {@link ProblemDetail} HTTP responses
 * so controllers stay focused on happy-path request handling.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler({DeviceNotFoundException.class, ProductNotFoundException.class})
    ProblemDetail notFound(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler({DuplicateDeviceException.class, DuplicateProductException.class,
            InsufficientStockException.class, TransactionIdConflictException.class})
    ProblemDetail conflict(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler({InvalidStockException.class, InvalidReportRangeException.class})
    ProblemDetail badRequest(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    // Safety net for race conditions, e.g. two identical transaction IDs arriving at the same instant
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrity(DataIntegrityViolationException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Conflicting data; please retry");
    }
}