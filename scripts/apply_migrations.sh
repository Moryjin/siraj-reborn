#!/usr/bin/env bash
set -euo pipefail

# Applies strictly numbered Siraj PostgreSQL migrations ([0-9][0-9][0-9][0-9]_*.sql)
# in deterministic ascending order (0001..0999 shared core, 1000..9999 Reborn-only)
# using an RLS-locked tracking table (public.siraj_schema_migrations).
# Explicitly ignores bundled helper scripts (e.g., APPLY_ALL_*.sql) and rollback/ files.
# Each migration file and its tracking insert run inside ONE atomic psql (-1) transaction.
# Does NOT drop tables or delete data.
#
# Usage:
#   DATABASE_URL="postgres://postgres:pass@localhost:5432/siraj" ./scripts/apply_migrations.sh
#   DRY_RUN=1 ./scripts/apply_migrations.sh
#   BASELINE_UPTO=0010 DATABASE_URL="..." ./scripts/apply_migrations.sh
#   DRY_RUN=1 BASELINE_UPTO=0010 ./scripts/apply_migrations.sh

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MIGRATIONS_DIR="${SCRIPT_DIR}/../supabase/migrations"

BASELINE_UPTO="${BASELINE_UPTO:-}"
if [[ -n "${BASELINE_UPTO}" && ! "${BASELINE_UPTO}" =~ ^[0-9]{4}$ ]]; then
  echo "ERROR: BASELINE_UPTO must be a 4-digit migration prefix (e.g. 0010), got '${BASELINE_UPTO}'" >&2
  exit 1
fi

mapfile -t MIGRATION_FILES < <(
  find "${MIGRATIONS_DIR}" -maxdepth 1 -type f -name '[0-9][0-9][0-9][0-9]_*.sql' | LC_ALL=C sort
)

if [[ ${#MIGRATION_FILES[@]} -eq 0 ]]; then
  echo "ERROR: No numbered migration files ([0-9][0-9][0-9][0-9]_*.sql) found in ${MIGRATIONS_DIR}" >&2
  exit 1
fi

if [[ "${DRY_RUN:-0}" == "1" ]]; then
  echo "DRY_RUN=1 — Migrations scheduled in deterministic LC_ALL=C order:"
  for file in "${MIGRATION_FILES[@]}"; do
    base="$(basename "${file}")"
    num="${base%%_*}"
    if [[ -n "${BASELINE_UPTO}" ]] && (( 10#${num} <= 10#${BASELINE_UPTO} )); then
      echo "  - [BASELINE] ${base}"
    else
      echo "  - [APPLY]    ${base}"
    fi
  done
  exit 0
fi

: "${DATABASE_URL:?Set DATABASE_URL before running apply_migrations.sh}"

# Create and lock down tracking table in a single transaction (safe on both Supabase and plain Postgres)
psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -1 -q <<'SQL'
create table if not exists public.siraj_schema_migrations (
  filename text primary key,
  applied_at timestamptz not null default now()
);

alter table public.siraj_schema_migrations enable row level security;
revoke all on table public.siraj_schema_migrations from public;

do $$
begin
  if exists (select 1 from pg_roles where rolname = 'anon') then
    execute 'revoke all on table public.siraj_schema_migrations from anon';
  end if;
  if exists (select 1 from pg_roles where rolname = 'authenticated') then
    execute 'revoke all on table public.siraj_schema_migrations from authenticated';
  end if;
end;
$$;
SQL

APPLIED_COUNT=0
BASELINED_COUNT=0
SKIPPED_COUNT=0

for file in "${MIGRATION_FILES[@]}"; do
  base="$(basename "${file}")"
  num="${base%%_*}"

  already_applied="$(
    psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -At -v fname="${base}" <<'SQL'
select 1 from public.siraj_schema_migrations where filename = :'fname' limit 1;
SQL
  )"

  if [[ "${already_applied}" == "1" ]]; then
    echo "==> Skipping ${base} (already recorded in siraj_schema_migrations)"
    SKIPPED_COUNT=$((SKIPPED_COUNT + 1))
    continue
  fi

  if [[ -n "${BASELINE_UPTO}" ]] && (( 10#${num} <= 10#${BASELINE_UPTO} )); then
    echo "==> Baselining ${base} (recording without executing; <= ${BASELINE_UPTO})"
    psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -1 -q -v fname="${base}" <<'SQL'
insert into public.siraj_schema_migrations (filename)
values (:'fname')
on conflict (filename) do nothing;
SQL
    BASELINED_COUNT=$((BASELINED_COUNT + 1))
    continue
  fi

  echo "==> Applying ${base} (single transaction) ..."
  psql "${DATABASE_URL}" -v ON_ERROR_STOP=1 -1 -v fname="${base}" -f "${file}" -f - <<'SQL'
insert into public.siraj_schema_migrations (filename)
values (:'fname')
on conflict (filename) do nothing;
SQL
  APPLIED_COUNT=$((APPLIED_COUNT + 1))
done

echo "Done: applied=${APPLIED_COUNT}, baselined=${BASELINED_COUNT}, skipped=${SKIPPED_COUNT} (total numbered migrations=${#MIGRATION_FILES[@]})."
