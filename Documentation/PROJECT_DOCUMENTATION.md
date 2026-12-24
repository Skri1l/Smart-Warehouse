# Smart Warehouse — Project Documentation

Product specification of the system as it is implemented in `develop` in December 2026. Requirements with their verification, user stories, stakeholders and risks are in [REQUIREMENTS.md](REQUIREMENTS.md). The reasons for the technical decisions are in the [architecture decision records](adr/README.md).

## 1. Project overview

**Project name:** Smart Warehouse: An Intelligent Resource Storage System  
**Type:** diploma project: responsive web UI, hosted backend, computer vision and purchase planning  
**Team size:** 2 developers  
**Planned duration:** 12 weeks

Smart Warehouse keeps the stock of small and medium-sized warehouses up to date with shelf cameras. A shelf device photographs its shelf and sends the picture to the server. The server stores the picture, answers at once and counts the goods in the background. The count becomes the new balance of the shelf, and the difference is written to the history together with a reference to the photograph.

Planning combines known orders from an Excel file with regular sales predicted from the history, takes expiration dates into account and recommends purchases with an explanation. A manager approves, changes or rejects every recommendation.

All server components are hosted by us, so a customer company only connects its shelves and opens a browser ([ADR-0011](adr/0011-hosted-server-deployment.md), [ADR-0012](adr/0012-browser-ui-javascript.md)). Several companies share one installation, and each sees only its own data ([ADR-0016](adr/0016-company-isolation-with-discriminator.md)).

---

## 2. Project goals

The goal is a system that reduces manual counting, links every camera-based stock change to a photograph and leaves the purchasing decision to a person.

- count goods on shelf photographs automatically;
- keep the current balance and a complete history of changes;
- show on which shelves a product is stored;
- predict regular demand and recommend purchases before a shortage;
- take expiration dates into account when stock is planned;
- give workers, managers and administrators a browser interface for phones, tablets and desktops;
- isolate the data of different companies;
- document the REST API for the web UI and the devices.

Measurable indicators and their current state: [REQUIREMENTS.md](REQUIREMENTS.md#goals-and-indicators).

---

## 3. Scope

### Included

1. Management of warehouses, racks, shelves, products and devices.
2. Registration of shelf cameras and reception of their photographs.
3. Background processing of photographs through Apache Kafka.
4. Counting of a configured set of products.
5. Current stock and history of stock changes.
6. Manual stock changes and corrections.
7. Search for a product and the shelves on which it is stored.
8. Known demand from an order file, forecast of regular sales, purchase recommendations.
9. Decision of the manager on every recommendation and internal purchase orders.
10. Sign-in, roles and several isolated companies.
11. Responsive web UI.
12. OpenAPI description of the REST API.
13. Hosted deployment on AWS.

### Not included

- orders and payments to real suppliers;
- financial accounting and route optimisation;
- recommendations where to place incoming goods (removed when the backlog was refined);
- a review queue that holds back uncertain counts (removed when the backlog was refined);
- several products on one shelf observed by a camera: one count cannot be divided between products, so such shelves are maintained manually;
- face recognition and evaluation of employees;
- training of new detection models;
- notifications by e-mail or messenger.

---

## 4. Actors and roles

![Context diagram](diagrams/context.svg)

| Actor | What they do | Role in the token |
|---|---|---|
| Warehouse worker | looks up products, shelves, stock and movements | `WORKER` |
| Warehouse manager | the same, plus purchase planning and decisions on recommendations | `MANAGER` |
| Administrator | the same, plus devices, users and roles of the company | `ADMIN` |
| Shelf device | sends photographs and heartbeats; signs in as a user of its company | role of that user |

Access is checked by the backend (`SecurityConfig`):

| Operations | WORKER | MANAGER | ADMIN |
|---|---|---|---|
| Sign-in, registration, API description | public | public | public |
| Warehouses, products, stock, movements, photographs, recommendations | yes | yes | yes |
| `/planning/**`: planning data and import of recommendations | no | yes | yes |
| `/company/**`, `/users/**`: members, roles, users | no | no | yes |

A person registers in an existing company and gets no role. Until the administrator of the company assigns one, every request is answered with `403`.

The physical demo shelf (dimensions, camera, lighting, wiring) is specified in [hardware/SHELF_DEVICE.md](hardware/SHELF_DEVICE.md).

---

## 5. Functional requirements

The numbers FR-01 to FR-18 are used in other documents, so they are kept. The related user stories are in [REQUIREMENTS.md](REQUIREMENTS.md#user-stories).

| ID | Requirement | State |
|---|---|---|
| FR-01 | Authenticated users and role-based access | Implemented: Keycloak, three roles |
| FR-02 | Management of warehouses, racks and shelves | Implemented |
| FR-03 | Management of products: SKU, name, description, shelf life | Implemented |
| FR-04 | One camera per shelf with a unique device key | Implemented |
| FR-05 | Upload of a photograph with its capture time | Implemented: `POST /devices/{deviceId}/images` answers `202` |
| FR-06 | Recognition | Implemented: Vision returns the number of items; the product is known from the stock record of the shelf |
| FR-07 | Update of the balance and a movement for every change | Implemented. For a photograph both are saved in one transaction. A manual correction consists of two requests: the balance (`PUT /shelf-stock/{id}`) and the movement (`POST /stock-movements`) |
| FR-08 | Manual review of uncertain results before the stock changes | Removed from the scope. Every count is applied; a wrong one is corrected afterwards |
| FR-09 | History: time, product, shelf, change, type, source, photograph | Implemented |
| FR-10 | All shelves that hold a product | Implemented |
| FR-11 | Recommendation where to place incoming goods | Removed from the scope |
| FR-12 | Known future demand by date and quantity | Implemented: order file (`.xlsx`) and `/demand-plans` |
| FR-13 | Expiration dates in planning | Implemented: expired batches are removed, the batch that expires first is used first |
| FR-14 | Forecast of regular sales and comparison with usable stock | Implemented |
| FR-15 | Purchase recommendation with quantity, dates and reason | Implemented |
| FR-16 | Manager approves, rejects or modifies a recommendation | Implemented |
| FR-17 | Dashboard: key figures, low stock, movements, recommendations | Implemented |
| FR-18 | OpenAPI description | Implemented: 122 operations |

---

## 6. Non-functional requirements

The current list, NFR01 to NFR14, with the way of verification and the state is in [REQUIREMENTS.md](REQUIREMENTS.md#non-functional-requirements). Older documents use the identifiers of the first version of this specification:

| Old identifier | Topic | Current requirements |
|---|---|---|
| NFR-01 | Performance | NFR01, NFR02 |
| NFR-02 | Reliability | NFR03 |
| NFR-03 | Security | NFR04, NFR05, NFR06 |
| NFR-04 | Auditability | NFR09 |
| NFR-05 | Scalability | partitions of the topic by shelf, NFR06 |
| NFR-06 | Maintainability | NFR12, NFR13 |
| NFR-07 | Responsive web UI | NFR10 |
| NFR-08 | Hosted operation | NFR04, NFR07, NFR08 |

---

## 7. Architecture

![Components](diagrams/components.svg)

| Component | Responsibility | Technologies |
|---|---|---|
| Backend | Owns the business data; the only component that changes stock | Java 21, Spring Boot 4.1, Spring Data JPA, Spring Security, Liquibase |
| Planning | Calculates purchases; has no database | Java 21, Spring Boot, Apache POI |
| Vision | Receives a photograph and returns a count | Python, FastAPI, Ultralytics YOLO-World, OpenCV |
| Kafka | Topic `image-events`, 3 partitions, key = shelf id | Apache Kafka 3.9 |
| Keycloak | Users, roles, companies (organizations), tokens | Keycloak 26 |
| Database | Working data of all companies | PostgreSQL 17 |
| Web UI | Browser interface | React 18, Vite |
| Shelf device | Photographs a shelf; the same code runs as an emulator | Python, Raspberry Pi 5 |

The backend is organised by business area (`product`, `shelf`, `shelfStock`, `imageEvent`, `purchaseOrder` and others). An area contains a controller, a service interface with its implementation, a repository, an entity and data transfer objects.

Deployment: [CLOUD_DEPLOYMENT.md](CLOUD_DEPLOYMENT.md).

![Deployment](diagrams/deployment.svg)

---

## 8. Domain model

![Entity-relationship diagram](diagrams/er.svg)

The schema has 13 working tables in three groups. All columns, types and keys: [database/DATA_DICTIONARY.md](database/DATA_DICTIONARY.md).

| Group | Tables |
|---|---|
| Structure | `warehouses`, `racks`, `shelves`, `devices`, `products`, `users` |
| Observations and stock | `image_events`, `recognition_results`, `shelf_stock`, `stock_movements` |
| Planning | `demand_plans`, `replenishment_recommendations`, `purchase_orders` |

Values of the main statuses:

| Field | Values |
|---|---|
| Photograph (`processing_status`) | `RECEIVED`, `PROCESSING`, `PROCESSED`, `FAILED` |
| Movement type | `RECEIPT`, `REMOVAL`, `TRANSFER_IN`, `TRANSFER_OUT`, `WRITE_OFF`, `ADJUSTMENT` |
| Movement source | `CAMERA`, `MANUAL`, `SYSTEM` |
| Recommendation | `NEW`, `APPROVED`, `REJECTED`, `ORDERED`, `COMPLETED` |
| Purchase order | `CREATED`, `ORDERED`, `RECEIVED`, `CANCELLED` |

---

## 9. Key business flows

### Flow A — processing a shelf photograph

![Sequence of processing a photograph](diagrams/sequence.svg)

1. The device sends a photograph with its capture time.
2. The backend checks the device and the file, stores the photograph and creates an event with the status `RECEIVED`.
3. After the transaction is committed, the backend sends the event id, the shelf id and the company alias to Kafka and answers `202` with the event id. The answer does not wait for recognition, but the order is not guaranteed: the consumer may start before the device has received it.
4. The consumer reads the message, sets `PROCESSING` and sends the photograph to Vision.
5. Vision returns the count.
6. The backend locks the stock record of the shelf and rejects a photograph that is not newer than the last processed one.
7. The count, the new balance and the status `PROCESSED` are saved in one transaction. If the quantity has changed, the same transaction creates a movement with a reference to the photograph.

If Vision fails or a check does not pass, the balance stays unchanged, the event stays in `PROCESSING` and the reason is in the backend log. If Kafka is unreachable, the event stays in `RECEIVED`. What to do: [runbook](../Backend/runbooks/image-recognition-pipeline-degraded.md).

### Flow B — purchase planning

1. A manager uploads an Excel file with orders on the *Purchasing* page.
2. Planning takes the token of the user and reads stock batches and daily sales from the backend.
3. For every day it adds known orders to the average sales of the same weekday, removes expired batches and uses the batch that expires first.
4. If the stock is not enough, it recommends to buy the missing quantity one day earlier.
5. The backend saves the recommendations. Decided ones are never changed by a repeated run.
6. The manager approves, rejects or modifies each recommendation.

Calculation and example: [Planning/README.md](../Planning/README.md).

### Flow C — a new employee

1. The employee registers with the alias of the company.
2. The administrator assigns a role with `PUT /company/members/{userId}/role`.
3. The employee signs in and sees only the data of this company.

---

## 10. API outline

The complete description is generated from the code: [api/openapi.yaml](api/openapi.yaml), [API reference](https://skri1l.github.io/Smart-Warehouse/api/).

| Area | Paths |
|---|---|
| Sign-in and company | `/auth/register`, `/auth/login`, `/auth/logout`, `/auth/me`, `/company/members`, `/users` |
| Structure | `/warehouses`, `/racks`, `/shelves`, `/devices`, `/products` |
| Photographs | `POST /devices/{deviceId}/images`, `/image-events`, `/recognition-results` |
| Stock | `/shelf-stock`, `/stock-movements`, `/stocks` |
| Purchases | `/demand-plans`, `/replenishment-recommendations`, `/purchase-orders` |
| Data for Planning | `GET /planning/snapshot`, `POST /planning/recommendations` |
| Planning service | `POST /planning` with the order file; on the server under `/planning-api/` |

Controllers are mapped at the root. On the server the proxy publishes them under `/api/v1`.

---

## 11. Error handling

Business errors are produced in one place, `GlobalExceptionHandler`:

```json
{ "status": 404, "message": "Product is not found" }
```

| Status | When |
|---|---|
| `400` | invalid request; validation errors use the default body of Spring |
| `401` | no token, or an expired or invalid one |
| `403` | the user has no role, or the role does not allow the operation |
| `404` | the object does not exist or belongs to another company |
| `409` | duplicate or conflicting state |
| `503` | Keycloak is unavailable |

Errors of background processing cannot be returned to the device: they are written to the log, see flow A.

---

## 12. Testing strategy

| Component | Tests |
|---|---|
| Backend | Unit tests (JUnit 6.0.3, Mockito), controller tests (MockMvc), integration tests with PostgreSQL 17 and the real migrations; line coverage gate 90% |
| Planning | Unit tests of the calculation, controller tests, reading of the order file |
| Vision | Tests of the API and of box filtering; exact count on 47 labelled photographs with the real model |
| Web UI | Vitest, Testing Library, Playwright scenarios and layout checks on seven screen sizes, from 360 pixels |
| Device | pytest, including the emulator against the mock server |

The labelled photographs were also used to choose the settings of the detector, so the result shows feasibility and not the accuracy in a real warehouse. How to run the tests: section 17.

---

## 13. Definition of Done for the project

| Criterion | State |
|---|---|
| Backend, web UI, database and Vision work together | Done |
| A physical or simulated shelf sends photographs | Done |
| Supported products are counted on the demo photographs | Done: 47 of 47 |
| Stock changes are recorded and visible in the UI | Done |
| Product location is shown | Done |
| Known demand and expiration dates take part in planning | Done |
| Recommendations are created and decided by a manager | Done |
| Authorization by roles and isolation of companies | Done |
| API described with OpenAPI | Done |
| Critical flows have automated tests | Done |
| Setup and demo instructions | Done |
| Measurements with users and under load | Open, see [REQUIREMENTS.md](REQUIREMENTS.md#goals-and-indicators) |

---

## 14. Team responsibility

| Part | Ivan Samal | Uladzislau Mikhayevich |
|---|---|---|
| Backend and API | business logic, processing of photographs, planning | API documentation |
| Database | model, migrations, isolation of companies | |
| Recognition | first version of the counting service, integration with the backend | YOLO-World detector and its settings, labelled photographs, accuracy tests, second product, confidence experiment |
| Security | Keycloak, roles, protection of operations | session of the web UI |
| Testing | Backend and Planning | web UI and device |
| Web UI | | design and implementation |
| Shelf device and emulator | | design and implementation |
| Delivery and cloud | | pipelines, AWS infrastructure |

---

## 15. Main project risks

The risk register with probability, impact and response is in [REQUIREMENTS.md](REQUIREMENTS.md#risk-register).

## 16. How to run the application

### Requirements

Before running the backend, make sure the following software is installed:

- Java 21;
- Maven or Maven Wrapper;
- Docker;
- Docker Compose.

The backend module is located in:

```text
Backend/
```

### Environment configuration

The backend Docker configuration uses environment variables from the `.env` file.

A template is provided in:

```text
Backend/.env.example
```

The template works for a local start. Copy it and change ports or passwords if needed:

```bash
cd Backend
cp .env.example .env
```

### Run with Docker Compose

The recommended way to run the whole server side is Docker Compose.

Navigate to the backend directory:

```bash
cd Backend
```

Build and start the application:

```bash
docker compose up -d --build
```

Docker Compose starts:

- PostgreSQL 17;
- Keycloak 26 with the local realm and demo users;
- Apache Kafka 3.9;
- the Vision service;
- the backend;
- the Planning service.

The backend starts only after PostgreSQL, Keycloak, Kafka and Vision pass their health checks. Liquibase creates the schema on the first start. The first build takes longer because the detection model is downloaded.

By default, the backend is available at:

```text
http://localhost:8080
```

| Service | Address |
|---|---|
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| Planning | `http://localhost:8081/swagger-ui.html` |
| Vision | `http://localhost:8000/docs` |
| Keycloak | `http://localhost:8180` |
| PostgreSQL | `localhost:5432` |
| Kafka | `localhost:9092` |

The exact ports depend on the values configured in the `.env` file. Demo users are `admin`, `manager` and `worker`; the password equals the user name ([KEYCLOAK.md](KEYCLOAK.md)).

Create the demo warehouse, shelves, products and stock from the repository root:

```bash
python3 scripts/seed_backend.py
```

The web UI is started from `Frontend/` with `npm ci` and `npm run dev:api` and opens on `http://localhost:5173`.

To stop the application:

```bash
docker compose down
```

To stop the application and delete its volumes (database, photographs, Kafka log):

```bash
docker compose down -v
```

The `-v` option deletes all locally stored data.

### Run the backend without Docker

The backend can also be started directly if PostgreSQL, Keycloak and Kafka are already running. Photographs additionally need the Vision service.

The default local database configuration is:

```text
URL: jdbc:postgresql://localhost:5432/smart_warehouse
Username: smart_warehouse
Password: smart_warehouse
```

The database configuration can be overridden using:

```text
SPRING_DATASOURCE_URL
SPRING_DATASOURCE_USERNAME
SPRING_DATASOURCE_PASSWORD
KEYCLOAK_SERVER_URL
KEYCLOAK_ISSUER_URI
KEYCLOAK_CLIENT_SECRET
SPRING_KAFKA_BOOTSTRAP_SERVERS
VISION_BASE_URL
```

Navigate to:

```text
Backend/
```

Run the application using Maven Wrapper.

Linux/macOS:

```bash
./mvnw spring-boot:run
```

Windows:

```bash
mvnw.cmd spring-boot:run
```

If Maven is installed globally:

```bash
mvn spring-boot:run
```

### Swagger / OpenAPI

When the backend is running, Swagger UI is available at:

```text
http://localhost:8080/swagger-ui.html
```

The generated OpenAPI specification is available at:

```text
http://localhost:8080/v3/api-docs
```

Swagger UI contains the implemented REST endpoints and allows developers to inspect and execute API requests.

---

## 17. How to run tests

### Test requirements

Backend tests use:

- JUnit 6.0.3;
- Mockito;
- Spring Boot Test;
- Spring MVC testing tools;
- Spring Data JPA;
- PostgreSQL.

The test source code is located in:

```text
Backend/src/test/java/
```

The test configuration is located in `Backend/src/test/resources/`.

### Test database

Integration tests use a real PostgreSQL 17 on port `5433`. Start it once:

```bash
docker run -d --name smart-warehouse-test-db -p 5433:5432 -e POSTGRES_DB=smart_warehouse_test -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres postgres:17
```

Liquibase creates the schema from the same migrations as in production, and Hibernate only validates it. Keycloak, Kafka and Vision are replaced by substitutes, so they do not have to run.

### Run all backend tests

Navigate to the backend directory:

```bash
cd Backend
```

Linux/macOS:

```bash
./mvnw test
```

Windows:

```bash
mvnw.cmd test
```

If Maven is installed globally:

```bash
mvn test
```

### Run a specific test class

Linux/macOS:

```bash
./mvnw -Dtest=ProductServiceTest test
```

Windows:

```bash
mvnw.cmd -Dtest=ProductServiceTest test
```

With globally installed Maven:

```bash
mvn -Dtest=ProductServiceTest test
```

The test class name can be replaced with any existing backend test class.

### Run a specific test method

Linux/macOS:

```bash
./mvnw -Dtest=TestClassName#testMethodName test
```

Windows:

```bash
mvnw.cmd -Dtest=TestClassName#testMethodName test
```

### Run full Maven verification

Linux/macOS:

```bash
./mvnw verify
```

Windows:

```bash
mvnw.cmd verify
```

With globally installed Maven:

```bash
mvn verify
```

`verify` also builds the coverage report and fails if line coverage is below 90%.

| Report | Location |
|---|---|
| Test reports | `Backend/target/surefire-reports/` |
| Coverage | `Backend/target/site/jacoco/index.html` |

A successful test execution finishes with:

```text
BUILD SUCCESS
```
