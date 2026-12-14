package com.retail.enrichment;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/enriched")
public class ReviewController {

    private final EnrichmentReviewStore reviewStore;

    public ReviewController(EnrichmentReviewStore reviewStore) {
        this.reviewStore = reviewStore;
    }

    @GetMapping("/{productId}/review")
    public ResponseEntity<EnrichmentReview> getReview(
            @PathVariable String productId) {
        return reviewStore.find(productId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{productId}/review")
    public ResponseEntity<EnrichmentReview> updateReview(
            @PathVariable String productId,
            @RequestBody @Valid ReviewRequest request) {
        if (reviewStore.find(productId).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(reviewStore.review(productId, request));
    }
}
