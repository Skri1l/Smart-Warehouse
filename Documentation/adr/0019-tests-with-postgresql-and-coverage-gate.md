# 0019. Test the backend against PostgreSQL and require 90% line coverage

Status: Accepted
Date: 2026-12-23 (recorded on 2026-12-24)

## Context

The most dangerous errors of the system are silent: a wrong balance, a duplicate movement or data of another company in a list. Two developers change connected parts at the same time, so checks have to run without a reminder. The complexity criterion requires a coverage of at least 70%.

## Decision

- Unit tests with JUnit 6.0.3 and Mockito check the rules of services without a database.
- Controller tests with MockMvc check routes, validation and response codes.
- Repository and integration tests run on PostgreSQL 17 with the real Liquibase migrations.
- Kafka, Keycloak and Vision are replaced by substitutes.
- `./mvnw verify` fails if line coverage is below 90%, and it runs in GitHub Actions on every pull request that changes the backend.

## Alternatives considered

- **In-memory database for all tests:** starts faster, but constraints, locks and SQL functions differ. It is used only by the test that starts the empty application context.
- **Testing mainly through the user interface:** closer to real use, but slow, and it rarely shows the cause of a failure.
- **Testcontainers:** starts the database automatically. A service container in the pipeline and one `docker run` command locally were sufficient.

## Consequences

- The last recorded run contained 710 tests with line coverage of 99.80% and branch coverage of 99.62%.
- Coverage shows that code is executed and not that every rule is correct.
- The complete chain with a running broker is checked by hand with the device emulator.
- A developer needs a PostgreSQL container on port 5433 to run the tests.
