#!/usr/bin/env bash
# Deploys one image tag on the EC2 instance. Runs as root, started by the "Deploy to AWS"
# GitHub workflow through AWS Systems Manager (no SSH): deploy.sh <image-tag>
#
# 1. reads non-secret settings from /opt/smart-warehouse/instance.env (CloudFormation UserData);
# 2. reads DB_PASSWORD and the Keycloak secrets from AWS Secrets Manager (instance IAM role);
# 3. prepares Keycloak: its database on RDS and the production realm file;
# 4. pulls the images from Amazon ECR and (re)starts deploy/docker-compose.prod.yml;
# 5. waits until every container is healthy, then removes unused images.
set -euo pipefail

TAG="${1:?usage: deploy.sh <image-tag>}"
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
COMPOSE_FILE="$HERE/../docker-compose.prod.yml"
REALM_SOURCE="$HERE/../../Backend/keycloak/smart-warehouse-realm.json"
REALM_FILE=/opt/smart-warehouse/keycloak/realm.json

set -a
# shellcheck source=/dev/null
source /opt/smart-warehouse/instance.env
set +a

imds() {
  local token
  token="$(curl -fsS -X PUT http://169.254.169.254/latest/api/token \
    -H 'X-aws-ec2-metadata-token-ttl-seconds: 60')"
  curl -fsS -H "X-aws-ec2-metadata-token: $token" "http://169.254.169.254/latest/meta-data/$1"
}

secret() {
  aws secretsmanager get-secret-value --region "$AWS_REGION" --secret-id "$1" \
    --query SecretString --output text
}

# ARN of a stack secret: from instance.env, or by its generated name "<LogicalId>-..." on an
# instance created before the secret was added to the stack (UserData runs only once).
secret_arn() {
  local from_env="$1" prefix="$2" arns
  if [[ -n "$from_env" ]]; then echo "$from_env"; return; fi
  arns="$(aws secretsmanager list-secrets --region "$AWS_REGION" \
    --filters Key=name,Values="$prefix-" --query 'SecretList[].ARN' --output text)"
  if [[ -z "$arns" || "$arns" == *[[:space:]]* ]]; then
    echo "Expected exactly one secret named $prefix-*, found: ${arns:-none}" >&2
    return 1
  fi
  echo "$arns"
}

# Host name for TLS: a custom domain if APP_DOMAIN is set in instance.env, otherwise
# <public-ip-with-dashes>.sslip.io, which resolves to the Elastic IP without buying a domain.
if [[ -z "${APP_DOMAIN:-}" ]]; then
  public_ip="$(imds public-ipv4)"
  APP_DOMAIN="${public_ip//./-}.sslip.io"
fi

export TAG APP_DOMAIN
DB_PASSWORD="$(secret "$DB_PASSWORD_SECRET_ARN")"
KEYCLOAK_ADMIN_PASSWORD="$(secret "$(secret_arn "${KEYCLOAK_ADMIN_SECRET_ARN:-}" KeycloakAdminSecret)")"
KEYCLOAK_CLIENT_SECRET="$(secret "$(secret_arn "${KEYCLOAK_CLIENT_SECRET_ARN:-}" KeycloakClientSecret)")"
export DB_PASSWORD KEYCLOAK_ADMIN_PASSWORD KEYCLOAK_CLIENT_SECRET

# Keycloak keeps its data in its own database on the same RDS instance.
psql_rds() {
  docker run --rm -e PGPASSWORD="$DB_PASSWORD" -e PGSSLMODE=require postgres:17-alpine \
    psql -h "$DB_HOST" -U "$DB_USER" -d "$DB_NAME" -tAc "$1"
}
if [[ "$(psql_rds "SELECT 1 FROM pg_database WHERE datname = 'keycloak'")" != 1 ]]; then
  echo "Creating database keycloak"
  psql_rds "CREATE DATABASE keycloak"
fi

# Production realm: the repository realm without the demo users (worker/manager/admin with
# the user name as password) and without the demo companies they belong to.
# Keycloak imports it only while the realm does not exist yet. The file holds no secrets:
# the client secret is a placeholder filled from KEYCLOAK_BACKEND_CLIENT_SECRET.
mkdir -p "$(dirname "$REALM_FILE")"
python3 - "$REALM_SOURCE" "$REALM_FILE" <<'PY'
import json, sys
realm = json.load(open(sys.argv[1], encoding="utf-8"))
keep = "smart-warehouse-backend"
realm["clients"] = [c for c in realm.get("clients", []) if c.get("clientId") == keep]
realm["users"] = [u for u in realm.get("users", []) if u.get("serviceAccountClientId") == keep]
realm.pop("organizations", None)
json.dump(realm, open(sys.argv[2], "w", encoding="utf-8"), indent=2)
PY
chmod 644 "$REALM_FILE"

echo "Deploying tag $TAG to https://$APP_DOMAIN"

aws ecr get-login-password --region "$AWS_REGION" \
  | docker login --username AWS --password-stdin "$REGISTRY" >/dev/null

compose() { docker compose -f "$COMPOSE_FILE" "$@"; }

compose pull --quiet
compose up -d --remove-orphans

echo "Waiting for containers to become healthy..."
for _ in $(seq 1 60); do
  unhealthy="$(compose ps --format '{{.Service}} {{.Health}}' | awk '$2 != "healthy" && $2 != "" {print $1}')"
  if [[ -z "$unhealthy" ]]; then
    compose ps
    docker image prune -af >/dev/null
    echo "Deployed $TAG"
    exit 0
  fi
  sleep 10
done

echo "Containers not healthy after 10 minutes: $unhealthy" >&2
compose ps >&2
compose logs --tail 80 $unhealthy >&2 || true
exit 1
