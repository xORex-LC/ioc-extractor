#!/usr/bin/env bash
set -Eeuo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/../.." >/dev/null 2>&1 && pwd)"
DATA_DIR="${DEPENDENCY_CHECK_DATA:-}"
COMMAND="${1:-}"

usage() {
  echo "Usage: tools/ci/dependency-security.sh update|scan|report"
}

case "${COMMAND}" in
  -h|--help) usage; exit 0 ;;
  update|scan|report) : ;;
  *) usage >&2; exit 2 ;;
esac

if [[ "${COMMAND}" == report ]]; then
  for report in \
      "${REPO_ROOT}/target/dependency-check-report.html" \
      "${REPO_ROOT}/target/dependency-check-report.json"; do
    [[ ! -f "${report}" ]] || printf '%s\n' "${report}"
  done
  if [[ -d "${REPO_ROOT}/target/consumer-security" ]]; then
    find "${REPO_ROOT}/target/consumer-security" -maxdepth 1 -type f -print | sort
  fi
  exit 0
fi

cd "${REPO_ROOT}"

COMMON_ARGS=(
  -DassemblyAnalyzerEnabled=false
  -DossindexAnalyzerEnabled=false
)
if [[ -n "${DATA_DIR}" ]]; then
  COMMON_ARGS+=( -DdataDirectory="${DATA_DIR}" )
fi

if [[ "${COMMAND}" == update ]]; then
  [[ -n "${NVD_API_KEY:-}" ]] || {
    echo "NVD_API_KEY is required for update (the value is never printed)" >&2
    exit 1
  }
  [[ -z "${DATA_DIR}" ]] || mkdir -p -- "${DATA_DIR}"
  exec ./mvnw -B -ntp dependency-check:update-only \
    "${COMMON_ARGS[@]}" \
    -DnvdApiKeyEnvironmentVariable=NVD_API_KEY
fi

# Analysis uses the existing advisory database. Maven may resolve dependencies.
if [[ -n "${DATA_DIR}" && ! -f "${DATA_DIR}/odc.mv.db" ]]; then
  echo "Dependency-Check database is missing in ${DATA_DIR}; run 'make security-update' first" >&2
  exit 1
fi
if [[ -n "${DATA_DIR}" ]]; then
  # The consumer scan invokes Maven from a temporary project.
  COMMON_ARGS[-1]="-DdataDirectory=$(realpath -- "${DATA_DIR}")"
fi
SCAN_ARGS=("${COMMON_ARGS[@]}" -DautoUpdate=false '-Dformats=HTML,JSON' -DfailBuildOnCVSS=7.0)
status=0
./mvnw -B -ntp dependency-check:aggregate "${SCAN_ARGS[@]}" || status=1
python3 -B tools/ci/consumer-security.py target/consumer-security "${SCAN_ARGS[@]}" || status=1
exit "${status}"
