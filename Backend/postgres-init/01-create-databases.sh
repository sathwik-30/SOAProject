#!/bin/sh
set -eu
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
  SELECT 'CREATE DATABASE parkgrid_billing'
  WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'parkgrid_billing')\gexec
EOSQL
