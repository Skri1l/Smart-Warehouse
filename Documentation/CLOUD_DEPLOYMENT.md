# Cloud deployment (AWS)

The hosted Smart Warehouse stack ([ADR-0011](adr/0011-hosted-server-deployment.md), provider choice in [ADR-0013](adr/0013-aws-as-hosting-provider.md)): what runs where, how to reproduce it from zero, how to check it, and how to remove it.

| | |
|---|---|
| Public URL (`AppUrl`) | <https://3-73-179-104.sslip.io/> (Elastic IP `3.73.179.104`) |
| API docs (Swagger UI) | <https://3-73-179-104.sslip.io/docs>: sign in with `POST /auth/register` → `POST /auth/login` → *Authorize* |
| Region | `eu-central-1` (Frankfurt) |
| Infrastructure as code | [`deploy/aws/smart-warehouse.yml`](../deploy/aws/smart-warehouse.yml) (CloudFormation, one stack) |
| Runtime | [`deploy/docker-compose.prod.yml`](../deploy/docker-compose.prod.yml), [`deploy/Caddyfile`](../deploy/Caddyfile) |
| Delivery | [`.github/workflows/deploy-aws.yml`](../.github/workflows/deploy-aws.yml) ([CI_CD.md](CI_CD.md)) |

## Architecture

```mermaid
flowchart TB
    user["Browser / shelf device"]
    gha["GitHub Actions<br/>Deploy to AWS"]

    subgraph aws["AWS eu-central-1"]
        subgraph vpc["VPC 10.20.0.0/16"]
            subgraph pub["Public subnet 10.20.1.0/24 · SG web: 80, 443 in, no SSH"]
                subgraph ec2["EC2 c7i-flex.large + Elastic IP · Docker Compose"]
                    web["web<br/>Caddy + React UI, TLS"]
                    backend["backend<br/>Spring Boot"]
                    keycloak["keycloak<br/>identity provider"]
                    vision["vision<br/>YOLO-World"]
                    planning["planning<br/>purchase forecast"]
                end
            end
            subgraph priv["Private subnets 10.20.11/12.0/24 · SG db: 5432 only from SG web"]
                rds[("RDS PostgreSQL 17<br/>db.t4g.micro, encrypted<br/>databases: app, keycloak")]
            end
        end
        ecr["Amazon ECR<br/>4 repositories"]
        ssm["AWS Systems Manager"]
        sm["Secrets Manager<br/>DB password, Keycloak secrets"]
        cw["CloudWatch Logs"]
        s3[("S3 backups<br/>14-day expiry")]
        iam["IAM role via GitHub OIDC<br/>1 h credentials"]
    end

    user -- "HTTPS 443<br/>(HTTP 80 → redirect)" --> web
    web -- "/api/v1/*" --> backend
    web -- "/planning-api/*" --> planning
    planning -- "user's token" --> backend
    backend --> vision
    backend -- "login, registration, JWKS" --> keycloak
    keycloak -- "5432, TLS" --> rds
    backend -- "5432, TLS" --> rds

    gha -- OIDC --> iam
    gha -- "docker push" --> ecr
    gha -- "ssm:SendCommand" --> ssm
    ssm -- "deploy.sh &lt;sha&gt;" --> ec2
    ec2 -- "docker pull" --> ecr
    ec2 -- "GetSecretValue" --> sm
    ec2 -- "awslogs" --> cw
    ec2 -- "nightly pg_dump + images" --> s3
```

- **Single entry point.** Only the `web` container publishes ports. Caddy terminates TLS with an automatic Let's Encrypt certificate and serves the UI. It forwards `/api/v1/*` to the backend with the prefix stripped, which also covers device uploads, and `/planning-api/*` to Planning. Backend, Keycloak, vision and Planning are reachable only on the Docker network.
- **Planning has no account of its own.** The *Purchasing* page uploads the order file to `/planning-api/planning`; Planning takes the user's token from the `SW_SESSION` cookie (or `Authorization: Bearer`) and calls the backend with it, so only a `MANAGER` or `ADMIN` can run a plan.
- **Database is managed.** Amazon RDS replaces the PostgreSQL container used in development. It sits in private subnets without an internet route and accepts connections only from the instance's security group, over TLS (`sslmode=require`).
- **Identity provider inside.** Keycloak ([KEYCLOAK.md](KEYCLOAK.md)) runs as a container next to the backend and is not published. The backend exchanges credentials for Keycloak tokens (`POST /auth/login`), creates users (`POST /auth/register`) and checks token signatures against the realm keys, all over the internal network. Keycloak stores users and roles in its own `keycloak` database on the same RDS instance.
- **No SSH.** Port 22 is closed. Administration goes through **SSM Session Manager**, and deployments through **SSM Run Command**.
- **Host name without buying a domain.** `<ip-with-dashes>.sslip.io` resolves to the Elastic IP, so Let's Encrypt can issue a real certificate. A custom domain is a stack parameter.

## Deployed resources

Every resource below is created by the one CloudFormation stack and removed with it.

| Resource | AWS type | Purpose | Managed service |
|---|---|---|---|
| VPC, Internet Gateway, route table, 1 public + 2 private subnets | `AWS::EC2::VPC` … | Isolated network; DB subnets have no internet route | |
| Security group `smart-warehouse-web` | `AWS::EC2::SecurityGroup` | Inbound TCP 80, 443 from anywhere; outbound all | |
| Security group `smart-warehouse-db` | `AWS::EC2::SecurityGroup` | Inbound TCP 5432 only from `smart-warehouse-web`; no outbound | |
| EC2 instance `smart-warehouse-app` (c7i-flex.large, AL2023, 30 GB gp3 encrypted) | `AWS::EC2::Instance` | Docker Compose stack: web, backend, Keycloak, vision, Planning | |
| Elastic IP | `AWS::EC2::EIP` | Stable public address for the URL and the shelves | |
| RDS PostgreSQL 17 `smart-warehouse-db` (db.t4g.micro, 20 GB gp3, encrypted, 1-day automated backups) | `AWS::RDS::DBInstance` | Application database | ✅ |
| S3 bucket `smart-warehouse-backups-<account>-<region>` (private, encrypted, 14-day expiry) | `AWS::S3::Bucket` | Nightly `pg_dump` and camera-image archives | ✅ |
| ECR repositories `smart-warehouse-backend`, `-vision`, `-web`, `-planning` (scan on push, keep last 10) | `AWS::ECR::Repository` | Container images built by CI | ✅ |
| Secrets `DbPasswordSecret-…`, `KeycloakAdminSecret-…`, `KeycloakClientSecret-…` (names generated by CloudFormation, so a re-created stack never collides with secrets still in their 7-day deletion window) | `AWS::SecretsManager::Secret` | Generated secrets, read at deploy time | ✅ |
| Log group `/smart-warehouse/prod` (14 days) | `AWS::Logs::LogGroup` | stdout/stderr of all containers | ✅ |
| CloudWatch alarm (auto-recovery) | `AWS::CloudWatch::Alarm` | Recovers the instance on hardware failure | ✅ |
| IAM role + instance profile for EC2 | `AWS::IAM::Role` | SSM agent, ECR pull, the three secrets, the bucket, the log group | |
| GitHub OIDC provider + IAM role `smart-warehouse-github-deploy` | `AWS::IAM::OIDCProvider`, `AWS::IAM::Role` | CI pushes to the 4 ECR repos and runs commands on this one instance only | |
| Budget `smart-warehouse-monthly` (optional) | `AWS::Budgets::Budget` | E-mail when spending passes 80 % of USD 20 | |

## Network and security settings

| Rule | Value |
|---|---|
| Open to the internet | TCP **80** (redirect to HTTPS, ACME challenge) and TCP **443** on the instance. Nothing else. |
| SSH (22) | closed. Use `aws ssm start-session --target <InstanceId>` or *EC2 → Connect → Session Manager*. |
| Database 5432 | only from the `web` security group; RDS `PubliclyAccessible: false`, no internet route |
| Backend 8080, Keycloak 8080/9000, vision 8000, Planning 8081 | not published, Docker network only; the Keycloak admin console is not reachable from the internet |
| TLS | Let's Encrypt via Caddy, HSTS, HTTP→HTTPS 308 redirect |
| Instance metadata | IMDSv2 only (Amazon Linux 2023 default) |
| Encryption at rest | EBS, RDS, S3 (SSE), Secrets Manager (KMS) |
| Application auth | Keycloak access tokens (JWT, RS256, 15 min) on every endpoint except login/register and API docs (`SecurityConfig`). The production realm has no demo users: accounts come only from `POST /auth/register` (role `WORKER`) |

## Secrets and configuration

- **Database password and Keycloak secrets.** CloudFormation generates the RDS password, the Keycloak admin password and the secret of the Keycloak client `smart-warehouse-backend` in **AWS Secrets Manager**. RDS gets its password through a dynamic reference, so nobody types or sees it. On each deploy, [`deploy.sh`](../deploy/scripts/deploy.sh) reads the secrets with the instance role and passes them to the containers as **environment variables**. They are not written to a file on disk or to git.
- **Keycloak realm.** `deploy.sh` builds the production realm from [`Backend/keycloak/smart-warehouse-realm.json`](../Backend/keycloak/smart-warehouse-realm.json): it removes the demo users (`worker`, `manager`, `admin` with the user name as password) and the Planning client: Planning calls the backend with the signed-in user's token and needs no client of its own. The client secret stays a placeholder, filled from the environment. Keycloak imports the realm on its first start only.
- **Non-secret settings.** These are the region, registry, DB host and secret ARNs. They are written by the stack to `/opt/smart-warehouse/instance.env` on the instance, mode 600.
- **CI to AWS.** GitHub OIDC, no access keys. GitHub stores only three non-secret **variables**.

## Deploy from zero (step by step)

Takes about 30 minutes, mostly waiting for RDS and the first image build. You need an AWS account and admin access to the GitHub repository. AWS CLI is optional: every step can be done in the console.

1. **Create the stack.**
   - Console: *CloudFormation → Create stack → With new resources → Upload a template file* → [`deploy/aws/smart-warehouse.yml`](../deploy/aws/smart-warehouse.yml). Stack name `smart-warehouse`, region **eu-central-1**.
   - Parameters: keep the defaults. Optionally set `BudgetEmail`. If the account already has a GitHub OIDC provider, set `CreateGitHubOidcProvider=false`.
   - Tick *I acknowledge that AWS CloudFormation might create IAM resources with custom names* → *Submit*.
   - CLI alternative:
     ```bash
     aws cloudformation deploy --region eu-central-1 --stack-name smart-warehouse \
       --template-file deploy/aws/smart-warehouse.yml --capabilities CAPABILITY_NAMED_IAM \
       --parameter-overrides BudgetEmail=you@example.com
     ```
   - Wait for `CREATE_COMPLETE`, about 10–15 minutes.
2. **Copy the outputs.** From the *Outputs* tab, add three repository variables in GitHub under *Settings → Secrets and variables → Actions → Variables*:
   - `AWS_REGION` = `Region`
   - `AWS_DEPLOY_ROLE_ARN` = `DeployRoleArn`
   - `AWS_INSTANCE_ID` = `InstanceId`
3. **Create the GitHub environment.** *Settings → Environments → New environment* `production`. Under *Deployment branches and tags*, choose *Selected branches and tags* and add `main`. The AWS role trusts only jobs in this environment, so this rule decides which branches can deploy. To test a deployment from a feature branch, add that branch temporarily.
4. **Deploy.** *Actions → Deploy to AWS → Run workflow* on `main`, or merge to `main`. The first run takes about 20–25 minutes because of the vision image. Later runs reuse the ECR layer cache.
5. **Open the URL.** The `production` environment and the stack output `AppUrl` show `https://<ip-with-dashes>.sslip.io`. The certificate is issued on the first request, which takes a few seconds.
6. **Create the first user.** Each company starts with an organization and an `ADMIN` user created in Keycloak ([KEYCLOAK.md](KEYCLOAK.md)). Workers call `POST /auth/register` with the company alias and wait until that admin assigns a role. Open `<AppUrl>/docs`, call `POST /auth/login`, press *Authorize* and paste the `accessToken`. Shelves are pointed at `<AppUrl>/api/v1` with their device key ([Device/USER_GUIDE.md](../Device/USER_GUIDE.md)).

**Stack created before Planning was added?** Update it once, before the first deploy that contains Planning, so the `smart-warehouse-planning` ECR repository exists and the CI role may push to it. The instance is not replaced:

```bash
aws cloudformation deploy --region eu-central-1 --stack-name smart-warehouse \
  --template-file deploy/aws/smart-warehouse.yml --capabilities CAPABILITY_NAMED_IAM
```

To redeploy manually or roll back, run the workflow on the wanted commit. Alternatively, open a Session Manager shell on the instance and run:

```bash
sudo bash -c 'cd /opt/smart-warehouse/repo && git fetch --depth 1 origin <sha> && git checkout -f <sha> && bash deploy/scripts/deploy.sh <sha>'
```

## How to verify

| Check | How |
|---|---|
| App is up over HTTPS | open `<AppUrl>`; `curl -I <AppUrl>` → `200`, header `strict-transport-security` |
| HTTP redirects to HTTPS | `curl -I http://<host>/` → `308` |
| API is behind auth | `curl -i <AppUrl>/api/v1/products` → `401`; with a token from `/auth/login` → `200` |
| Only 80/443 open | *EC2 → Security Groups → smart-warehouse-web → Inbound rules*; `nc -zv <ip> 22` fails |
| DB not reachable from outside | RDS → *Connectivity*: Publicly accessible **No**; `smart-warehouse-db` SG source = `smart-warehouse-web` |
| Secrets not in code | Secrets Manager shows the three secrets; the repository has only `.env.example` placeholders; *EC2 → instance → User data* contains ARNs, not values |
| Logs | *CloudWatch → Log groups → /smart-warehouse/prod*: one stream per container |
| Sign-in goes through Keycloak | `POST <AppUrl>/api/v1/auth/register`, then `POST /auth/login` returns an `accessToken` whose `iss` is `http://keycloak:8080/realms/smart-warehouse` (decode it at jwt.io); demo users such as `admin`/`admin` get `401` |
| Keycloak is internal | `curl -i <AppUrl>/realms/smart-warehouse` returns the web UI or `404`, never Keycloak; Session Manager: `sudo docker compose -f /opt/smart-warehouse/repo/deploy/docker-compose.prod.yml ps keycloak` shows it healthy with no published ports |
| Backups | *S3 → smart-warehouse-backups-…* → `db/`, `keycloak/` and `images/` after 02:30 UTC; or run now: `sudo systemctl start smart-warehouse-backup` |
| Containers healthy | Session Manager: `sudo docker compose -f /opt/smart-warehouse/repo/deploy/docker-compose.prod.yml ps` |
| Deployment history | GitHub → *Deployments → production*; ECR images tagged with commit SHAs |

## Cost and teardown

Runs on the AWS Free plan credits. The approximate cost of keeping it up during the review:

| Item | ~USD per day |
|---|---|
| EC2 c7i-flex.large | 2.30 |
| RDS db.t4g.micro + 20 GB | 0.45 |
| Public IPv4 (Elastic IP) | 0.12 |
| EBS 30 GB, ECR ~6 GB, Secrets Manager, S3, CloudWatch | 0.15 |
| **Total** | **≈ 3** (≈ USD 90 per month, paid from credits) |

To save credits outside the review window, stop the EC2 instance and the RDS database. Stopped RDS restarts by itself after 7 days, and the Elastic IP is still billed while the instance is stopped.

**Remove everything after the review:**

1. Empty the backup bucket. Console: *S3 → bucket → Empty*. CLI: `aws s3 rm s3://<BackupBucketName> --recursive`.
2. Delete the stack: *CloudFormation → smart-warehouse → Delete*, or `aws cloudformation delete-stack --stack-name smart-warehouse`. This removes the instance, EIP, RDS (no final snapshot), ECR repositories with their images, secrets, log group, roles and network.
3. Check *Billing → Bills* the next day. No smart-warehouse resources should remain. Secrets Manager keeps deleted secrets for 7 days at no charge.

## Known limitations

- One instance, no load balancer or autoscaling: diploma-scale load; companies are isolated in one database by `company_alias` ([ADR-0011](adr/0011-hosted-server-deployment.md)).
- If the instance is down, shelves keep photos in their outbox ([ADR-0009](adr/0009-device-transport-http-with-outbox.md)) and upload them later.
- `POST /auth/register` is open, but a new account gets no role and sees no data until the admin of its company approves it.
- Keycloak and Planning share the 4 GB instance with vision and the backend (memory limits 1 GB each for backend and Keycloak, 2.5 GB for vision, 384 MB for Planning, plus 2 GB swap).
