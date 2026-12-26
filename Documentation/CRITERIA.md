# Checklists for the complexity criteria

Where each requirement of the five complexity criteria of Ivan Samal is implemented and how to check it. The explanatory note contains the same checklists.

The criteria of Uladzislau Mikhayevich are covered in the [root README](../README.md#for-reviewers-diploma-stage-3), [CI_CD.md](CI_CD.md) and [CLOUD_DEPLOYMENT.md](CLOUD_DEPLOYMENT.md).

## Back-end

Decision: [ADR-0014](adr/0014-background-processing-with-kafka.md).

| Requirement | Implementation | Where to check | State |
|---|---|---|---|
| Server framework | Java 21, Spring Boot 4.1.1; services Backend and Planning | [`Backend/pom.xml`](../Backend/pom.xml), [`Planning/pom.xml`](../Planning/pom.xml) | Met |
| Database and ORM | PostgreSQL 17, Spring Data JPA, Hibernate, Liquibase | [`Backend/src/main/resources`](../Backend/src/main/resources) | Met |
| Layered architecture, SOLID | Controllers, service interfaces, repositories, DTOs; replaceable `ForecastStrategy` | [`Backend/src/main/java`](../Backend/src/main/java/com/skr1l/backend), [`Planning/src/main/java`](../Planning/src/main/java) | Met |
| Description of the API | OpenAPI 3.1 file, Swagger UI | [`api/openapi.yaml`](api/openapi.yaml) | Met |
| Error handling and logging | Global exception handlers, SLF4J, central log storage | [`GlobalExceptionHandler`](../Backend/src/main/java/com/skr1l/backend/exception/GlobalExceptionHandler.java), [`logging`](../Backend/src/main/java/com/skr1l/backend/logging) | Partly: framework errors use the default body, logs are plain text |
| Deployment | Docker Compose on AWS with all services including Kafka, HTTPS | [`deploy/`](../deploy/README.md), [CLOUD_DEPLOYMENT.md](CLOUD_DEPLOYMENT.md) | Met |
| Shelf photographs, stock and purchase recommendations | Upload, background processing, planning | [`vision`](../Backend/src/main/java/com/skr1l/backend/vision), [`imageEvent`](../Backend/src/main/java/com/skr1l/backend/imageEvent), [`planning`](../Backend/src/main/java/com/skr1l/backend/planning) | Met |
| Placement recommendations | Removed when the backlog was refined | – | Out of scope |

## Database

Decision: [ADR-0016](adr/0016-company-isolation-with-discriminator.md).

| Requirement | Implementation | Where to check | State |
|---|---|---|---|
| Repository available for reading, no live secrets | Public repository, environment variables, development defaults only | [`.gitignore`](../.gitignore), [`Backend/.env.example`](../Backend/.env.example) | Met |
| README with start instructions and location of database materials | Sections *Database* and *Getting started* | [README.md](../README.md#database) | Met |
| Data dictionary | Tables, columns, types, keys | [database/DATA_DICTIONARY.md](database/DATA_DICTIONARY.md) | Met |
| Logical schema | ER diagram with all columns | [database/Database-schema.md](database/Database-schema.md) | Met |
| Structure created by a script | 56 Liquibase change sets applied at start | [`db.changelog-master.yaml`](../Backend/src/main/resources/db.changelog-master.yaml) | Met |

## Machine learning

Decisions: [ADR-0017](adr/0017-open-vocabulary-counting.md), [ADR-0018](adr/0018-weekday-average-forecast.md).

| Requirement | Implementation | Where to check | State |
|---|---|---|---|
| Task and choice of model | Detection and counting, YOLO-World | [`detect_yolo_tiled.py`](../Vision/detect_yolo_tiled.py), [Vision/README.md](../Vision/README.md#model) | Met |
| Labelled data | 47 photographs with counts | [`Vision/tests/data`](../Vision/tests/data) | Met |
| Processing of input and output | Two image sizes, NMS, removal of group boxes | [`detect_yolo_tiled.py`](../Vision/detect_yolo_tiled.py) | Met |
| Quality and baseline | Exact count per photograph; comparison with the COCO model | [`test_accuracy.py`](../Vision/tests/test_accuracy.py), [Vision/README.md](../Vision/README.md#model) | Met; no independent test set |
| Robustness | 300 runs with 11 defects | [analysis/VISION_CONFIDENCE.md](analysis/VISION_CONFIDENCE.md) | Met for one product |
| Integration | `POST /recognize`, called by the backend | [`api.py`](../Vision/api.py), [`VisionClient`](../Backend/src/main/java/com/skr1l/backend/vision/VisionClient.java) | Met |
| Demand forecast | Mean by weekday, known orders, expiration dates | [Planning/README.md](../Planning/README.md) | Met; accuracy not measured |

## Security

Decisions: [ADR-0015](adr/0015-keycloak-for-identity.md), [ADR-0016](adr/0016-company-isolation-with-discriminator.md).

| Requirement | Implementation | Where to check | State |
|---|---|---|---|
| User authentication | Keycloak, signed tokens valid for 15 minutes | [KEYCLOAK.md](KEYCLOAK.md), [`SecurityConfig`](../Backend/src/main/java/com/skr1l/backend/config/SecurityConfig.java) | Met |
| Protected storage of passwords | Keycloak | [`Backend/keycloak`](../Backend/keycloak) | Met |
| Roles: administrator, worker, manager | Keycloak roles, assignment by the company administrator | [`KeycloakRoleConverter`](../Backend/src/main/java/com/skr1l/backend/config/keycloak/KeycloakRoleConverter.java), [`company`](../Backend/src/main/java/com/skr1l/backend/company) | Met |
| Check of permissions on the server | Rules for planning, users and company members; ordinary operations are open to all roles of the company | [`SecurityConfig`](../Backend/src/main/java/com/skr1l/backend/config/SecurityConfig.java), [`AuthIntegrationTest`](../Backend/src/test/java/com/skr1l/backend/auth/AuthIntegrationTest.java) | Met |
| Isolation of companies | `@TenantId` on 13 entities | [`TenantIsolationIntegrationTest`](../Backend/src/test/java/com/skr1l/backend/company/TenantIsolationIntegrationTest.java) | Met |

## Testing

Decision: [ADR-0019](adr/0019-tests-with-postgresql-and-coverage-gate.md).

| Requirement | Implementation | Where to check | State |
|---|---|---|---|
| Instructions for running tests | Section *Testing* | [README.md](../README.md#testing) | Met |
| Unit tests with normal and boundary cases | JUnit 6.0.3, Mockito | [`Backend/src/test`](../Backend/src/test/java/com/skr1l/backend), [`Planning/src/test`](../Planning/src/test/java) | Met |
| Integration tests of API, database and access | Spring Boot Test, MockMvc, PostgreSQL | [`AuthIntegrationTest`](../Backend/src/test/java/com/skr1l/backend/auth/AuthIntegrationTest.java), repository tests | Met |
| Processing of photographs | Tests of reception, messages, background processing, Vision client and stock update; the broker and Vision are replaced by substitutes | [`vision`](../Backend/src/test/java/com/skr1l/backend/vision) | Met |
| Coverage of at least 70% | 99.80% of lines in the last recorded run, 710 tests; the build requires 90% | [`Backend/pom.xml`](../Backend/pom.xml), [README.md](../README.md#backend-coverage) | Met |
| Automatic run | GitHub Actions on every pull request that changes the component | [`.github/workflows`](../.github/workflows) | Met |
