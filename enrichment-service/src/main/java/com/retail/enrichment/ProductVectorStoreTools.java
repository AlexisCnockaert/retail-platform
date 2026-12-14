package com.retail.enrichment;

import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Lazy;

import java.util.List;

@Component
public class ProductVectorStoreTools {

    private final VectorStore vectorStore;
    private final CatalogEnrichmentService enrichmentService;

    public ProductVectorStoreTools(
            VectorStore vectorStore,
            @Lazy CatalogEnrichmentService enrichmentService) {
        this.vectorStore = vectorStore;
        this.enrichmentService = enrichmentService;
    }

    @Tool(name = "search_similar_products",
            description = "Search for similar enriched catalog products")
    public List<String> searchSimilarProducts(String query, int limit) {
        int topK = Math.max(1, Math.min(limit, 10));
        return vectorStore.similaritySearch(
                        SearchRequest.builder()
                                .query(query)
                                .topK(topK)
                                .similarityThreshold(0.0)
                                .build())
                .stream()
                .map(Document::getText)
                .toList();
    }

    @Tool(name = "get_product_enrichment",
            description = "Get the validated enriched catalog for a product ID")
    public EnrichedCatalog getProductEnrichment(String productId) {
        return enrichmentService.findByProductId(productId);
    }

    @Tool(name = "launch_product_enrichment",
            description = "Validate and launch enrichment for a catalog product")
    public EnrichedCatalog launchProductEnrichment(
            String productId,
            String sku,
            String name,
            String category,
            String description) {
        return enrichmentService.enrich(new ProductCatalogEvent(
                productId, sku, name, category, description, true));
    }
}
