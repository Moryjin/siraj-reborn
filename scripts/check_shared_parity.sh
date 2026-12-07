#!/usr/bin/env bash
set -euo pipefail

# Verifies byte-for-byte SHA-256 parity of all shared security, protocol, database,
# migration, and script files listed in scripts/shared_files.manifest against the
# sister repository (siraj <-> siraj-reborn). Exits non-zero on any missing or drifted file.
#
# Usage:
#   ./scripts/check_shared_parity.sh --peer-dir ../siraj-reborn
#   PEER_REPO_DIR=../siraj ./scripts/check_shared_parity.sh

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
MANIFEST="${SCRIPT_DIR}/shared_files.manifest"
PEER_DIR="${PEER_REPO_DIR:-}"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --peer-dir)
      PEER_DIR="${2:-}"
      shift 2
      ;;
    --manifest)
      MANIFEST="${2:-}"
      shift 2
      ;;
    -h|--help)
      echo "Usage: $0 --peer-dir <path-to-sister-repo> [--manifest <path>]"
      exit 0
      ;;
    *)
      echo "ERROR: Unknown argument '$1'" >&2
      exit 2
      ;;
  esac
done

if [[ -z "${PEER_DIR}" || ! -d "${PEER_DIR}" ]]; then
  echo "ERROR: Pass an existing sister repository directory via --peer-dir <path> or PEER_REPO_DIR." >&2
  exit 2
fi

if [[ ! -f "${MANIFEST}" ]]; then
  echo "ERROR: Manifest not found at ${MANIFEST}" >&2
  exit 2
fi

hash_file() {
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$1" | awk '{print $1}'
  else
    shasum -a 256 "$1" | awk '{print $1}'
  fi
}

CHECKED=0
FAILED=0

while IFS= read -r raw_line || [[ -n "${raw_line}" ]]; do
  # Trim CR and whitespace; ignore comments and blank lines
  line="${raw_line%$'\r'}"
  line="${line#"${line%%[![:space:]]*}"}"
  line="${line%"${line##*[![:space:]]}"}"
  if [[ -z "${line}" || "${line}" == \#* ]]; then
    continue
  fi

  local_file="${REPO_ROOT}/${line}"
  peer_file="${PEER_DIR}/${line}"
  CHECKED=$((CHECKED + 1))

  if [[ ! -f "${local_file}" ]]; then
    echo "[MISSING LOCAL] ${line}" >&2
    FAILED=$((FAILED + 1))
    continue
  fi

  if [[ ! -f "${peer_file}" ]]; then
    echo "[MISSING PEER]  ${line}" >&2
    FAILED=$((FAILED + 1))
    continue
  fi

  h_local="$(hash_file "${local_file}")"
  h_peer="$(hash_file "${peer_file}")"

  if [[ "${h_local}" != "${h_peer}" ]]; then
    echo "[DRIFT] ${line}" >&2
    echo "        local: ${h_local}" >&2
    echo "        peer:  ${h_peer}" >&2
    diff -u "${local_file}" "${peer_file}" | head -n 40 >&2 || true
    FAILED=$((FAILED + 1))
  else
    echo "[OK]    ${line}"
  fi
done < "${MANIFEST}"

echo "Parity summary: checked=${CHECKED}, failed=${FAILED}."

if [[ "${CHECKED}" -eq 0 ]]; then
  echo "ERROR: Manifest contained zero entries." >&2
  exit 2
fi

if [[ "${FAILED}" -gt 0 ]]; then
  echo "ERROR: Shared-code parity check FAILED (${FAILED} file(s) diverged or missing)." >&2
  echo "Sync the shared file(s) between Moryjin/siraj and Moryjin/siraj-reborn before merging." >&2
  exit 1
fi
