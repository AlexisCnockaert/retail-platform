# retail-platform

Local Java portfolio project for a retail catalogue. It runs without paid cloud
services: Docker supplies MongoDB, Kafka and PostgreSQL/pgvector, while Ollama
supplies the chat and embedding models.

## Architecture

| Module | Port | Responsibility |
|---|---:|---|
| retail-platform | 8080 | Products, stock and orders |
| config-server | 8888 | Local native configuration |
| notification-service | 8081 | Kafka notification consumer |
| enrichment-service | 8082 | Ollama enrichment, PGvector search and MCP tools |

Main flows:

```text
Product create/update
  -> Kafka product.created/product.updated
  -> Ollama structured enrichment
  -> human approval
  -> PGvector catalog document

Order
  -> Kafka order.placed
  -> stock decrease
  -> Kafka stock.updated
  -> notification-service
```

The four Java applications have independent DTOs. In particular,
`notification-service` reads `occurredAt` as a string, not as a producer
`Instant`.

## Stack

- Java 21
- Spring Boot 3.5.14 for the existing services
- Spring Boot 4.1.3 and Spring AI 2.0.3 for enrichment
- MongoDB 8.0.40
- Apache Kafka 4.4.0 in KRaft mode
- PostgreSQL/pgvector
- Ollama with `llama3.2:3b` and `nomic-embed-text`
- JUnit 5, Mockito, Testcontainers and pytest

## Start locally

Requirements: Docker Desktop, Java 21 and Maven.

Start infrastructure:

```powershell
docker compose up -d
docker compose ps
```

Start the applications, one terminal for each:

```powershell
cd config-server
$env:SPRING_PROFILES_ACTIVE="local"
mvn spring-boot:run
```

```powershell
$env:SPRING_PROFILES_ACTIVE="local"
cd ..
mvn spring-boot:run
```

```powershell
cd notification-service
$env:SPRING_PROFILES_ACTIVE="local"
mvn spring-boot:run
```

```powershell
cd enrichment-service
mvn spring-boot:run
```

Ollama must be running with the required models:

```powershell
ollama serve
ollama pull llama3.2:3b
ollama pull qwen2.5:3b
ollama pull nomic-embed-text
```

## Main demo

Create a product:

```powershell
$body = @{
  name = "Chaise bleue test"
  sku = "CHAIR-BLUE-DEMO"
  category = "Mobilier"
  price = 49.90
  description = "Chaise plastique bleue pour cuisine"
} | ConvertTo-Json

$product = Invoke-RestMethod `
  -Uri "http://localhost:8080/api/v1/products" `
  -Method Post `
  -ContentType "application/json" `
  -Body $body
```

Check and approve the generated catalogue entry:

```powershell
$id = $product.id

Invoke-RestMethod "http://localhost:8082/api/v1/enriched/$id/review"

$review = @{
  status = "APPROVED"
  reviewer = "Alexis"
  comment = "Description and category validated"
} | ConvertTo-Json

Invoke-RestMethod `
  -Uri "http://localhost:8082/api/v1/enriched/$id/review" `
  -Method Put `
  -ContentType "application/json" `
  -Body $review

Invoke-RestMethod "http://localhost:8082/api/v1/enriched/$id"
```

Before approval, the publication endpoint returns `404`. After approval, it
returns the enriched catalog entry.

## What enrichment does

The enrichment service consumes product events and calls Ollama for structured
JSON fields: title, description, category, tags and audience.

The result is validated:

- product ID and SKU must not change;
- text fields must have an allowed length;
- tags must be a non-empty list;
- invalid output is retried at most three times.

Validated enriched text is converted to an embedding with
`nomic-embed-text`, stored in PostgreSQL/pgvector and exposed to MCP.

MCP tools:

- `search_similar_products`
- `get_product_enrichment`
- `launch_product_enrichment`

An external MCP client can therefore search or read catalogue products through
Spring, while Ollama supplies the text generation and embeddings locally.

## Test everything

Run all Java suites:

```powershell
mvn verify

cd notification-service
mvn verify

cd ../config-server
mvn verify

cd ../enrichment-service
mvn verify
```

Run the deterministic Python evaluation tests:

```powershell
cd evaluation
py -3 -m pip install -r requirements.txt
py -3 -m pytest test_evaluation.py -q
```

Run the real 24-case Ollama comparison:

```powershell
py -3 run_evaluation.py llama3.2:3b qwen2.5:3b
```

Observe the running enrichment service:

```powershell
Invoke-RestMethod http://localhost:8082/actuator/health
Invoke-RestMethod http://localhost:8082/actuator/metrics/catalog.enrichment.success
Invoke-WebRequest http://localhost:8082/actuator/prometheus
```

Inspect pgvector:

```powershell
docker exec retail-postgres psql -U retail -d retail `
  -c "SELECT count(*) FROM vector_store;"
```

## Measured local results

| Model | Valid JSON | Identity Accuracy | Category Accuracy | P50 latency |
|---|---:|---:|---:|---:|
| llama3.2:3b | 24/24 | 100.0% | 100.0% | 2693.2 ms |
| qwen2.5:3b | 23/24 | 95.8% | 95.8% | 2784.6 ms |

The Qwen case outside the timeout was not counted as valid JSON.
The exact-tag overlap metric was not retained because reformulated tags
produced 0 exact overlaps.

Full evidence is in [runtime-validation-report.md](runtime-validation-report.md)
and raw results are in [evaluation/results.json](evaluation/results.json).

## Limitations

- Ollama runs locally and produces smaller outputs than hosted models.
- The 24-case dataset measures JSON, identity, category and latency, not full
  semantic quality.
- Enriched records currently stay in memory until restart.
- An external MCP client has not been automated end-to-end.
- No screenshots or videos are stored in the repository.
- No existing Spring Boot service was migrated to a newer major version.
