package org.example.iotms.product;

public class DuplicateProductException extends RuntimeException {
    public DuplicateProductException(String sku) {
        super("A product with SKU '" + sku + "' already exists");
    }
}