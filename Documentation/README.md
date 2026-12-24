# Documentation

Index of everything documentation-related. Product and process documentation for backend/frontend-specific concerns are kept next to their code ([Frontend/README.md](../Frontend/README.md), [Backend/runbooks/](../Backend/runbooks/)) rather than duplicated here.

## Docs-as-code

All documentation is Markdown, lives in this repository, and changes go through a pull request with review — the same process as code (see [CONTRIBUTING.md](../CONTRIBUTING.md)). Two consequences of treating docs this way:

- **Docs and code change together.** A PR that changes an API contract updates [API_GUIDELINES.md](API_GUIDELINES.md) or the relevant RFC/runbook in the same PR, not in a follow-up "update docs" ticket that may never happen.
- **Broken links are a CI failure, not a slow rot.** Every PR touching a `.md` file is checked by [`.github/workflows/docs-ci.yml`](../.github/workflows/docs-ci.yml) (link checker); a PR with a dead link doesn't merge.

## Product & delivery

| Document | Purpose |
|---|---|
| [PROJECT_DOCUMENTATION.md](PROJECT_DOCUMENTATION.md) | Product spec: goals, scope, requirements, architecture, domain model, flows, how to run and test |
| [REQUIREMENTS.md](REQUIREMENTS.md) | Indicators, stakeholders, user stories, non-functional requirements, risk register |
| [CRITERIA.md](CRITERIA.md) | Checklists for the complexity criteria: Back-end, Database, Machine Learning, Security, Testing |
| [MILESTONES.md](MILESTONES.md) | 12-week delivery plan and what was delivered |
| [BA_SUMMARY.md](BA_SUMMARY.md) | Summary for the business analyst: vision, problem, goals, scope, high-level solution |
| [Device/USER_GUIDE.md](../Device/USER_GUIDE.md) | How to run the shelf emulator / device against the backend and for the demo |
| [PIPELINE_RUN.md](PIPELINE_RUN.md) | The whole chain on one PC with `scripts/pipeline.sh`: backend, PostgreSQL, Keycloak and Kafka in Docker, Vision, emulator or webcam, data in Swagger |
| [CI_CD.md](CI_CD.md) | All GitHub Actions workflows: stages, quality gates, secrets, criteria checklist |
| [CLOUD_DEPLOYMENT.md](CLOUD_DEPLOYMENT.md) | AWS deployment: architecture, resources, network, secrets, step-by-step setup, verification, teardown |
| [KEYCLOAK.md](KEYCLOAK.md) | Authentication and roles through Keycloak: login flow, token validation, local run, configuration |

## Database and diagrams

| Document | Purpose |
|---|---|
| [database/Database-schema.md](database/Database-schema.md) | Logical schema with ER diagrams, rules enforced by the database |
| [database/DATA_DICTIONARY.md](database/DATA_DICTIONARY.md) | Every table and column: type, nullability, keys |
| [diagrams/](diagrams) | Context, components, sequence, entity-relationship and deployment diagrams (SVG). The explanatory notes use the same files |

## Hardware

| Document | Purpose |
|---|---|
| [hardware/SHELF_DEVICE.md](hardware/SHELF_DEVICE.md) | Demo shelf module: dimensions, camera placement, components, lighting, wiring, printing, transport |
| [hardware/shelf_fov.py](hardware/shelf_fov.py) | Camera field-of-view calculator the shelf dimensions are derived from |

## Engineering conventions

| Document | Purpose |
|---|---|
| [BRANCHING.md](BRANCHING.md) | Branching model and naming |
| [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md) | Commit message format |
| [CODE_STYLE_BACKEND.md](CODE_STYLE_BACKEND.md) | Java/Spring Boot conventions |
| [CODE_STYLE_FRONTEND.md](CODE_STYLE_FRONTEND.md) | JavaScript/React browser UI conventions, including the responsive-UI rules |
| [CODE_STYLE_DEVICE.md](CODE_STYLE_DEVICE.md) | Python shelf agent (Raspberry Pi + emulator) conventions |
| [API_GUIDELINES.md](API_GUIDELINES.md) | REST design & OpenAPI documentation standard |

## Decisions & design

| Document | Purpose | Written |
|---|---|---|
| [adr/](adr/README.md) | Architecture Decision Records — short, immutable, numbered records of *why* a significant decision was made | at decision time |
| [rfcs/](rfcs/README.md) | Design docs for features/changes big enough to design before coding | before implementation |

Rule of thumb: an **RFC** explores a problem and can change while in review; an **ADR** is the short, final, immutable record of the decision (often the accepted outcome of an RFC, or a smaller standalone choice). Routine day-to-day implementation choices need neither — a PR description is enough.

## Analysis

| Document | Purpose |
|---|---|
| [analysis/VISION_CONFIDENCE.md](analysis/VISION_CONFIDENCE.md) | Whether detection confidence can tell a bad photo from a good one and trigger a retake |

## Operations

Runbooks (what to do when a specific alert/symptom happens) live next to the service they operate, not here: [Backend/runbooks/](../Backend/runbooks/). The web UI is static files served by Caddy and has no runbook of its own.

## Reference documentation (generated, not hand-written)

Hand-maintained API reference drifts from the code the moment someone changes a method signature and forgets the doc. Reference material is instead generated from the source of truth:

- **Backend REST API:** [springdoc-openapi](https://springdoc.org/) generates the OpenAPI spec and Swagger UI directly from controller/DTO annotations — see [API_GUIDELINES.md](API_GUIDELINES.md). `GET /v3/api-docs` and `/swagger-ui.html` are the canonical, always-current API reference; nothing about request/response shapes should be hand-documented elsewhere.
- **Backend internals:** `./mvnw javadoc:javadoc` generates browsable Javadoc from the class/method comments described in [CODE_STYLE_BACKEND.md](CODE_STYLE_BACKEND.md), for internal (non-API) reference.
- **Frontend:** the browser UI is a consumer of the backend API, not a library with its own public API surface, so it does not need a separate generated reference (no Sphinx/mkdocstrings doc site) at this stage — its `src/api/` modules (see [CODE_STYLE_FRONTEND.md](CODE_STYLE_FRONTEND.md)) is written against the generated OpenAPI spec instead of a hand-maintained one (see [API_GUIDELINES.md](API_GUIDELINES.md)). Doxygen/DocFX/TypeDoc don't apply — those target C++/.NET/TypeScript codebases, none of which are in this stack.
- **Third-party components:** [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) lists the direct dependencies of every component with their licences. The pipelines of the web UI and the device audit the licences of the installed packages.

The exported specification is committed in [api/](api/README.md). CI rebuilds `openapi.yaml` from it, validates it and publishes it to GitHub Pages. The export itself is a manual step after a change of a controller or DTO: `npm run export && npm run build`.
