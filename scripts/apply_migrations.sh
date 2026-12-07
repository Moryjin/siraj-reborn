#!/usr/bin/env bash
set -euo pipefail

# Applies all Siraj PostgreSQL migrations (0001 -> 0009) in strict order.
# Usage: DATABASE_URL="postgres://postgres:pass@localhost:5432/siraj" ./scripts/apply_migrations.sh

: "${DATABASE_URL:?Set DATABASE_URL before running apply_migrations.sh}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MIGRATIONS_DIR="${SCRIPT_DIR}/../supabase/migrations"

for file in $(ls "${MIGRATIONS_DIR}"/*.sql | sort); do
  echo "==> Applying $(basename "${file}") ..."
  psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -f "${file}"
done

echo "✅ All Siraj migrations (0001..0009) applied successfully."
