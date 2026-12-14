package com.retail.enrichment;

import java.time.Instant;

public record EnrichmentReview(
        String productId,
        ReviewStatus status,
        String reviewer,
        String comment,
        Instant reviewedAt
) {}
