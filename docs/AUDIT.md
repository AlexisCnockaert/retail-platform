# Audit du dépôt

Audit en lecture seule du dépôt au 13 décembre 2026. Les versions ci-dessous
sont celles déclarées dans les fichiers du projet ; elles n'ont pas été
comparées aux dernières versions disponibles.

## Résumé

Le dépôt contient trois applications Spring Boot distinctes : `retail-platform`,
`config-server` et `notification-service`. L'application principale expose des
API produits, stock et commandes, persiste dans MongoDB et publie des événements
Kafka. Le consommateur de notifications utilise son propre DTO pour
`stock.updated` et représente `occurredAt` comme une chaîne ISO-8601.

## Versions et dépendances

Les trois `pom.xml` déclarent Java 21, Spring Boot 3.5.14 et Spring Cloud
2025.0.0.

- `retail-platform` : Web MVC, Spring Data MongoDB, Spring Kafka, Spring Cloud
  Config, validation, Lombok, DevTools et springdoc-openapi 2.8.9.
- Tests de l'application principale : `spring-boot-starter-test` et
  `spring-kafka-test`.
- `config-server` : Spring Cloud Config Server et `spring-boot-starter-test`.
- `notification-service` : Spring Kafka, Spring Cloud Config et
  `spring-boot-starter-test`.

Les applications sont construites séparément : le POM racine n'est pas un
agrégateur Maven de ces trois projets.

## Applications et packages

- `retail-platform` (`src/main/java/com/retail`) : packages `common`, `config`,
  `product`, `stock` et `order`. Il contient les contrôleurs, services,
  repositories MongoDB, modèles et DTO propres à l'application.
- `config-server` (`config-server/src/main/java/com/retail/configserver`) :
  serveur Spring Cloud Config.
- `notification-service`
  (`notification-service/src/main/java/com/retail/notification`) : écouteur
  Kafka et DTO local au consommateur.

## API REST

Tous les endpoints de l'application principale sont sous `/api/v1`.

| Domaine | Endpoints |
|---|---|
| Produits | `GET /products` (pagination, filtre catégorie), `GET /products/{id}`, `GET /products/sku/{sku}`, `POST /products`, `PUT /products/{id}`, `DELETE /products/{id}` |
| Stock | `GET /stock/{productId}`, `POST /stock`, `PATCH /stock/{productId}/adjust` |
| Commandes | `GET /orders` (par `customerId`, pagination), `GET /orders/{id}`, `POST /orders` |

Les contrôleurs appliquent la validation Jakarta sur les requêtes. Le gestionnaire
global retourne notamment `404` pour une ressource absente et `400` pour une
entrée invalide ou un argument illégal.

## Kafka

Les topics sont déclarés dans `KafkaTopics` et configurés avec trois partitions
et un facteur de réplication de un :

- `order.placed` : publié lors de la création d'une commande. Le message JSON
  contient `orderId`, `customerId`, `items`, `totalAmount` et `placedAt`.
  Le consommateur interne ajuste ensuite le stock et confirme ou annule la
  commande.
- `stock.updated` : publié par le consommateur de commandes après ajustement du
  stock. Le message JSON contient `productId`, `sku`, `quantityChanged`,
  `reason` et `occurredAt`. Le producteur représente l'instant en `Instant`,
  sérialisé en chaîne ISO-8601 ; `notification-service` possède son propre DTO
  avec `occurredAt` de type `String`.

Le consommateur `notification-service` utilise le groupe
`notification-service`. La configuration du consommateur principal spécifie
`retail-group` et active les en-têtes de type JSON ; celle du service de
notification désactive ces en-têtes et fixe explicitement son DTO cible.

## Configuration et exécution locale

- `src/main/resources/application.yml` configure le port 8080, MongoDB et Kafka.
  Les valeurs par défaut locales sont `mongodb://localhost:27017/retail` et
  `localhost:9092`, surchargeables par `MONGODB_URI` et
  `KAFKA_BOOTSTRAP_SERVERS`.
- `application-prod.yml` attend `MONGODB_URI` et
  `SPRING_KAFKA_BOOTSTRAP_SERVERS`.
- `config-server` tourne sur le port 8888 et utilise le profil `native` pour
  servir les fichiers embarqués dans `config-repo/`.
- `notification-service` tourne sur le port 8081 et importe le Config Server de
  façon optionnelle (`localhost:8888`).
- Aucun profil Spring `local` distinct n'a été trouvé.
- `docker-compose.yml` démarre MongoDB 7 et Kafka avec Zookeeper via les images
  Confluent 7.6.0. Il ne contient pas PostgreSQL ; Kafka n'est donc pas configuré
  selon le futur objectif KRaft avec l'image Apache Kafka.
- Le `Dockerfile` ne construit que l'application principale avec Maven et
  l'exécute sur Eclipse Temurin 21.

## CI et tests

Aucun workflow GitHub Actions n'a été trouvé sous `.github/workflows/`.
Le dépôt contient un seul test, `RetailApplicationTests.contextLoads()`, dans
l'application principale. Il démarre le contexte Spring en se connectant à
MongoDB et Kafka sur `localhost` (URI `retail-test`) ; il n'installe pas de
conteneurs de test. Aucun test n'a été trouvé dans les deux autres applications.
Les tests n'ont pas été exécutés pendant cet audit.

## Secrets et écarts par rapport au contexte de référence

La lecture des fichiers de code, de configuration et de documentation n'a pas
révélé de clé API, mot de passe ou URI MongoDB avec identifiants. Le README
contient cependant des commandes de déploiement Cloud Run et un identifiant de
projet GCP (`retail-platform-496417`) : ce dernier est une référence de projet,
pas un secret. L'historique Git n'a pas été analysé pour rechercher d'anciens
secrets ; cette vérification reste à faire lors de l'étape dédiée.

Écarts et confirmations par rapport à la section 3 de `AGENTS.md` :

- Les trois services et leurs rôles principaux correspondent au schéma de
  référence ; les ports 8080, 8888 et 8081 sont configurés.
- Java 21 et Spring Boot 3.5.14 sont déclarés dans les POM.
- Le consommateur Kafka conserve son DTO indépendant et lit `occurredAt` comme
  une chaîne, conformément au choix de conception à préserver.
- Contrairement à l'hypothèse « aucun test », un test de contexte existe déjà,
  mais il n'est pas autonome et requiert les services locaux.
- L'existence d'une CI GitHub Actions n'est pas confirmée : aucun workflow n'a
  été trouvé.
- Le Compose actuel utilise Zookeeper et des images Confluent ; il ne comprend
  ni PostgreSQL/pgvector ni un mode Kafka KRaft prévu par le plan.
- Le README décrit encore Confluent Cloud et Cloud Run, alors que le contexte
  actuel impose une exécution locale gratuite. L'étape 7 prévoit sa mise à jour.
- La recherche de secrets dans l'historique reste non effectuée.
