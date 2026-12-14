package com.retail.enrichment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.UUID;

@Service
public class CatalogEnrichmentService {

    private static final Logger log =
            LoggerFactory.getLogger(CatalogEnrichmentService.class);
    private static final int MAX_ATTEMPTS = 3;

    private final CatalogEnrichmentGenerator generator;
    private final CatalogEnrichmentValidator validator;
    private final ConcurrentHashMap<String, EnrichedCatalog> enrichedCatalog =
            new ConcurrentHashMap<>();
    private final EnrichmentReviewStore reviewStore;
    private VectorStore vectorStore;
    private MeterRegistry meterRegistry;

    public CatalogEnrichmentService(
            CatalogEnrichmentGenerator generator,
            CatalogEnrichmentValidator validator) {
        this.generator = generator;
        this.validator = validator;
        this.reviewStore = null;
    }

    public CatalogEnrichmentService(
            CatalogEnrichmentGenerator generator,
            CatalogEnrichmentValidator validator,
            VectorStore vectorStore) {
        this.generator = generator;
        this.validator = validator;
        this.vectorStore = vectorStore;
        this.reviewStore = null;
    }

    @Autowired
    public CatalogEnrichmentService(
            CatalogEnrichmentGenerator generator,
            CatalogEnrichmentValidator validator,
            VectorStore vectorStore,
            MeterRegistry meterRegistry,
            EnrichmentReviewStore reviewStore) {
        this.generator = generator;
        this.validator = validator;
        this.vectorStore = vectorStore;
        this.meterRegistry = meterRegistry;
        this.reviewStore = reviewStore;
    }

    public EnrichedCatalog enrich(ProductCatalogEvent event) {
        IllegalArgumentException lastFailure = null;
        Timer.Sample sample = meterRegistry == null
                ? null
                : Timer.start(meterRegistry);

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            if (meterRegistry != null) {
                Counter.builder("catalog.enrichment.attempt")
                        .tag("product_id", event.productId())
                        .register(meterRegistry)
                        .increment();
            }
            try {
                EnrichedCatalog result = generator.generate(event);
                validator.validate(event, result);
                if (vectorStore != null) {
                    vectorStore.add(List.of(Document.builder()
                            .id(UUID.nameUUIDFromBytes(
                                    event.productId().getBytes(java.nio.charset.StandardCharsets.UTF_8))
                                    .toString())
                            .text("""
                                    %s %s %s %s
                                    %s
                                    """.formatted(
                                    result.title(), result.category(),
                                    result.description(), result.audience(),
                                    String.join(", ", result.tags())))
                            .metadata("productId", event.productId())
                            .metadata("sku", event.sku())
                            .metadata("category", result.category())
                            .build()));
                }
                enrichedCatalog.put(event.productId(), result);
                if (reviewStore != null) {
                    reviewStore.pending(event.productId());
                }
                if (meterRegistry != null) {
                    Counter.builder("catalog.enrichment.success")
                            .register(meterRegistry)
                            .increment();
                    sample.stop(Timer.builder("catalog.enrichment.duration")
                            .register(meterRegistry));
                }
                log.info("Catalog enriched: productId={} attempt={}",
                        event.productId(), attempt);
                return result;
            } catch (RuntimeException exception) {
                log.warn("Enrichment rejected for productId={} reason={}",
                        event.productId(), exception.getMessage());
                lastFailure = exception instanceof IllegalArgumentException
                        ? (IllegalArgumentException) exception
                        : new IllegalArgumentException("Generator failed", exception);
                log.warn("Invalid enrichment for productId={} attempt={}/{}",
                        event.productId(), attempt, MAX_ATTEMPTS);
            }
        }

        if (meterRegistry != null) {
            Counter.builder("catalog.enrichment.rejected")
                    .register(meterRegistry)
                    .increment();
            if (sample != null) {
                sample.stop(Timer.builder("catalog.enrichment.duration")
                        .register(meterRegistry));
            }
        }
        throw new IllegalArgumentException(
                "Catalog enrichment rejected after " + MAX_ATTEMPTS + " attempts",
                lastFailure);
    }

    public EnrichedCatalog findByProductId(String productId) {
        return enrichedCatalog.get(productId);
    }
}
