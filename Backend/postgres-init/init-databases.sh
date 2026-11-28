#!/bin/sh
set -e

create_db_if_not_exists() {
  db_name="$1"
  if [ -n "$db_name" ]; then
    echo "Ensuring PostgreSQL database '$db_name' exists..."
    psql -v ON_ERROR_STOP=1 -v db="$db_name" --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
      SELECT 'CREATE DATABASE ' || quote_ident(:'db')
      WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = :'db')\gexec
EOSQL
  fi
}

create_db_if_not_exists "${AUTH_DB_NAME:-SOA-AUTH}"
create_db_if_not_exists "${CONTENT_DB_NAME:-SOA-CONTENT}"
create_db_if_not_exists "${ACCESS_DB_NAME:-SOA-ACCESS}"
create_db_if_not_exists "${USAGE_DB_NAME:-SOA-USAGE}"
