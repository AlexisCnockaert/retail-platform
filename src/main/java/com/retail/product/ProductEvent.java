package com.retail.product;

public record ProductEvent(
        String productId,
        String sku,
        String name,
        String category,
        String description,
        boolean active
) {}
