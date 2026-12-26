# CI/CD

How the Smart Warehouse monorepo is built, tested and delivered. Everything runs on **GitHub Actions**. The pipeline configuration is in [`.github/workflows/`](../.github/workflows/). Run history: [Actions tab](https://github.com/Skri1l/Smart-Warehouse/actions).

Repository: <https://github.com/Skri1l/Smart-Warehouse> (public). No keys, passwords or tokens are stored in it: CI uses the built-in `GITHUB_TOKEN`, and AWS access goes through OIDC, which issues short-lived credentials (see [Secrets](#secrets)).

## Overview

```mermaid
flowchart LR
    F["feature/*"] -- PR --> D[develop]
    D -- "release PR" --> M[main]

    subgraph CI["CI on every PR (path filters per component)"]
        direction TB
        L["lint · format · types"] --> T["unit + integration tests"]
        T --> C["coverage gate 90 % · e2e · licence audit"]
    end
    F -.-> CI
    CI -. "green checks + 1 review<br/>required to merge" .-> D

    M --> W["Website Deploy"]
    W --> P["GitHub Pages<br/>landing · demo UI · API reference"]

    M --> A["Deploy to AWS"]
    subgraph CD["Deploy to AWS stages"]
        direction LR
        S1[test] --> S2["build 4 images"] --> S3["push to ECR"] --> S4["deploy via SSM"] --> S5["smoke test"]
    end
    A --> CD
```

- **Continuous integration.** Every pull request runs only the workflows of the components it changes: `paths:` filters in each workflow. Pushes to `develop` and `main` run them again on the merged result.
- **Continuous delivery.** A merge to `main` publishes the static site to GitHub Pages and deploys the server stack to AWS. Cloud details: [CLOUD_DEPLOYMENT.md](CLOUD_DEPLOYMENT.md).
- **Branching.** GitFlow-lite ([ADR-0005](adr/0005-gitflow-lite-branching.md), [BRANCHING.md](BRANCHING.md)). `main` and `develop` are protected: changes land only through a PR with one approving review and green checks. Feature branches are squash-merged.

## Workflows

| Workflow | Trigger | Stages (steps) | Fails the run when |
|---|---|---|---|
| [Backend CI](../.github/workflows/backend-ci.yml) | PR / push touching `Backend/**`; called by Deploy to AWS | JDK 21 + Maven cache → PostgreSQL 17 service container → `./mvnw -B verify`: compile, unit and integration tests, Liquibase migrations against a real database, JaCoCo report and **90 % line-coverage gate** → coverage summary on the run page → test and coverage reports uploaded as an artifact | compilation error, failing test, coverage < 90 % |
| [Frontend CI](../.github/workflows/frontend-ci.yml) | PR / push touching `Frontend/**`; called by Deploy to AWS | `npm ci` → **ESLint** → **Prettier** check → **Vitest** unit tests → production build → **Playwright** e2e tests in Chromium (report uploaded on failure) → licence audit of production dependencies | lint error, unformatted file, failing unit or e2e test, build error, disallowed licence |
| [Device CI](../.github/workflows/device-ci.yml) | PR / push touching `Device/**` | Matrix Python 3.11 (Raspberry Pi OS) and 3.12 → **ruff** lint → **black** format check → **mypy** type check → **pytest** → licence audit (no GPL) | any of the checks |
| [Vision CI](../.github/workflows/vision-ci.yml) | PR / push touching `Vision/**`; called by Deploy to AWS (unit tests only) | `unit-tests`: API, labels, box filtering without the model. `accuracy`: the real YOLO-World model on 47 labelled photos (ADR-0010), with model weights cached between runs | failing test, accuracy below the threshold in the tests |
| [Planning CI](../.github/workflows/planning-ci.yml) | PR / push touching `Planning/**`; called by Deploy to AWS | JDK 21 + Maven cache → `mvn -B verify`: compile, tests | compilation error, failing test |
| [API Docs CI](../.github/workflows/api-docs-ci.yml) | PR / push touching `Documentation/api/**` | Build `openapi.yaml` from sources → **Redocly lint** → check that the committed file is up to date → render Redoc | invalid spec, stale committed file |
| [Docs CI](../.github/workflows/docs-ci.yml) | PR / push touching `*.md`, `Website/**/*.html` | **lychee** link check with retries | broken link |
| [Website Deploy](../.github/workflows/website-deploy.yml) | push to `main` (Website, Frontend, API docs), manual | Build demo UI and API reference → assemble site → SPA fallback → **deploy to GitHub Pages** (environment `github-pages`) | build or deployment error |
| [Deploy to AWS](../.github/workflows/deploy-aws.yml) | push to `main` (Backend, Vision, Frontend, Planning, `deploy/`), manual | **test**: Backend, Frontend, Vision and Planning CI as reusable workflows → **build**: four Docker images (backend, vision, web, planning) pushed to Amazon ECR, tagged with the commit SHA → **deploy**: AWS Systems Manager runs [`deploy.sh`](../deploy/scripts/deploy.sh) on the EC2 instance, which waits for health checks (environment `production`) → **smoke**: HTTPS checks of the UI, the API and Planning, 401 without a token, 401 for wrong credentials (the backend reaches Keycloak), HTTP→HTTPS redirect | any stage. A failed test stage means nothing is built or deployed. |

Shared practices across workflows:

- **Pinned toolchains:** Node 20, JDK 21 (Temurin), Python 3.11/3.12, PostgreSQL 17, and the runner image where needed.
- **Dependency caches:** npm, Maven, pip, Vision model weights, and Docker layers in ECR (`buildcache` tag).
- **`concurrency` groups:** a newer push cancels an outdated CI run, and deployments never overlap.
- **Minimal `permissions:`:** `contents: read`. Only the deploy jobs get `id-token: write`, for OIDC.
- **Local checks before CI:** the same checks run in [pre-commit](../.pre-commit-config.yaml) hooks: whitespace, YAML, merge conflicts, large files, ruff, and commit-message format (commitizen, [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md)).

## Secrets

| Secret | Where it lives | Who reads it |
|---|---|---|
| GitHub API token for CI | `GITHUB_TOKEN`, issued per run by GitHub | link checker, Pages deployment |
| AWS credentials | **none stored**. GitHub OIDC → IAM role `smart-warehouse-github-deploy`, valid 1 h, trusted only for jobs in the `production` environment of this repository; the environment's *Deployment branches* rule allows `main` only | Deploy to AWS |
| AWS identifiers (not secret) | repository **variables** `AWS_REGION`, `AWS_DEPLOY_ROLE_ARN`, `AWS_INSTANCE_ID` | Deploy to AWS |
| Database password, Keycloak admin password, Keycloak client secret | AWS Secrets Manager (generated by CloudFormation) | `deploy.sh` on the instance, at deploy time |
| Test database password in CI | literal `postgres` for the throw-away service container | Backend CI only |

## Criteria checklist

| Claimed | Where it is implemented | How to verify |
|---|---|---|
| Pipeline configuration in the repository | [`.github/workflows/*.yml`](../.github/workflows/) (9 workflows) | Open the folder. Each file begins with a comment explaining it. |
| Visible commit history, conventional commits | `git log`, [COMMIT_CONVENTION.md](COMMIT_CONVENTION.md), commitizen hook | [Commit history](https://github.com/Skri1l/Smart-Warehouse/commits/main) |
| Automatic trigger on PR and push | `on: pull_request` / `push` with `paths:` filters | Any [pull request](https://github.com/Skri1l/Smart-Warehouse/pulls?q=is%3Apr): the "Checks" tab lists the runs |
| Build stage | Backend `mvnw verify`, Frontend `npm run build`, Docker images in Deploy to AWS | Backend CI / Frontend CI / Deploy to AWS run logs |
| Linters and format checks | ESLint + Prettier (frontend), ruff + black + mypy (device), Redocly (OpenAPI), lychee (docs) | Steps *Lint* / *Format check* in the run logs. A broken file makes the run red. |
| Automated tests | JUnit against a PostgreSQL 17 service container (backend), JUnit (planning), Vitest + Playwright e2e (frontend), pytest (device, vision) | Steps *Verify backend*, *Tests*, *E2E tests* in the run logs |
| Test and coverage reports | JaCoCo gate 90 %, coverage summary on the run page, `backend-test-reports` artifact; Playwright report artifact on failure | Backend CI run → *Summary* (coverage line) and *Artifacts* |
| Quality gate blocks merging | Branch protection on `main`/`develop`: required checks + 1 review ([BRANCHING.md](BRANCHING.md)) | A PR with a red check shows "Merging is blocked" |
| Supply-chain checks | Licence audit (Device, Frontend), ECR scan on push for every image | *Dependency license audit* step; ECR console → image → *Vulnerabilities* |
| Continuous delivery: static site | [Website Deploy](../.github/workflows/website-deploy.yml) → GitHub Pages | <https://skri1l.github.io/Smart-Warehouse/>, environment *github-pages* in the repository's *Deployments* |
| Continuous deployment: server to the cloud | [Deploy to AWS](../.github/workflows/deploy-aws.yml): test → build → push ECR → SSM deploy → smoke | Run log of *Deploy to AWS*. Environment *production* shows the deployed commit and URL. |
| No secrets in the repository | OIDC instead of keys, Secrets Manager, `.env` gitignored, only `.env.example` committed | Search the repository for `AWS_SECRET`, `password=`: only placeholders and the CI test database |
| Rollback | Every image is tagged with its commit SHA, so redeploying an older commit is a rollback | *Actions → Deploy to AWS → Run workflow* on an older commit, or `deploy.sh <old-sha>` via SSM |

## Evidence of runs

Links to example runs (filled in before the review):

| Run | Result | Link |
|---|---|---|
| Backend CI: tests, coverage summary, report artifact | success | _link_ |
| Frontend CI: lint, unit, e2e | success | _link_ |
| Device CI: lint, type check, tests (matrix) | success | _link_ |
| A run that failed on lint or tests, then fixed in the next commit | failure | _link_ |
| Deploy to AWS: all stages through the smoke test | success | _link_ |

To find them: [Actions](https://github.com/Skri1l/Smart-Warehouse/actions) → filter by workflow and *Status: success / failure*. Screenshots are in the e-mail to the reviewer.
