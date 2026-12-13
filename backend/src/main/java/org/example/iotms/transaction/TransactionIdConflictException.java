package org.example.iotms.transaction;

import java.util.UUID;

public class TransactionIdConflictException extends RuntimeException {
    public TransactionIdConflictException(UUID id) {
        super("Transaction " + id + " already exists for a different device");
    }
}