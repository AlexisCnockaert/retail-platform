package com.retail.enrichment;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EnrichmentReviewStoreTest {

    @Test
    void pendingThenApprovedPublishesOnlyApprovedCatalog() {
        EnrichmentReviewStore store = new EnrichmentReviewStore();

        EnrichmentReview pending = store.pending("product-1");
        assertThat(pending.status()).isEqualTo(ReviewStatus.PENDING);
        assertThat(store.isApproved("product-1")).isFalse();

        EnrichmentReview approved = store.review(
                "product-1",
                new ReviewRequest(
                        ReviewStatus.APPROVED,
                        "Alexis",
                        "Valid catalog text"));

        assertThat(approved.status()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(store.isApproved("product-1")).isTrue();
    }

    @Test
    void rejectedCatalogIsNotApproved() {
        EnrichmentReviewStore store = new EnrichmentReviewStore();
        store.pending("product-1");

        store.review(
                "product-1",
                new ReviewRequest(
                        ReviewStatus.REJECTED,
                        "Alexis",
                        "Incorrect description"));

        assertThat(store.isApproved("product-1")).isFalse();
    }
}
