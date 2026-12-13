# retail-platform

Spring Boot e-commerce backend with MongoDB and Kafka. The project contains the
main service and two additional applications that introduce a minimal
microservices architecture.

## Stack

- Java 21, Spring Boot 3.5.14
- MongoDB local or MongoDB Atlas
- Kafka local or Confluent Cloud
- Spring Cloud Config
- Docker Compose, Docker, and Google Cloud Run

## Architecture

```text
retail-platform       : API, orders and stock       : 8080
config-server         : centralized configuration  : 8888
notification-service  : Kafka consumer              : 8081
```

Main flow:

```text
POST /orders
            -> order.placed
            -> retail-platform decrements stock
            -> stock.updated
            -> notification-service logs a notification
```

The main service keeps all existing business logic. The `notification-service`
is independent and only listens to `stock.updated`.

## Local setup

Requirements: Java 21, Maven, and Docker Desktop.

### 1. Dependencies

```powershell
docker-compose up -d
```

Kafka runs on `localhost:9092` and MongoDB runs on
`mongodb://localhost:27017/retail`.

### 2. Applications

Open three terminals from the project root.

Terminal 1:

```powershell
cd config-server
mvn spring-boot:run
```

Terminal 2:

```powershell
mvn spring-boot:run
```

Terminal 3:

```powershell
cd notification-service
mvn spring-boot:run
```

Start the Config Server first. Both clients load their configuration through
`optional:configserver` and keep their local configuration as a fallback.

| Application | URL |
|---|---|
| API | http://localhost:8080 |
| Swagger | http://localhost:8080/swagger-ui.html |
| Config Server | http://localhost:8888 |
| Notification service | http://localhost:8081 |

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
$env:MONGODB_URI="mongodb://localhost:27017/retail"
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
docker-compose down
```

## Deployment

```bash
gcloud builds submit --tag gcr.io/retail-platform-496417/retail-platform
gcloud run deploy retail-platform --image gcr.io/retail-platform-496417/retail-platform --platform managed --region europe-west1 --allow-unauthenticated
```