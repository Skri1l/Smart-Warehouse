#!/usr/bin/env bash
# Deploys one image tag on the EC2 instance. Runs as root, started by the "Deploy to AWS"
# GitHub workflow through AWS Systems Manager (no SSH): deploy.sh <image-tag>
#
# 1. reads non-secret settings from /opt/smart-warehouse/instance.env (CloudFormation UserData);
# 2. reads DB_PASSWORD and JWT_SECRET from AWS Secrets Manager (instance IAM role);
# 3. pulls the images from Amazon ECR and (re)starts deploy/docker-compose.prod.yml;
# 4. waits until every container is healthy, then removes unused images.
set -euo pipefail

TAG="${1:?usage: deploy.sh <image-tag>}"
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
COMPOSE_FILE="$HERE/../docker-compose.prod.yml"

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

# Host name for TLS: a custom domain if APP_DOMAIN is set in instance.env, otherwise
# <public-ip-with-dashes>.sslip.io, which resolves to the Elastic IP without buying a domain.
if [[ -z "${APP_DOMAIN:-}" ]]; then
  public_ip="$(imds public-ipv4)"
  APP_DOMAIN="${public_ip//./-}.sslip.io"
fi

export TAG APP_DOMAIN
DB_PASSWORD="$(secret "$DB_PASSWORD_SECRET_ARN")"
JWT_SECRET="$(secret "$JWT_SECRET_ARN")"
export DB_PASSWORD JWT_SECRET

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
