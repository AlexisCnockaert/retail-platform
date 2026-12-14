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
                Cree une fiche catalogue en francais pour ce produit.
                Preserve exactement productId et sku.
                Utilise uniquement des mots francais pour title, description,
                category, tags et audience.
                Retourne uniquement un objet JSON valide avec ces champs:
                title, description, category, tags, audience.
                Ne retourne aucun commentaire, texte explicatif ou balise Markdown.
                title doit contenir entre 2 et 120 caracteres.
                description doit contenir entre 20 et 1000 caracteres.
                category doit reprendre exactement la categorie source.
                tags doit etre une liste JSON de 1 a 10 mots ou expressions francaises,
                sans mot anglais.
                audience doit etre exactement une de ces valeurs:
                Particuliers, Professionnels, Familles, Etudiants, Sportifs,
                Cuisiniers, Randonneurs, Jardiniers, Lecteurs, Tous.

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
