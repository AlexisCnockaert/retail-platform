package com.retail.enrichment;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class CatalogEnrichmentValidator {

    private static final Set<String> ALLOWED_AUDIENCES = Set.of(
            "Particuliers",
            "Professionnels",
            "Familles",
            "Etudiants",
            "Sportifs",
            "Cuisiniers",
            "Randonneurs",
            "Jardiniers",
            "Lecteurs",
            "Tous");

    public void validate(ProductCatalogEvent source, EnrichedCatalog result) {
        if (result == null) {
            throw new IllegalArgumentException("Enrichment is null");
        }
        if (!source.productId().equals(result.productId())) {
            throw new IllegalArgumentException("Product ID was altered");
        }
        if (!source.sku().equals(result.sku())) {
            throw new IllegalArgumentException("SKU was altered");
        }
        requireText(result.title(), 2, 120, "title");
        requireText(result.description(), 20, 1000, "description");
        requireText(result.category(), 2, 80, "category");
        if (!ALLOWED_AUDIENCES.contains(result.audience())) {
            throw new IllegalArgumentException(
                    "Audience must be one of: " + ALLOWED_AUDIENCES);
        }

        List<String> tags = result.tags();
        if (tags == null || tags.isEmpty() || tags.size() > 10) {
            throw new IllegalArgumentException("Tags must contain between 1 and 10 values");
        }
        if (tags.stream().anyMatch(tag ->
                tag == null || tag.isBlank() || tag.length() > 40)) {
            throw new IllegalArgumentException("Every tag must be non-empty and at most 40 characters");
        }
    }

    private void requireText(String value, int minimum, int maximum, String field) {
        if (value == null || value.isBlank()
                || value.length() < minimum
                || value.length() > maximum) {
            throw new IllegalArgumentException(
                    field + " must contain between " + minimum + " and " + maximum + " characters");
        }
    }
}
