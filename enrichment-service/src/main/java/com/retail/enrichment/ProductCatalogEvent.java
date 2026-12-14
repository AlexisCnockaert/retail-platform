package com.retail.enrichment;

public record ProductCatalogEvent(
        String productId,
        String sku,
        String name,
        String category,
        String description,
        boolean active
) {}
