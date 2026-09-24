#!/bin/bash
set -e

echo "Creating databases: organization_db, booking_db, clinical_db, platform_db, vector_db..."

# Kết nối đến database mặc định (postgres) để tạo các database khác
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "postgres" <<-EOSQL
    CREATE DATABASE organization_db;
    CREATE DATABASE booking_db;
    CREATE DATABASE clinical_db;
    CREATE DATABASE platform_db;
    CREATE DATABASE vector_db;
EOSQL

echo "All databases created successfully!"

# ---------------------------------------------------------------------------
# Quartz JobStore schema - applied to every service DB. Deadlines live in the owning service own DB so they
# survive a restart; init-quartz.sql is idempotent and safe to re-run.
#
# Mounted at /opt/db-init, not /docker-entrypoint-initdb.d, so Postgres does not also run it
# on the default database.
# ---------------------------------------------------------------------------
QUARTZ_SCHEMA="/opt/db-init/init-quartz.sql"
[ -f "$QUARTZ_SCHEMA" ] || QUARTZ_SCHEMA="$(dirname "$0")/init-quartz.sql"

if [ -f "$QUARTZ_SCHEMA" ]; then
    for db in organization_db booking_db clinical_db platform_db; do
        echo "Applying Quartz JobStore schema to ${db}..."
        psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$db" -f "$QUARTZ_SCHEMA"
    done
    echo "Quartz schema applied successfully!"
else
    echo "WARNING: ${QUARTZ_SCHEMA} not found - saga deadlines will NOT be persistent!"
fi
