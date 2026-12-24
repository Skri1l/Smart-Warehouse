# 0016. Isolate companies with a discriminator column

Status: Accepted. Replaces the tenancy rule "one stack per company" of [ADR-0011](0011-hosted-server-deployment.md); the rest of that decision stays valid
Date: 2026-12-15 (recorded on 2026-12-24)

## Context

[ADR-0011](0011-hosted-server-deployment.md) planned a separate stack and database for every customer company and deferred a shared installation. A stack needs about 4 GB of memory, mostly for the detector, so a stack per company multiplies the cost with no benefit for a small warehouse. With Keycloak ([ADR-0015](0015-keycloak-for-identity.md)) the company of a user is available in every token.

## Decision

Several companies will share one installation and one database.

- Every working table has the mandatory column `company_alias`, and the entity field carries the Hibernate annotation `@TenantId`. Hibernate fills it on insert and adds the condition on the company to the queries it generates.
- The company is taken from the validated token, and in background processing from the message.
- If no company can be determined, a value is used that matches no data.
- Uniqueness is defined within a company: two companies may use the same SKU.

## Alternatives considered

- **Database or schema per company:** stronger isolation, but every migration, backup and connection pool is multiplied by the number of companies.
- **Filter written in every repository method:** needs no framework support, but one forgotten condition reveals foreign data.

## Consequences

- A new company needs no new infrastructure: an organization and an administrator are created in Keycloak.
- Data of another company is not found at all: the answer is `404`. This is checked by `TenantIsolationIntegrationTest`.
- Native SQL is not filtered by Hibernate. There are few such queries, and the one that reads stock takes the company as a parameter.
- The column was added to 13 tables afterwards, which required changes in entities, constraints, queries and tests. It would have been cheaper before the first migration.
