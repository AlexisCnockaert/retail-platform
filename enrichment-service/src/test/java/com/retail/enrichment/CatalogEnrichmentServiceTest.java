package com.retail.enrichment;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogEnrichmentServiceTest {

    private final CatalogEnrichmentValidator validator =
            new CatalogEnrichmentValidator();

    @Test
    void acceptsValidEnrichment() {
        CatalogEnrichmentGenerator generator = event ->
                new EnrichedCatalog(
                        event.productId(),
                        event.sku(),
                        "Premium travel laptop",
                        "A lightweight and durable laptop designed for frequent travelers.",
                        "Electronics",
                        List.of("laptop", "travel", "portable"),
                        "Professionnels");
        CatalogEnrichmentService service =
                new CatalogEnrichmentService(generator, validator);

        EnrichedCatalog result = service.enrich(sourceEvent());

        assertThat(result.productId()).isEqualTo("product-1");
        assertThat(result.tags()).containsExactly("laptop", "travel", "portable");
        assertThat(service.findByProductId("product-1")).isEqualTo(result);
    }

    @Test
    void retriesInvalidOutputAndStoresSuccessfulThirdAttempt() {
        AtomicInteger attempts = new AtomicInteger();
        CatalogEnrichmentGenerator generator = event -> {
            if (attempts.incrementAndGet() < 3) {
                return new EnrichedCatalog(
                        "wrong-product",
                        event.sku(),
                        "Bad",
                        "Too short",
                        "",
                        List.of(),
                        "");
            }
            return validResult(event);
        };
        CatalogEnrichmentService service =
                new CatalogEnrichmentService(generator, validator);

        EnrichedCatalog result = service.enrich(sourceEvent());

        assertThat(attempts).hasValue(3);
        assertThat(result.title()).isEqualTo("Premium travel laptop");
    }

    @Test
    void rejectsAfterThreeInvalidAttempts() {
        AtomicInteger attempts = new AtomicInteger();
        CatalogEnrichmentGenerator generator = event -> {
            attempts.incrementAndGet();
            return new EnrichedCatalog(
                    "wrong-product",
                    event.sku(),
                    "Bad",
                    "Too short",
                    "",
                    List.of(),
                    "");
        };
        CatalogEnrichmentService service =
                new CatalogEnrichmentService(generator, validator);

        assertThatThrownBy(() -> service.enrich(sourceEvent()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rejected after 3 attempts");
        assertThat(attempts).hasValue(3);
    }

    @Test
    void rejectsAlteredSku() {
        CatalogEnrichmentGenerator generator = event ->
                new EnrichedCatalog(
                        event.productId(),
                        "ALTERED-SKU",
                        "Premium travel laptop",
                        "A lightweight and durable laptop designed for frequent travelers.",
                        "Electronics",
                        List.of("laptop"),
                        "Professionals");
        CatalogEnrichmentService service =
                new CatalogEnrichmentService(generator, validator);

        assertThatThrownBy(() -> service.enrich(sourceEvent()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rejected after 3 attempts");
    }

    @Test
    void rejectsGenericAllAudience() {
        CatalogEnrichmentGenerator generator = event ->
                new EnrichedCatalog(
                        event.productId(),
                        event.sku(),
                        "Chaise bleue",
                        "Une chaise bleue confortable pour une cuisine moderne.",
                        "Mobilier",
                        List.of("chaise", "bleu", "cuisine"),
                        "all");
        CatalogEnrichmentService service =
                new CatalogEnrichmentService(generator, validator);

        assertThatThrownBy(() -> service.enrich(sourceEvent()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rejected after 3 attempts");
    }

    private ProductCatalogEvent sourceEvent() {
        return new ProductCatalogEvent(
                "product-1",
                "LAP-1",
                "Travel Laptop",
                "Electronics",
                "Laptop for travel",
                true);
    }

    private EnrichedCatalog validResult(ProductCatalogEvent event) {
        return new EnrichedCatalog(
                event.productId(),
                event.sku(),
                "Premium travel laptop",
                "A lightweight and durable laptop designed for frequent travelers.",
                "Electronics",
                List.of("laptop", "travel", "portable"),
                "Professionnels");
    }
}
