#!/usr/bin/env bash
set -Eeuo pipefail

: "${DB_USERNAME:?DB_USERNAME is required}"
: "${DB_PASSWORD:?DB_PASSWORD is required}"
: "${POSTGRES_DB:?POSTGRES_DB is required}"

if [[ "$DB_USERNAME" == "$POSTGRES_USER" ]]; then
    echo "DB_USERNAME must differ from the PostgreSQL bootstrap user" >&2
    exit 1
fi

psql \
    --username "$POSTGRES_USER" \
    --dbname "$POSTGRES_DB" \
    --set=app_user="$DB_USERNAME" \
    --set=app_password="$DB_PASSWORD" \
    --set=app_database="$POSTGRES_DB" \
    --set=ON_ERROR_STOP=1 <<'SQL'
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_password';
ALTER DATABASE :"app_database" OWNER TO :"app_user";
CREATE EXTENSION IF NOT EXISTS vector;
SQL
