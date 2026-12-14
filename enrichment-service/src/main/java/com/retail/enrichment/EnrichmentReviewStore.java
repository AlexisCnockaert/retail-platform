package com.retail.enrichment;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class EnrichmentReviewStore {

    private final ConcurrentHashMap<String, EnrichmentReview> reviews =
            new ConcurrentHashMap<>();

    public EnrichmentReview pending(String productId) {
        EnrichmentReview review = new EnrichmentReview(
                productId, ReviewStatus.PENDING, null, null, null);
        reviews.put(productId, review);
        return review;
    }

    public EnrichmentReview review(
            String productId,
            ReviewRequest request) {
        EnrichmentReview review = new EnrichmentReview(
                productId,
                request.status(),
                request.reviewer(),
                request.comment(),
                Instant.now());
        reviews.put(productId, review);
        return review;
    }

    public Optional<EnrichmentReview> find(String productId) {
        return Optional.ofNullable(reviews.get(productId));
    }

    public boolean isApproved(String productId) {
        EnrichmentReview review = reviews.get(productId);
        return review != null
                && review.status() == ReviewStatus.APPROVED;
    }
}
