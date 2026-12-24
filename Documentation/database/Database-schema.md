# Database schema

PostgreSQL 17. The schema is created only by the Liquibase [changelog](../../Backend/src/main/resources/db.changelog-master.yaml) (56 change sets), which the backend applies at start. Hibernate works in validation mode: it compares the entities with the schema and never changes it.

All columns, types and constraints: [DATA_DICTIONARY.md](DATA_DICTIONARY.md).

## Working tables

An arrow leads from a foreign key to the referenced table. A dashed arrow marks an optional reference: a manual movement has no photograph. Every table also has the mandatory column `company_alias`.

![Entity-relationship diagram of the working tables](../diagrams/er.svg)

| Group | Tables | Purpose |
|---|---|---|
| Structure | `warehouses`, `racks`, `shelves`, `devices`, `products`, `users` | A warehouse contains racks, a rack contains shelves, a shelf has at most one camera |
| Observations and stock | `image_events`, `recognition_results`, `shelf_stock`, `stock_movements` | A photograph gives one count; the balance is read directly, and the history explains it |
| Planning | `demand_plans`, `replenishment_recommendations`, `purchase_orders` | Known demand, suggested purchases and internal orders |

## All columns

PK: primary key, FK: foreign key, UQ: unique constraint, `*`: part of a composite unique constraint.

![Entity-relationship diagram with all columns](../diagrams/er-full.svg)

## Rules enforced by the database

| Rule | Constraint |
|---|---|
| One camera per shelf | unique `devices.shelf_id` |
| One result per photograph | unique `recognition_results.image_event_id` |
| One stock record for a product on a shelf | unique `shelf_stock (shelf_id, product_id)` |
| One purchase order per recommendation | unique `purchase_orders.recommendation_id` |
| A SKU is unique within a company | unique `products (company_alias, sku)` |
| A warehouse is unique within a company | unique `warehouses (company_alias, name, address)` |
| References always exist | 16 foreign keys between the working tables |

## Isolation of companies

Every working table has the column `company_alias`, and its entity field carries `@TenantId`. Hibernate fills the column on insert and adds the condition on the company to the queries it generates. Native SQL is not filtered, so such a query takes the company as a parameter. Decision and alternatives: [ADR-0016](../adr/0016-company-isolation-with-discriminator.md).

## Table that is not used

`demand_plan` is the first version of `demand_plans`. The program does not use it, and it has no `company_alias`. It has one foreign key to `products` and should be removed by a separate migration.
