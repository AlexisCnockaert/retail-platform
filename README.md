# retail-platform

Backend e-commerce Spring Boot avec MongoDB et Kafka. Le projet contient le
service principal et deux applications ajoutées pour introduire une architecture
microservices minimale.

## Stack

- Java 21, Spring Boot 3.5.14
- MongoDB local ou MongoDB Atlas
- Kafka local ou Confluent Cloud
- Spring Cloud Config
- Docker Compose, Docker et Google Cloud Run

## Architecture

```text
retail-platform : API, commandes et stock       : 8080
config-server   : configuration centralisee     : 8888
notification-service : consumer Kafka            : 8081
```

Flux principal :

```text
POST /orders
            -> order.placed
            -> retail-platform decremente le stock
            -> stock.updated
            -> notification-service logue une notification
```

Le service principal conserve toute la logique métier existante. Le
`notification-service` est indépendant et ne fait qu'écouter `stock.updated`.

## Démarrage local

Prérequis : Java 21, Maven et Docker Desktop.

### 1. Dépendances

```powershell
docker-compose up -d
```

Kafka écoute sur `localhost:9092` et MongoDB sur
`mongodb://localhost:27017/retail`.

### 2. Applications

Ouvre trois terminaux depuis la racine du projet.

Terminal 1 :

```powershell
cd config-server
mvn spring-boot:run
```

Terminal 2 :

```powershell
mvn spring-boot:run
```

Terminal 3 :

```powershell
cd notification-service
mvn spring-boot:run
```

Le Config Server doit démarrer en premier. Les deux clients chargent leur
configuration via `optional:configserver` et gardent leur configuration locale
comme fallback.

| Application | URL |
|---|---|
| API | http://localhost:8080 |
| Swagger | http://localhost:8080/swagger-ui.html |
| Config Server | http://localhost:8888 |
| Notification service | http://localhost:8081 |

## Tester le flux Kafka

Initialise un stock :

```powershell
curl.exe -X POST http://localhost:8080/api/v1/stock `
      -H "Content-Type: application/json" `
      -d '{"productId":"prod-001","sku":"SKU-001","quantity":10}'
```

Crée ensuite une commande :

```powershell
curl.exe -X POST http://localhost:8080/api/v1/orders `
      -H "Content-Type: application/json" `
      -d '{"customerId":"customer-001","items":[{"productId":"prod-001","sku":"SKU-001","quantity":2,"unitPrice":19.99}]}'
```

Le stock passe de `10` à `8`. Le terminal du service de notification affiche :

```text
Stock updated for product prod-001, sending notification...
```

## Configuration et événement

Le Config Server sert les fichiers suivants :

- `config-server/src/main/resources/config-repo/retail-platform.yml`
- `config-server/src/main/resources/config-repo/notification-service.yml`

L'événement `stock.updated` contient :

```json
{
      "productId": "prod-001",
      "sku": "SKU-001",
      "quantityChanged": 2,
      "reason": "ORDER",
      "occurredAt": "2026-09-09T17:20:29.000Z"
}
```

Le consumer utilise son propre DTO et lit `occurredAt` comme une chaîne de
caractères ISO-8601. Il ne dépend donc pas de la classe Java du producteur.

Pour remplacer les valeurs locales :

```powershell
$env:KAFKA_BOOTSTRAP_SERVERS="localhost:9092"
$env:MONGODB_URI="mongodb://localhost:27017/retail"
```

## Endpoints principaux

| Domaine | Méthodes |
|---|---|
| Products | `GET/POST/PUT/DELETE /api/v1/products` |
| Stock | `GET/POST /api/v1/stock`, `PATCH /api/v1/stock/{productId}/adjust` |
| Orders | `GET/POST /api/v1/orders` |

## Dépannage

Si `notification-service` répète une erreur `InvalidDefinitionException` sur
`java.time.Instant`, arrête puis redémarre le service avec le code à jour :

```powershell
cd notification-service
mvn spring-boot:run
```

Kafka relisait alors le même message car sa valeur ne pouvait pas être
désérialisée.

Pour arrêter l'environnement :

```powershell
docker-compose down
```

## Déploiement

```bash
gcloud builds submit --tag gcr.io/retail-platform-496417/retail-platform
gcloud run deploy retail-platform --image gcr.io/retail-platform-496417/retail-platform --platform managed --region europe-west1 --allow-unauthenticated
```