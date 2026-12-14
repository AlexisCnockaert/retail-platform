package com.retail.enrichment;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

@Component
public class OllamaCatalogEnrichmentGenerator implements CatalogEnrichmentGenerator {

    private final ChatClient chatClient;

    public OllamaCatalogEnrichmentGenerator(ChatModel chatModel) {
        this.chatClient = ChatClient.builder(chatModel).build();
    }

    @Override
    public EnrichedCatalog generate(ProductCatalogEvent event) {
        String prompt = """
                Create a catalog enrichment for this product.
                Preserve the exact productId and sku.
                Return only JSON with title, description, category, tags and audience.

                Product:
                productId=%s
                sku=%s
                name=%s
                category=%s
                description=%s
                active=%s
                """.formatted(
                event.productId(), event.sku(), event.name(), event.category(),
                event.description(), event.active());

        return chatClient.prompt(prompt).call().entity(EnrichedCatalog.class);
    }
}
