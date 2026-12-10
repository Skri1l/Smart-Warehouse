#!/usr/bin/env bash
# Nightly backup to Amazon S3 (ADR-0011 "data safety"). Started by the systemd timer
# smart-warehouse-backup.timer that CloudFormation UserData installs on the instance.
#
#   s3://<bucket>/db/<date>.sql.gz        pg_dump of the application database (RDS)
#   s3://<bucket>/keycloak/<date>.sql.gz  pg_dump of the Keycloak database (users, roles)
#   s3://<bucket>/images/<date>.tar.gz    camera images volume
#
# The bucket expires objects after 14 days (lifecycle rule in the stack), so backups
# do not accumulate cost. RDS also keeps its own automated snapshot (1 day).
set -euo pipefail

set -a
# shellcheck source=/dev/null
source /opt/smart-warehouse/instance.env
set +a

stamp="$(date -u +%Y-%m-%dT%H%M%SZ)"
password="$(aws secretsmanager get-secret-value --region "$AWS_REGION" \
  --secret-id "$DB_PASSWORD_SECRET_ARN" --query SecretString --output text)"

dump() {
  docker run --rm -e PGPASSWORD="$password" -e PGSSLMODE=require postgres:17-alpine \
    pg_dump -h "$DB_HOST" -U "$DB_USER" -d "$1" --no-owner \
    | gzip | aws s3 cp - "s3://$BACKUP_BUCKET/$2/$stamp.sql.gz" --region "$AWS_REGION"
}
dump "$DB_NAME" db
dump keycloak keycloak

docker run --rm -v smart-warehouse_camera_images:/data:ro alpine:3.20 \
  tar -czf - -C /data . \
  | aws s3 cp - "s3://$BACKUP_BUCKET/images/$stamp.tar.gz" --region "$AWS_REGION"

echo "Backup $stamp uploaded to s3://$BACKUP_BUCKET"
