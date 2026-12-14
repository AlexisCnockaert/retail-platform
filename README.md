# retail-platform

Spring Boot e-commerce backend with MongoDB and Kafka. The project contains the
main service and two additional applications that introduce a minimal
microservices architecture.

## Stack

- Java 21, Spring Boot 3.5.14
- MongoDB 8.0.40 (local Docker)
- Apache Kafka 4.4.0 in KRaft mode (local Docker)
- PostgreSQL 18 with pgvector 1.0.0 (local Docker)
- Spring Cloud Config
- Docker Compose

## Architecture

```text
retail-platform       : API, orders and stock       : 8080
config-server         : centralized configuration  : 8888
notification-service  : Kafka consumer              : 8081
enrichment-service    : Ollama catalog enrichment  : 8082
```

Main flow:

```text
POST /orders
            -> order.placed
            -> retail-platform decrements stock
            -> stock.updated
            -> notification-service logs a notification

POST /products or PUT /products/{id}
            -> product.created or product.updated
            -> enrichment-service validates a structured Ollama result
            -> GET /api/v1/enriched/{productId}
```

The main service keeps all existing business logic. The `notification-service`
is independent and only listens to `stock.updated`.

## Local setup

Requirements: Java 21, Maven, and Docker Desktop.

### 1. Dependencies

```powershell
docker compose up -d
docker compose ps
```

Kafka runs without authentication on `localhost:9092`, MongoDB on
`localhost:27018` (database `retail`), and PostgreSQL on `localhost:5432`.
The PostgreSQL database is initialized with the `vector` extension. Its
passwordless `trust` authentication is restricted to this local development
setup; the published port is bound to loopback only.

### 2. Applications

Open three terminals. Activate the `local` profile in each one:

Terminal 1:

```powershell
cd config-server
$env:SPRING_PROFILES_ACTIVE="local"
mvn spring-boot:run
```

Terminal 2:

```powershell
$env:SPRING_PROFILES_ACTIVE="local"
mvn spring-boot:run
```

Terminal 3:

```powershell
cd notification-service
$env:SPRING_PROFILES_ACTIVE="local"
mvn spring-boot:run
```

Start the Config Server first. The `local` profile keeps its native,
classpath-based repository and supplies local container addresses to both
clients. The clients still use `optional:configserver` and retain their local
configuration as a fallback.

| Application | URL |
|---|---|
| API | http://localhost:8080 |
| Swagger | http://localhost:8080/swagger-ui.html |
| Config Server | http://localhost:8888 |
| Notification service | http://localhost:8081 |

### 3. Run the tests

From the project root, run the main service tests:

```powershell
mvn verify
```

## Catalog Enrichment service

The `enrichment-service` consumes `product.created` and `product.updated` Kafka
events. It generates structured catalog fields with Ollama and keeps validated
records in memory before exposing them at
`GET /api/v1/enriched/{productId}`.

Requirements for real LLM enrichment:

- Ollama installed and running on `http://localhost:11434`
- A local chat model, for example `llama3.2:3b`

PowerShell:

```powershell
ollama pull llama3.2:3b
ollama serve
```

Start the enrichment service:

```powershell
cd enrichment-service
$env:OLLAMA_CHAT_MODEL="llama3.2:3b"
mvn spring-boot:run
```

It listens on `http://localhost:8082`.

### Similarity search and MCP

The enrichment service stores validated catalog documents in PostgreSQL
through the PGvector `vector_store` table. The embedding model is configured
separately from the Ollama chat model:

```yaml
spring.ai.ollama.embedding.model: nomic-embed-text
spring.ai.vectorstore.pgvector.dimensions: 768
```

Before the first real embedding call, pull both local models:

```powershell
ollama pull llama3.2:3b
ollama pull nomic-embed-text
```

The MCP WebMVC server exposes three tools:

- `search_similar_products`
- `get_product_enrichment`
- `launch_product_enrichment`

Verify PGvector directly:

```powershell
docker exec retail-postgres psql -U retail -d retail -c "\dx"
docker exec retail-postgres psql -U retail -d retail -c "\d vector_store"
```

Verify the enrichment HTTP route:

```powershell
curl.exe -i http://localhost:8082/api/v1/enriched/missing
```

## Evaluation and human review

Run the local 24-case Ollama comparison:

```powershell
cd evaluation
py -3 -m pip install -r requirements.txt
py -3 run_evaluation.py llama3.2:3b qwen2.5:3b
```

Run the deterministic evaluation tests:

```powershell
cd ..
py -3 -m pytest evaluation/test_evaluation.py -q
```

The current local measured result is recorded in
`evaluation/results.json`. It is a real result from Ollama on this machine,
not an idealized score.

Human relecture endpoints:

```text
GET  /api/v1/enriched/{productId}/review
PUT  /api/v1/enriched/{productId}/review
```

Example approval:

```json
{
  "status": "APPROVED",
  "reviewer": "Alexis",
  "comment": "Description and category validated"
}
```

Only approved enriched catalog entries are returned by
`GET /api/v1/enriched/{productId}`.

Observability endpoints:

```text
GET /actuator/health
GET /actuator/metrics
GET /actuator/prometheus
```

Run the notification-service tests separately:

```powershell
cd notification-service
mvn verify
```

Run the Config Server build and tests separately:

```powershell
cd config-server
mvn verify
```

Run the Catalog Enrichment tests separately:

```powershell
cd enrichment-service
mvn verify
```

The main service test suite uses Docker/Testcontainers for MongoDB and Kafka.
Docker Desktop must be running before invoking the integration tests.

## Test the Kafka flow

Initialize stock:

```powershell
curl.exe -X POST http://localhost:8080/api/v1/stock `
      -H "Content-Type: application/json" `
      -d '{"productId":"prod-001","sku":"SKU-001","quantity":10}'
```

Then create an order:

```powershell
curl.exe -X POST http://localhost:8080/api/v1/orders `
      -H "Content-Type: application/json" `
      -d '{"customerId":"customer-001","items":[{"productId":"prod-001","sku":"SKU-001","quantity":2,"unitPrice":19.99}]}'
```

Stock decreases from `10` to `8`. The notification service terminal displays:

```text
Stock updated for product prod-001, sending notification...
```

## Configuration and event

The Config Server serves these files:

- `config-server/src/main/resources/config-repo/retail-platform.yml`
- `config-server/src/main/resources/config-repo/notification-service.yml`
- `config-server/src/main/resources/config-repo/retail-platform-local.yml`
- `config-server/src/main/resources/config-repo/notification-service-local.yml`

The `stock.updated` event contains:

```json
{
      "productId": "prod-001",
      "sku": "SKU-001",
      "quantityChanged": 2,
      "reason": "ORDER",
      "occurredAt": "2026-09-09T17:20:29.000Z"
}
```

The consumer uses its own DTO and reads `occurredAt` as an ISO-8601 string. It
does not depend on the producer's Java class.

`.env.example` lists the local values as a reference. Spring Boot does not load
`.env` automatically when started with Maven; export the variables in the
current shell to override the local values:

```powershell
$env:KAFKA_BOOTSTRAP_SERVERS="localhost:9092"
$env:MONGODB_URI="mongodb://localhost:27018/retail"
```

## Main endpoints

| Domain | Methods |
|---|---|
| Products | `GET/POST/PUT/DELETE /api/v1/products` |
| Stock | `GET/POST /api/v1/stock`, `PATCH /api/v1/stock/{productId}/adjust` |
| Orders | `GET/POST /api/v1/orders` |

## Troubleshooting

If `notification-service` repeatedly logs an `InvalidDefinitionException` for
`java.time.Instant`, stop and restart it with the latest code:

```powershell
cd notification-service
mvn spring-boot:run
```

Kafka was retrying the same message because its value could not be deserialized.

To stop the environment:

```powershell
docker compose down
```

## Legacy deployment commands

```bash
gcloud builds submit --tag gcr.io/retail-platform-496417/retail-platform
gcloud run deploy retail-platform --image gcr.io/retail-platform-496417/retail-platform --platform managed --region europe-west1 --allow-unauthenticated
```