package org.example.iotms.product;

import java.math.BigDecimal;

public record ProductResponse(Long id, String sku, String name, BigDecimal price) {
    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getPrice());
    }
}