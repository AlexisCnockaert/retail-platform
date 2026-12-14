package com.retail.enrichment;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/enriched")
public class EnrichmentController {

    private final CatalogEnrichmentService enrichmentService;
    private final EnrichmentReviewStore reviewStore;

    public EnrichmentController(
            CatalogEnrichmentService enrichmentService,
            EnrichmentReviewStore reviewStore) {
        this.enrichmentService = enrichmentService;
        this.reviewStore = reviewStore;
    }

    @GetMapping("/{productId}")
    public ResponseEntity<EnrichedCatalog> get(@PathVariable String productId) {
        EnrichedCatalog result = enrichmentService.findByProductId(productId);
        return result == null || !reviewStore.isApproved(productId)
                ? ResponseEntity.notFound().build()
                : ResponseEntity.ok(result);
    }
}
