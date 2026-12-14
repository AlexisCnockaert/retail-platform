package com.retail.enrichment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ReviewRequest(
        @NotNull ReviewStatus status,
        @NotBlank String reviewer,
        String comment
) {}
