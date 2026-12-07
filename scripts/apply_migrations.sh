#!/usr/bin/env bash
set -euo pipefail

# Applies strictly numbered Siraj PostgreSQL migrations ([0-9][0-9][0-9][0-9]_*.sql)
# in deterministic ascending order using an idempotent tracking table.
# Explicitly ignores bundled helper scripts (e.g., APPLY_ALL_*.sql) and rollback/ files.
# Does NOT drop tables or delete data.
#
# Usage:
#   DATABASE_URL="postgres://postgres:pass@localhost:5432/siraj" ./scripts/apply_migrations.sh
#   DRY_RUN=1 ./scripts/apply_migrations.sh

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MIGRATIONS_DIR="${SCRIPT_DIR}/../supabase/migrations"

mapfile -t MIGRATION_FILES < <(
  find "${MIGRATIONS_DIR}" -maxdepth 1 -type f -name '[0-9][0-9][0-9][0-9]_*.sql' | LC_ALL=C sort
)

if [[ ${#MIGRATION_FILES[@]} -eq 0 ]]; then
  echo "ERROR: No numbered migration files ([0-9][0-9][0-9][0-9]_*.sql) found in ${MIGRATIONS_DIR}" >&2
  exit 1
fi

if [[ "${DRY_RUN:-0}" == "1" ]]; then
  echo "DRY_RUN=1 — Migrations scheduled in order:"
  for file in "${MIGRATION_FILES[@]}"; do
    echo "  - $(basename "${file}")"
  done
  exit 0
fi

: "${DATABASE_URL:?Set DATABASE_URL before running apply_migrations.sh}"

psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -q <<'SQL'
create table if not exists public.siraj_schema_migrations (
  filename text primary key,
  applied_at timestamptz not null default now()
);
SQL

APPLIED_COUNT=0
SKIPPED_COUNT=0

for file in "${MIGRATION_FILES[@]}"; do
  base="$(basename "${file}")"
  already_applied="$(psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -At -v fname="${base}" -c "select 1 from public.siraj_schema_migrations where filename = :'fname' limit 1;")"
  if [[ "${already_applied}" == "1" ]]; then
    echo "==> Skipping ${base} (already recorded in siraj_schema_migrations)"
    SKIPPED_COUNT=$((SKIPPED_COUNT + 1))
    continue
  fi

  echo "==> Applying ${base} ..."
  psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -f "${file}"
  psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -q -v fname="${base}" -c "insert into public.siraj_schema_migrations (filename) values (:'fname') on conflict (filename) do nothing;"
  APPLIED_COUNT=$((APPLIED_COUNT + 1))
done

echo "Done: applied=${APPLIED_COUNT}, skipped=${SKIPPED_COUNT} (total numbered migrations=${#MIGRATION_FILES[@]})."
