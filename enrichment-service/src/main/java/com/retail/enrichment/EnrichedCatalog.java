package com.retail.enrichment;

import java.util.List;

public record EnrichedCatalog(
        String productId,
        String sku,
        String title,
        String description,
        String category,
        List<String> tags,
        String audience
) {}
