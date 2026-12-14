package com.retail.enrichment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProductCatalogListenerTest {

    @Mock
    private CatalogEnrichmentService service;

    @Test
    void forwardsIndependentEventToEnrichmentService() {
        ProductCatalogListener listener = new ProductCatalogListener(service);
        ProductCatalogEvent event = new ProductCatalogEvent(
                "product-1", "SKU-1", "Laptop", "Electronics",
                "Portable laptop", true);

        listener.onProductChanged(event);

        verify(service).enrich(event);
    }
}
