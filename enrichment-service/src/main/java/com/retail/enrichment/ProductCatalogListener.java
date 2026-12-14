package com.retail.enrichment;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ProductCatalogListener {

    private final CatalogEnrichmentService enrichmentService;

    public ProductCatalogListener(CatalogEnrichmentService enrichmentService) {
        this.enrichmentService = enrichmentService;
    }

    @KafkaListener(
            topics = {"product.created", "product.updated"},
            groupId = "enrichment-service")
    public void onProductChanged(ProductCatalogEvent event) {
        enrichmentService.enrich(event);
    }
}
