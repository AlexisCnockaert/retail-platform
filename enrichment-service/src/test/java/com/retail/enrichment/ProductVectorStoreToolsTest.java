package com.retail.enrichment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductVectorStoreToolsTest {

    @Mock
    private VectorStore vectorStore;

    @Mock
    private CatalogEnrichmentService enrichmentService;

    @Test
    void exposesSimilarProductSearchTool() {
        when(vectorStore.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(
                        Document.builder()
                                .id("product-1")
                                .text("Laptop travel")
                                .build()));
        ProductVectorStoreTools tools =
                new ProductVectorStoreTools(vectorStore, enrichmentService);

        List<String> results = tools.searchSimilarProducts("travel laptop", 3);

        assertThat(results).containsExactly("Laptop travel");
        verify(vectorStore).similaritySearch(any(SearchRequest.class));
    }

    @Test
    void exposesGetAndLaunchEnrichmentTools() {
        EnrichedCatalog catalog = new EnrichedCatalog(
                "product-1", "SKU-1", "Laptop", "Description longue",
                "Electronics", List.of("laptop"), "Professionals");
        when(enrichmentService.findByProductId("product-1"))
                .thenReturn(catalog);
        when(enrichmentService.enrich(any(ProductCatalogEvent.class)))
                .thenReturn(catalog);
        ProductVectorStoreTools tools =
                new ProductVectorStoreTools(vectorStore, enrichmentService);

        assertThat(tools.getProductEnrichment("product-1")).isEqualTo(catalog);
        assertThat(tools.launchProductEnrichment(
                "product-1", "SKU-1", "Laptop",
                "Electronics", "Description")).isEqualTo(catalog);

        verify(enrichmentService).findByProductId("product-1");
        verify(enrichmentService).enrich(any(ProductCatalogEvent.class));
    }
}
