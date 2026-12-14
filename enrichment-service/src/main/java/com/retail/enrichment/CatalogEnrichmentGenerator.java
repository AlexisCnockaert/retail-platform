package com.retail.enrichment;

@FunctionalInterface
public interface CatalogEnrichmentGenerator {
    EnrichedCatalog generate(ProductCatalogEvent event);
}
