# Business analysis summary

Short answers for the business analyst, updated to the scope that was delivered. Stakeholders, user stories, quality requirements and risks in full: [REQUIREMENTS.md](REQUIREMENTS.md).

## Vision, problem, goals

### Vision
Everyone who works with stock has the same current picture of it. Quantities come from shelf photographs, every change has a recorded origin, and the system suggests purchases while the manager decides.

### Problem
In small and medium-sized warehouses stock is counted by hand and entered into a register after the goods have already moved. The register lags behind the shelf, the same figure is handled twice, and a shortage is noticed only when somebody looks for the product. Accounting does work that is not its own, and a manual register keeps no evidence of where a number came from.

### Business goals

| Goal | Indicator | Target |
|---|---|---|
| Accurate counting | Labelled photographs with an exact count | 47 of 47 |
| Correct replenishment | Planning examples solved correctly | 20 of 20 |
| Less manual work | Median hands-on time per stock change | at most 70% of manual time |
| Usable system | Users who complete three key tasks without help | at least 4 of 5 |

### Key stakeholders
Warehouse owner, manager, administrator, worker and accounting. The shelf device is a technical participant.

### In scope
- management of warehouses, racks, shelves, products and devices;
- reception and background recognition of shelf photographs;
- stock and its history;
- planning of purchases from known orders and past sales;
- sign-in, roles and isolation of companies;
- a web UI for phones, tablets and desktops.

### Out of scope
- orders and payments to suppliers, financial accounting;
- route optimisation and recommendations where to place goods;
- a review queue for uncertain counts;
- face recognition and evaluation of employees;
- training of new detection models.

## High-level solution

The customer connects shelves and opens a browser. Everything else is hosted by us.

![Components](diagrams/components.svg)

| From | To | Purpose |
|---|---|---|
| Shelf device | Backend | photographs and heartbeats over HTTPS |
| Web UI | Backend, Planning | daily work and purchase planning |
| Backend | Kafka | background processing of photographs |
| Backend | Vision | count of the goods on a photograph |
| Backend | Keycloak | sign-in, companies, roles |
| Backend | PostgreSQL | stock, history, recommendations |
| Planning | Backend | stock and sales, saving of recommendations |

## Use cases

![Context diagram](diagrams/context.svg)

- **Worker:** finds a product and its shelves, views stock and movements.
- **Manager:** additionally uploads orders, runs planning, decides on recommendations.
- **Administrator:** additionally registers cameras and manages members of the company and their roles.
