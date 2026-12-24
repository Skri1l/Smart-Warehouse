# deploy/

Production deployment of the server stack on AWS ([ADR-0011](../Documentation/adr/0011-hosted-server-deployment.md), [ADR-0013](../Documentation/adr/0013-aws-as-hosting-provider.md)). Full guide: architecture, resources, step-by-step setup, verification, teardown: **[Documentation/CLOUD_DEPLOYMENT.md](../Documentation/CLOUD_DEPLOYMENT.md)**.

| File | What it is |
|---|---|
| [`aws/smart-warehouse.yml`](aws/smart-warehouse.yml) | CloudFormation stack: VPC, security groups, EC2 + Elastic IP, RDS PostgreSQL, S3, ECR, Secrets Manager, CloudWatch, GitHub OIDC deploy role |
| [`docker-compose.prod.yml`](docker-compose.prod.yml) | Containers on the instance: `web` (Caddy + UI), `backend`, `keycloak`, `kafka`, `vision`, `planning`. Database is RDS |
| [`Caddyfile`](Caddyfile) | TLS, security headers, `/api/v1/*` → backend, `/planning-api/*` → Planning, SPA fallback |
| [`web/Dockerfile`](web/Dockerfile) | Builds the React UI and bakes it into the Caddy image |
| [`scripts/deploy.sh`](scripts/deploy.sh) | Run on the instance by the CI workflow (via SSM): secrets → Keycloak database and realm → pull → up → health checks |
| [`scripts/backup.sh`](scripts/backup.sh) | Nightly `pg_dump` of both databases + camera images to S3 (systemd timer) |

Local development still uses [`Backend/docker-compose.yml`](../Backend/docker-compose.yml).
