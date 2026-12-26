# Architecture Decision Records

An ADR is a short, immutable record of one significant architectural or process decision: what was decided, why, and what alternatives were rejected. They are the project's decision log — when someone (including future-you) asks "why is it built this way?", the answer should be an ADR, not a Slack message or a git blame archaeology session.

## Rules

- **Numbered sequentially**, zero-padded: `0001-title-in-kebab-case.md`.
- **Immutable once accepted.** Never edit the Context/Decision of an existing ADR to reflect a new choice. If a decision changes, write a **new** ADR that supersedes the old one, and mark the old one `Superseded by ADR-00NN`.
- **Short.** One screen. If it needs diagrams and multi-week discussion, it started as an [RFC](../rfcs/README.md) and the ADR is just its final, distilled outcome.
- Written **at the time the decision is made** (or immediately after, when backfilling a foundational decision), not months later from memory.

## When to write one

Any decision that would be expensive to reverse or that a new team member would otherwise have to reverse-engineer from the code: choice of framework/library, database, architecture pattern, API style, license, branching model, a rejected alternative worth remembering. Routine implementation choices (variable names, which controller method does what) do not need an ADR.

## Status lifecycle

`Proposed` → `Accepted` → (optionally) `Superseded by ADR-00NN` / `Deprecated`

## Process

1. Copy [template.md](template.md) to `Documentation/adr/00NN-short-title.md` (next sequential number).
2. Fill it in, open a PR (`docs:` commit type per [COMMIT_CONVENTION.md](../COMMIT_CONVENTION.md)).
3. Discuss in the PR itself; once both developers agree, set `Status: Accepted` and merge.

## Index

| # | Title | Status |
|---|---|---|
| [0001](0001-record-architecture-decisions.md) | Record architecture decisions | Accepted |
| [0002](0002-monorepo-repository-structure.md) | Use a single monorepo for Backend, Frontend and Documentation | Accepted |
| [0003](0003-django-for-frontend.md) | Use Django for the frontend | Superseded by [0006](0006-frontend-pyside6-desktop.md) |
| [0004](0004-proprietary-license.md) | Use a proprietary license instead of an OSS license | Accepted |
| [0005](0005-gitflow-lite-branching.md) | Use a GitFlow-lite branching model | Accepted |
| [0006](0006-frontend-pyside6-desktop.md) | Use a PySide6 desktop client for the frontend | Superseded by [0012](0012-browser-ui-javascript.md) |
| [0007](0007-static-site-for-installer-and-onboarding.md) | Use a static GitHub Pages site for installer download and onboarding | Superseded by [0012](0012-browser-ui-javascript.md) |
| [0008](0008-shelf-agent-shared-core.md) | One Python shelf agent for the Raspberry Pi and the PC emulator | Accepted |
| [0009](0009-device-transport-http-with-outbox.md) | Devices push images over HTTP with an ordered on-device outbox | Accepted |
| [0010](0010-labelled-test-images-shared-by-emulator-and-ml.md) | One labelled test-image set, shared by the emulator and the ML tests | Accepted |
| [0011](0011-hosted-server-deployment.md) | Host all server-side components on a server we operate | Accepted; tenancy replaced by [0016](0016-company-isolation-with-discriminator.md) |
| [0012](0012-browser-ui-javascript.md) | Replace the desktop client with a responsive browser UI in JavaScript | Accepted |
| [0013](0013-aws-as-hosting-provider.md) | Run the hosted stack on AWS with managed database, registry and secrets | Accepted |
| [0014](0014-background-processing-with-kafka.md) | Process shelf photographs in the background through Apache Kafka | Accepted |
| [0015](0015-keycloak-for-identity.md) | Use Keycloak for identity, companies and roles | Accepted |
| [0016](0016-company-isolation-with-discriminator.md) | Isolate companies with a discriminator column | Accepted |
| [0017](0017-open-vocabulary-counting.md) | Count goods with an open-vocabulary detector instead of training a model | Accepted |
| [0018](0018-weekday-average-forecast.md) | Forecast regular sales with the average of the same weekday | Accepted |
| [0019](0019-tests-with-postgresql-and-coverage-gate.md) | Test the backend against PostgreSQL and require 90% line coverage | Accepted |
