# PostalHub BPMN/DMN Orchestration - OrqueIO Example

This is a complete example demonstrating **OrqueIO BPMN engine with DMN decision tables and Kafka microservices** for orchestrating a postalhub shipment process with production, expedition, and billing services.

## Architecture

The project implements a **Saga orchestration pattern** with 4 microservices, all using **event-driven Kafka communication**:

```
┌──────────────────────────────────────────────────────────────┐
│                  orchestrator-service (8080)                  │
│            OrqueIO Orchestrator + Kafka Producer             │
└──────────────────────────────────────────────────────────────┘
                             │
                             │ Kafka Topics
           ┌─────────────────┼─────────────────┐
           │                 │                 │
┌──────────▼──────────┐ ┌───▼───────────┐ ┌──▼──────────────┐
│ production-service  │ │shipping-service│ │ billing-service │
│      (8081)         │ │    (8082)      │ │     (8083)      │
│  Kafka Consumer     │ │Kafka Consumer  │ │ Kafka Consumer  │
│                     │ │                │ │  + JPA Repo     │
└─────────────────────┘ └────────────────┘ └─────────────────┘
```

## Services

### 1. orchestrator-service (Port 8080)

**Orchestrator service** powered by OrqueIO BPM engine.

- **Technology**: Spring Boot + OrqueIO + Kafka
- **BPMN Process**: `postalhub-pricing-saga.bpmn` (simplified workflow)
- **BPMN Subprocess**: `callworker.bpmn` (reusable async Kafka pattern)
- **DMN Decision**: `pricing_decision.dmn` (pricing calculation)
- **Delegates**:
  - `${documentValidator}`: Validates PDF documents and metadata
  - `${messageProducer}`: Sends commands to workers via Kafka (used in callworker)
- **Kafka Topics**:
  - Produces to: `postalhub.production.command`, `postalhub.shipping.command`, `postalhub.billing.command`
  - Consumes from: `postalhub.production.reply`, `postalhub.shipping.reply`, `postalhub.billing.reply`
- **Message Events**:
  - `EnvoiConfirmation`: External confirmation message (Message Catch Event)

**Key Features**:
- **Simplified BPMN workflow**: 6 steps (validation → pricing → confirmation → production → **billing → shipping**)
- **DMN-based pricing**: Dynamic calculation using `pricing_decision.dmn` decision tables
- **Call Worker Pattern**: Async Kafka calls using reusable `callworker` subprocess
- **Message-driven confirmation**: Asynchronous wait for external confirmation (48h timeout)
- **OK/KO handling**: Error Boundary Events on Validation, Production, Billing, Shipping
- **Saga compensation**: Production rollback via `callworker` (COMPENSATE action) if billing fails (payment-before-shipment pattern)

### 2. production-service (Port 8081)

**Worker service** responsible for PDF validation and BAT generation.

- **Technology**: Spring Boot + Kafka
- **Kafka Topics**:
  - Consumes: `postalhub.production.command`
  - Produces: `postalhub.production.reply`

**Business Logic** (`ProductionService`):
- Validates PDF documents
- Generates BAT (Bon À Tirer) identifier
- Supports COMPENSATE action for saga rollback
- Simulates validation failures for demo

### 3. shipping-service (Port 8082)

**Worker service** responsible for mail dispatch routing.

- **Technology**: Spring Boot + Kafka
- **Kafka Topics**:
  - Consumes: `postalhub.shipping.command`
  - Produces: `postalhub.shipping.reply`

**Business Logic** (`ShippingService`):
- Routes based on `shippingMode`: LRE, RECOMMANDE, STANDARD
- Generates tracking numbers
- Simulates LRE API calls (AR24)
- Supports COMPENSATE action for saga rollback

### 4. billing-service (Port 8083)

**Worker service** for managing invoices via event-driven architecture.

- **Technology**: Spring Boot + Kafka + JPA + H2
- **Kafka Topics**:
  - Consumes: `postalhub.billing.command`
  - Produces: `postalhub.billing.reply`
- **Entity**: `Invoice` (id, reference, clientId, amount, createdAt, status, shipmentId)
- **Repository**: `InvoiceRepository` with custom queries

**Business Logic** (`BillingService`):
- Creates invoices based on DMN pricing decisions
- Supports COMPENSATE action (cancels invoices on saga rollback)
- Persists invoices to H2 database
- Status management: PENDING, SENT, PAID, CANCELLED

**Architecture**:
- **Commands** (Write): Event-driven via Kafka
  - Topic: `postalhub.billing.command`
  - Actions: EXECUTE (create invoice), COMPENSATE (cancel invoice)
  - Initiated via: `POST /api/postal-sendings/start` (saga orchestrator)
- **Data Access**: Via database queries (PostgreSQL) or OrqueIO process variables

## Prerequisites

- **Java 21+**
- **Maven 3.8+**
- **Docker & Docker Compose** (for Kafka + PostgreSQL)

## Quick Start

### 1. Start Infrastructure (Kafka + PostgreSQL)

```bash
docker-compose up -d
```

This starts:
- **Zookeeper** (port 2181)
- **Kafka** (port 9092)
- **AKHQ** (http://localhost:8090) - Kafka message visualization
- **PostgreSQL** (port 5432)
  - Database: `postalhub_billing` (for billing-service)
  - Database: `postalhub_saga` (for saga-service/OrqueIO)
  - Username: `postalhub`
  - Password: `postalhub123`
- **pgAdmin** (http://localhost:5050)
  - Email: `admin@postalhub.com`
  - Password: `admin123`

**Wait for PostgreSQL to be ready:**
```bash
# Check PostgreSQL health
docker logs postalhub-postgres

# You should see: "database system is ready to accept connections"
```

**📊 Visualiser les messages Kafka avec AKHQ:**

AKHQ est accessible sur http://localhost:8090 et permet de visualiser en temps réel tous les messages Kafka échangés entre les microservices.

> ℹ️ **Note:** AKHQ est configuré sans authentification pour le développement local (accessible uniquement sur localhost). Voir [AKHQ-GUIDE.md](AKHQ-GUIDE.md) pour sécuriser en production.

👉 **Guide complet**: Voir [AKHQ-GUIDE.md](AKHQ-GUIDE.md) pour:
- Visualiser les messages Kafka entre microservices
- Suivre le flux des commandes (production, billing, shipping)
- Rechercher et analyser les messages
- Voir les consumer groups et le lag

### 2. Build All Services

```bash
mvn clean install
```

### 3. Start Services (in separate terminals)

```bash
# Terminal 1: Saga Orchestrator
cd orchestrator-service
mvn spring-boot:run

# Terminal 2: Production Service
cd production-service
mvn spring-boot:run

# Terminal 3: Shipping Service
cd shipping-service
mvn spring-boot:run

# Terminal 4: Billing Service
cd billing-service
mvn spring-boot:run
```

### 4. Initiate a Shipment Saga

```bash
curl -X POST http://localhost:8080/api/postal-sendings/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-001",
    "documentPath": "/docs/document.pdf",
    "pageCount": 5,
    "duplexPrinting": true,
    "paperWeight": "80g",
    "color": "N&B",
    "paperFormat": "A4",
    "shippingMode": "Standard J+3",
    "destination": "France",
    "clientMonthlyVolume": 1000
  }'
```

Response:
```json
{
  "shipmentId": "SHIP-A1B2C3D4",
  "processInstanceId": "12345678-90ab-cdef-1234-567890abcdef",
  "status": "STARTED"
}
```

### 5. Simulate Client Confirmation via Postman

After the pricing calculation, the process waits for external confirmation via Message Event.
Send the confirmation to unblock the process:

```bash
curl -X POST http://localhost:8080/api/postal-sendings/confirm \
  -H "Content-Type: application/json" \
  -d '{
    "shipmentId": "SHIP-A1B2C3D4",
    "processInstanceId": "12345678-90ab-cdef-1234-567890abcdef",
    "confirmedBy": "client@example.com"
  }'
```

Response:
```json
{
  "shipmentId": "SHIP-A1B2C3D4",
  "processInstanceId": "12345678-90ab-cdef-1234-567890abcdef",
  "status": "CONFIRMED",
  "message": "Confirmation sent successfully"
}
```

**Note**: If no confirmation is received within 48 hours, the process will timeout and end with "Confirmation Expired".

## Access Points

| Service                | URL                                      | Purpose | Credentials |
|------------------------|------------------------------------------|---------|-------------|
| Saga Orchestrator API  | http://localhost:8080/api/postal-sendings      | **Main Entry Point** (Commands) | - |
| OrqueIO Cockpit        | http://localhost:8080/camunda            | BPMN Monitoring | - |
| OrqueIO REST API       | http://localhost:8080/engine-rest        | Engine API | - |
| **PostgreSQL**         | **localhost:5432**                       | **Database** | postalhub / postalhub123 |
| **pgAdmin**            | **http://localhost:5050**                | **Database Admin UI** | admin@postalhub.com / admin123 |
| **AKHQ**               | **http://localhost:8090**                | **Kafka Message Visualization** | None (dev mode) |

### 🎯 API Usage

**For Commands (Write Operations):**
- ✅ Use `http://localhost:8080/api/postal-sendings/*` (Saga Orchestrator)
- Example: `POST /api/postal-sendings/start` → Creates shipment + triggers saga

**For Data Access (Read Operations):**
- Query PostgreSQL database directly via pgAdmin or psql
- Access process variables via OrqueIO Cockpit or REST API

### 🗄️ Database Management with pgAdmin

**Access pgAdmin:**
1. Open http://localhost:5050
2. Login with `admin@postalhub.com` / `admin123`
3. Click "Add New Server"
4. **General Tab:**
   - Name: `postalhub PostgreSQL`
5. **Connection Tab:**
   - Host: `postgres` (Docker network name)
   - Port: `5432`
   - Maintenance database: `postalhub_billing`
   - Username: `postalhub`
   - Password: `postalhub123`
6. Click **Save**

**View Invoices:**
1. Navigate to: `Servers → postalhub PostgreSQL → Databases → postalhub_billing → Schemas → public → Tables → invoices`
2. Right-click → `View/Edit Data → All Rows`

**View OrqueIO Data:**
1. Navigate to: `Servers → postalhub PostgreSQL → Databases → postalhub_saga → Schemas → public → Tables`
2. Tables: `act_*` (Camunda/OrqueIO process data)

**Direct PostgreSQL Connection (CLI):**
```bash
# Using psql
docker exec -it postalhub-postgres psql -U postalhub -d postalhub_billing

# View invoices
SELECT * FROM invoices ORDER BY created_at DESC;

# Switch database
\c postalhub_saga

# View process instances
SELECT * FROM act_ru_execution;
```

**OrqueIO Credentials**: `admin` / `admin`

## Kafka Topics

| Topic                         | Producer           | Consumer              |
|-------------------------------|--------------------|-----------------------|
| `postalhub.production.command`  | saga-service       | production-service    |
| `postalhub.production.reply`    | production-service | saga-service          |
| `postalhub.shipping.command`    | saga-service       | shipping-service      |
| `postalhub.shipping.reply`      | shipping-service   | saga-service          |
| `postalhub.billing.command`     | saga-service       | billing-service       |
| `postalhub.billing.reply`       | billing-service    | saga-service          |

## BPMN Process Flow (Simplified)

```
Start (Simuler Envoi)
  │
  ├─→ [Service Task] Valider le Document
  │        │
  │        ├─ [Error KO] → End (Validation Échouée)
  │        │
  ├─→ [Business Rule Task - DMN] Calcul de Pricing (pricing_decision.dmn)
  │
  ├─→ [Message Intermediate Catch Event] Attendre Confirmation
  │        │
  │        ├─ [Timer 48h] → End (Confirmation Expirée)
  │        │
  ├─→ [Call Activity → callworker] Produire (Kafka Async)
  │        │
  │        ├─ [Error KO] → End (Production Échouée)
  │        │
  ├─→ [Call Activity → callworker] Facturer (Kafka Async)
  │        │
  │        ├─ [Error KO] → End (Facturation Échouée)
  │        │
  ├─→ [Call Activity → callworker] Expédier (Kafka Async)
  │        │
  │        ├─ [Error KO] → End (Expédition Échouée)
  │
  └─→ End (Envoi Terminé avec Succès)
```

**Key Features:**
- ✅ **Fully automated workflow**: No manual User Tasks
- ✅ **DMN-driven pricing**: Uses `pricing_decision.dmn` for dynamic pricing calculation
- ✅ **Asynchronous confirmation**: Wait for external confirmation via Message Event
- ✅ **Uniform Kafka architecture**: ALL workers (production, shipping, billing) use event-driven communication
- ✅ **Call Worker Pattern**: Async Kafka calls using reusable `callworker` subprocess for all services
- ✅ **OK/KO handling**: Error Boundary Events on each critical step
- ✅ **Payment-before-shipment pattern**: Production → Billing → Shipping order ensures payment is validated before shipment

## Client Confirmation Pattern (Message Event)

The process implements an **asynchronous client confirmation** step using BPMN Message Intermediate Catch Event:

**How it works:**
1. After pricing calculation (DMN), the process waits for external confirmation
2. **Message Event** `Event_WaitConfirmation` blocks execution until message `EnvoiConfirmation` is received
3. **Postman/API simulation**: Client sends confirmation via REST endpoint `/api/dispatch/confirm`
4. **Message Correlation**: RuntimeService correlates the message to the correct process instance
5. **Timer Boundary**: 48-hour timeout triggers automatic expiration if no confirmation received

**Endpoints for simulation:**
- `POST /api/postal-sendings/start` - Initiates the saga (returns `processInstanceId`)
- `POST /api/postal-sendings/confirm` - Simulates client confirmation (requires `processInstanceId`)

**Use case**: This pattern simulates a real-world scenario where pricing is calculated, presented to the client, and the process waits for client approval before proceeding to production.

## Event-Driven Architecture

This project implements **Event-Driven Microservices** with Kafka:

### Command Flow

```
Client
  ↓
POST /api/postal-sendings/start
  ↓
Saga Service (Orchestrator)
  ↓
Kafka Topics: postalhub.*.command
  ↓
Workers (production, shipping, billing)
  ↓ persist data
Database
```

**Characteristics:**
- ✅ Asynchronous
- ✅ Event-driven
- ✅ Saga orchestration
- ✅ Compensation support

### Data Access

All worker services communicate exclusively via Kafka. There are no REST APIs on worker services.
- Commands: Event-driven via Kafka topics
- Data Access: Direct database queries via pgAdmin or OrqueIO process variables

## Call Worker Pattern (Async Kafka)

The `callworker` subprocess is a **reusable BPMN pattern** for asynchronous Kafka communication:

**How it works:**
1. **CallActivity** invokes `callworker` subprocess with parameters:
   - `commandTopic`: Kafka topic name (e.g., `postalhub.production.command`)
   - `workerAction`: Action to execute (`EXECUTE`, `COMPENSATE`)
2. **callworker** sends command to Kafka via `MessageProducer` delegate
3. **Worker service** (production-service) consumes command, processes, and replies
4. **callworker** receives reply via Kafka consumer with message correlation
5. **OK**: Process continues | **KO**: Error Boundary throws `CALL_KO` exception

**Advantages:**
- 📦 **Reusable**: Same subprocess for all async worker calls
- 🔄 **Asynchronous**: Non-blocking communication pattern
- 🎯 **Correlation**: Message correlation ensures correct reply routing
- ⚡ **Scalable**: Kafka handles load balancing and resilience

## Project Structure

```
postalhub-bpmn-dmn-orchestration/
├── pom.xml                          # Parent POM
├── docker-compose.yml               # Kafka infrastructure
├── README.md                        # This file
├── .gitignore
│
├── orchestrator-service/            # Orchestrator
│   ├── src/main/
│   │   ├── java/.../saga/
│   │   │   ├── postalhubSagaApplication.java
│   │   │   ├── config/
│   │   │   │   ├── KafkaConfig.java
│   │   │   │   └── KafkaTopics.java
│   │   │   ├── delegate/
│   │   │   │   ├── MessageProducerDelegate.java
│   │   │   │   └── DocumentValidatorDelegate.java
│   │   │   ├── kafka/
│   │   │   │   └── WorkerResponseConsumer.java
│   │   │   ├── model/
│   │   │   │   ├── WorkerMessage.java
│   │   │   │   └── WorkerResponse.java
│   │   │   └── rest/
│   │   │       └── DispatchController.java
│   │   └── resources/
│   │       ├── application.yml
│   │       └── processes/
│   │           ├── postalhub-pricing-saga.bpmn
│   │           └── callworker.bpmn
│   └── pom.xml
│
├── production-service/              # PDF validation & BAT
│   ├── src/main/
│   │   ├── java/.../production/
│   │   │   ├── ProductionServiceApplication.java
│   │   │   ├── config/
│   │   │   │   └── KafkaConfig.java
│   │   │   ├── kafka/
│   │   │   │   └── ProductionConsumer.java
│   │   │   ├── model/
│   │   │   │   ├── WorkerMessage.java
│   │   │   │   ├── WorkerResponse.java
│   │   │   │   └── ProductionPayload.java
│   │   │   └── service/
│   │   │       └── ProductionService.java
│   │   └── resources/
│   │       └── application.yml
│   └── pom.xml
│
├── shipping-service/                # Mail routing & dispatch
│   ├── src/main/
│   │   ├── java/.../shipping/
│   │   │   ├── ShippingServiceApplication.java
│   │   │   ├── config/
│   │   │   │   └── KafkaConfig.java
│   │   │   ├── kafka/
│   │   │   │   └── ShippingConsumer.java
│   │   │   ├── model/
│   │   │   │   ├── WorkerMessage.java
│   │   │   │   ├── WorkerResponse.java
│   │   │   │   └── ShippingPayload.java
│   │   │   └── service/
│   │   │       └── ShippingService.java
│   │   └── resources/
│   │       └── application.yml
│   └── pom.xml
│
└── billing-service/                 # Invoice management (Event-driven)
    ├── src/main/
    │   ├── java/.../billing/
    │   │   ├── BillingServiceApplication.java
    │   │   ├── config/
    │   │   │   └── KafkaConfig.java
    │   │   ├── kafka/
    │   │   │   └── BillingConsumer.java        # Commands (Kafka)
    │   │   ├── model/
    │   │   │   ├── WorkerMessage.java
    │   │   │   ├── WorkerResponse.java
    │   │   │   └── BillingPayload.java
    │   │   ├── domain/
    │   │   │   └── Invoice.java
    │   │   ├── repository/
    │   │   │   └── InvoiceRepository.java
    │   │   └── service/
    │   │       └── BillingService.java
    │   └── resources/
    │       └── application.yml
    └── pom.xml
```

## Clean Code Principles

This project follows professional software engineering practices:

1. **Domain-Driven Design (DDD)**:
   - Clear separation of concerns (domain, service, infrastructure)
   - Business-oriented naming (`Facture`, `ExpeditionService`)
   - Domain exceptions (`DocumentValidationException`)

2. **SOLID Principles**:
   - Single Responsibility: Each service has one clear purpose
   - Dependency Injection via constructor injection
   - Interface segregation with JPA repositories

3. **Clean Architecture**:
   - Layered structure: REST → Service → Domain/Repository
   - Configuration externalized to `application.yml`
   - DTOs for API contracts (Records)

4. **Code Quality**:
   - Lombok for boilerplate reduction
   - SLF4J for structured logging
   - Meaningful method and variable names
   - Comprehensive JavaDoc comments

5. **Error Handling**:
   - Domain-specific exceptions
   - Graceful failure handling
   - Saga compensation on errors

## Execution Modes

The `executionMode` field allows you to simulate failure scenarios for testing without actually modifying service code:

| executionMode | Behavior | Compensation |
|---|---|---|
| (omitted or "SUCCESSFUL") | All workers succeed normally | N/A |
| `"PRODUCTION_FAILED"` | Production worker returns failure | None (document never processed) |
| `"BILLING_FAILED"` | Billing worker returns failure | None (invoice creation failed, no compensation) |
| `"SHIPPING_FAILED"` | Shipping worker returns failure | None (payment already captured) |

**Why this design?**
- ✅ Clean testing without mocking
- ✅ Tests real BPMN error paths and compensation
- ✅ No database state changes needed
- ✅ Works with actual Kafka message flow

## Testing Scenarios

⚠️ **For comprehensive testing instructions**, see [TEST_GUIDE.md](./TEST_GUIDE.md) which includes:
- Step-by-step setup and service startup
- Happy path end-to-end test with Postman
- Pricing data verification (DMN extraction)
- Compensation flow testing (failure scenarios with executionMode)
- Database verification via pgAdmin
- Kafka message verification via AKHQ (see [AKHQ-GUIDE.md](AKHQ-GUIDE.md))
- Detailed troubleshooting guide

### Quick Happy Path

**Step 1: Start shipment**
```bash
curl -X POST http://localhost:8080/api/postal-sendings/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-001",
    "documentPath": "/docs/valid.pdf",
    "pageCount": 8,
    "duplexPrinting": true,
    "paperWeight": "80g",
    "color": "N&B",
    "paperFormat": "A4",
    "shippingMode": "Standard J+3",
    "destination": "France",
    "clientMonthlyVolume": 2000
  }'
```

**Step 2: Confirm shipment** (copy processInstanceId from step 1 response)
```bash
curl -X POST http://localhost:8080/api/postal-sendings/confirm \
  -H "Content-Type: application/json" \
  -d '{
    "shipmentId": "SHIP-XXXXXXXX",
    "processInstanceId": "PROCESS-ID-FROM-STEP-1",
    "confirmedBy": "client@example.com"
  }'
```

Expected: All steps succeed, invoice created.

### Production Failure (Test Scenario)

```bash
curl -X POST http://localhost:8080/api/postal-sendings/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-002",
    "documentPath": "/docs/valid.pdf",
    "nbPages": 3,
    "rectoverso": false,
    "grammage": "90g",
    "color": "N&B",
    "paperFormat": "A4",
    "shippingMode": "Standard J+3",
    "destination": "France",
    "clientMonthlyVolume": 500,
    "executionMode": "PRODUCTION_FAILED"
  }'
```

Then confirm the shipment with the processInstanceId. Expected: Production fails, saga ends with "Production Failed" (no compensation needed, document not yet processed).

### Billing Failure (Test Scenario)

```bash
curl -X POST http://localhost:8080/api/postal-sendings/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-003",
    "documentPath": "/docs/valid.pdf",
    "nbPages": 5,
    "duplexPrinting": true,
    "paperWeight": "80g",
    "color": "N&B",
    "paperFormat": "A4",
    "shippingMode": "Standard J+3",
    "destination": "France",
    "clientMonthlyVolume": 1000,
    "executionMode": "BILLING_FAILED"
  }'
```

Then confirm the shipment. Expected: Production succeeds, billing fails, saga ends with "Billing Failed". Document not shipped (invoice creation failed).

### Shipping Failure (Test Scenario)

```bash
curl -X POST http://localhost:8080/api/postal-sendings/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-004",
    "documentPath": "/docs/valid.pdf",
    "nbPages": 8,
    "duplexPrinting": true,
    "paperWeight": "80g",
    "color": "N&B",
    "paperFormat": "A4",
    "shippingMode": "Standard J+3",
    "destination": "France",
    "clientMonthlyVolume": 2000,
    "executionMode": "SHIPPING_FAILED"
  }'
```

Then confirm the shipment. Expected: Production and billing succeed, shipping fails. Invoice already created (payment already captured).

### Confirmation Timeout

```bash
# Start a shipment but DO NOT send confirmation
curl -X POST http://localhost:8080/api/postal-sendings/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-005",
    "documentPath": "/docs/valid.pdf",
    "pageCount": 12,
    "duplexPrinting": true,
    "paperWeight": "120g",
    "color": "N&B",
    "paperFormat": "A3",
    "shippingMode": "Express J+1",
    "destination": "Europe",
    "clientMonthlyVolume": 10000
  }'
```

Expected: After 48 hours without confirmation, process ends with "Confirmation Expired".

## Technologies Used

- **Spring Boot 4.0.3**: Application framework
- **OrqueIO 2.0.3**: BPMN orchestration engine
- **Apache Kafka**: Event streaming platform
- **Spring Data JPA**: Data persistence
- **PostgreSQL 16**: Production-grade relational database
- **pgAdmin 4**: Database administration UI
- **Lombok**: Reduce boilerplate code
- **Jackson**: JSON processing
- **SLF4J**: Logging facade
- **Maven**: Build tool
- **Docker & Docker Compose**: Infrastructure orchestration

## Troubleshooting

### PostgreSQL Connection Issues

**Problem: Services can't connect to PostgreSQL**

```bash
# Check PostgreSQL status
docker ps | grep postgres

# Check PostgreSQL logs
docker logs postalhub-postgres

# Restart PostgreSQL
docker-compose restart postgres

# Wait for health check
docker inspect postalhub-postgres | grep -A 10 Health
```

**Problem: "Database does not exist"**

```bash
# Recreate databases
docker-compose down -v
docker-compose up -d postgres

# Wait 10 seconds, then check
docker exec -it postalhub-postgres psql -U postalhub -c "\l"
# You should see: postalhub_billing, postalhub_saga
```

**Problem: Permission denied errors**

```bash
# Reset volumes
docker-compose down -v
docker volume rm postalhub-bpmn-dmn-orchestration_postgres-data
docker-compose up -d
```

### Kafka Connection Issues

**Problem: Services can't connect to Kafka**

```bash
# Check Kafka status
docker logs postalhub-kafka

# Restart Kafka
docker-compose restart kafka zookeeper
```

### Clear All Data and Restart

```bash
# Stop all containers
docker-compose down -v

# Remove all volumes (WARNING: deletes all data)
docker volume prune -f

# Restart fresh
docker-compose up -d

# Wait for PostgreSQL
sleep 15

# Start services
cd orchestrator-service && mvn spring-boot:run
```

## License

This is an example project for demonstration purposes.

## References

- [OrqueIO Documentation](https://orqueio.io)
- [BPMN Specification](https://www.omg.org/spec/BPMN/2.0/)
- [Saga Pattern](https://microservices.io/patterns/data/saga.html)
- [Apache Kafka](https://kafka.apache.org/)
