#!/usr/bin/env bash
# Builds the current checkout as an ordinary user, then delegates only the
# privileged activation/rollback phase to deploy-local-root.sh.
set -Eeuo pipefail

PREFIX="/srv/ioc-extractor"
PORT="8081"
ALLOW_DIRTY="false"
RELEASE_RETENTION="5"
BACKUP_RETENTION="5"
HEALTH_ATTEMPTS="15"
HEALTH_INTERVAL="2"

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." >/dev/null 2>&1 && pwd)"

log() { printf '\033[1;34m[deploy]\033[0m %s\n' "$*"; }
die() { printf '\033[1;31m[error]\033[0m %s\n' "$*" >&2; exit 1; }

source_paths() {
  local path parent
  git ls-files --cached --others --exclude-standard -z | LC_ALL=C sort -zu \
    | while IFS= read -r -d '' path; do
      parent="${path}"
      while [[ "${parent}" == */* ]]; do
        parent="${parent%/*}"
        [[ ! -L "${parent}" ]] || die 'source input has a symlink ancestor'
      done
      if [[ -L "${path}" || -f "${path}" ]]; then
        printf '%s\0' "${path}"
      elif [[ -e "${path}" && ! -d "${path}" ]]; then
        die 'source snapshot contains a non-regular input'
      fi
    done
}

# Hash path, type, mode and bytes independently of timestamps, ownership and hard links.
source_archive() {
  # Maven resource copying treats a missing destination as having timestamp zero.
  tar --format=gnu --owner=0 --group=0 --numeric-owner --mtime=@946684800 \
    --hard-dereference --no-recursion --null -T "$1" -cf -
}

verify_checkout() {
  local head status digest
  head="$(git rev-parse --verify HEAD)" || return 1
  status="$(git status --porcelain --untracked-files=all)" || return 1
  [[ "${head}" == "${COMMIT}" && "${status}" == "${INITIAL_WORKTREE_STATUS}" ]] || return 1
  git ls-files --stage -z > "${DEPLOY_WORK}/current-index" || return 1
  cmp -s "${DEPLOY_WORK}/index" "${DEPLOY_WORK}/current-index" || return 1
  source_paths > "${DEPLOY_WORK}/current-files" || return 1
  cmp -s "${DEPLOY_WORK}/files" "${DEPLOY_WORK}/current-files" || return 1
  digest="$(source_archive "${DEPLOY_WORK}/files" | sha256sum | cut -d' ' -f1)" || return 1
  [[ "${digest}" == "${SOURCE_SHA256}" ]]
}

usage() {
  printf '%s\n' \
    'Usage:' \
    '  ./packaging/deploy-local.sh [--prefix DIR] [--port PORT] [--allow-dirty]' \
    '      [--release-retention N] [--backup-retention N]' \
    '      [--health-attempts N] [--health-interval SECONDS]' \
    '' \
    'Runs the full Maven verify gate, builds the current checkout, then performs' \
    'an atomic local deployment with SQLite backup, health gate and rollback.'
  exit 0
}

# Usage:
#   ./packaging/deploy-local.sh [--prefix DIR] [--port PORT] [--allow-dirty]
#       [--release-retention N] [--backup-retention N]
#       [--health-attempts N] [--health-interval SECONDS]
#
# The full Maven verify gate always runs. A dirty checkout is rejected unless
# --allow-dirty is explicit; dirty releases carry a timestamped identity.
while [[ $# -gt 0 ]]; do
  case "$1" in
    --prefix) PREFIX="${2:?}"; shift 2 ;;
    --port) PORT="${2:?}"; shift 2 ;;
    --allow-dirty) ALLOW_DIRTY="true"; shift ;;
    --release-retention) RELEASE_RETENTION="${2:?}"; shift 2 ;;
    --backup-retention) BACKUP_RETENTION="${2:?}"; shift 2 ;;
    --health-attempts) HEALTH_ATTEMPTS="${2:?}"; shift 2 ;;
    --health-interval) HEALTH_INTERVAL="${2:?}"; shift 2 ;;
    -h|--help) usage ;;
    *) die "unknown argument: $1" ;;
  esac
done

[[ "${EUID}" -ne 0 ]] || die "run this script as your ordinary user; it invokes sudo only for activation"
[[ "${PREFIX}" == /* && "${PREFIX}" != "/" ]] || die "prefix must be an absolute non-root path"
[[ "${PORT}" =~ ^[0-9]+$ && "${PORT}" -ge 1 && "${PORT}" -le 65535 ]] || die "invalid port: ${PORT}"
for value in "${RELEASE_RETENTION}" "${BACKUP_RETENTION}" "${HEALTH_ATTEMPTS}" "${HEALTH_INTERVAL}"; do
  [[ "${value}" =~ ^[1-9][0-9]*$ ]] || die "retention/time values must be positive integers"
done
for command in cmp cut find flock git grep mktemp realpath sha256sum sort sudo tar; do
  command -v "${command}" >/dev/null 2>&1 || die "required command not found: ${command}"
done

if [[ -n "${JAVA_HOME:-}" ]]; then
  BUILD_JAVA="${JAVA_HOME}/bin/java"
  [[ -x "${BUILD_JAVA}" ]] || die "JAVA_HOME does not contain an executable bin/java: ${JAVA_HOME}"
else
  BUILD_JAVA="$(command -v java 2>/dev/null || true)"
  [[ -n "${BUILD_JAVA}" ]] || die "JDK 21+ is required; java was not found"
fi
BUILD_JAVA_MAJOR="$("${BUILD_JAVA}" -version 2>&1 \
  | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)"
[[ "${BUILD_JAVA_MAJOR:-0}" -ge 21 ]] \
  || die "JDK 21+ is required for verification; found ${BUILD_JAVA_MAJOR:-unknown}. Set JAVA_HOME and PATH to a JDK 21 installation"

cd "${REPO_ROOT}"
[[ -x ./mvnw ]] || die "Maven wrapper not found at ${REPO_ROOT}/mvnw"
[[ "$(git rev-parse --show-toplevel)" == "${REPO_ROOT}" ]] || die "script is not inside the repository root"

LOCK_ROOT="${XDG_RUNTIME_DIR:-/tmp}"
exec 9>"${LOCK_ROOT}/ioc-extractor-local-deploy-${UID}.lock"
flock -n 9 || die "another local deployment is already running"

COMMIT="$(git rev-parse --verify HEAD)"
SHORT_COMMIT="${COMMIT:0:12}"
BUILT_AT="$(date -u +%Y%m%dT%H%M%SZ)"
INITIAL_WORKTREE_STATUS="$(git status --porcelain --untracked-files=all)"
DIRTY="false"
if [[ -n "${INITIAL_WORKTREE_STATUS}" ]]; then
  DIRTY="true"
  [[ "${ALLOW_DIRTY}" == "true" ]] || die "working tree is dirty; commit changes or pass --allow-dirty"
fi
RELEASE_ID="${SHORT_COMMIT}-${BUILT_AT}"
[[ "${DIRTY}" != "true" ]] || RELEASE_ID="${SHORT_COMMIT}-dirty-${BUILT_AT}"
DIRTY_SUFFIX=""
[[ "${DIRTY}" != "true" ]] || DIRTY_SUFFIX=" (dirty)"

DEPLOY_WORK="$(mktemp -d)"
trap 'rm -rf -- "${DEPLOY_WORK}"' EXIT
DEPLOY_WORK="$(realpath -e -- "${DEPLOY_WORK}")"
BUILD_TREE="${DEPLOY_WORK}/source"
[[ "${BUILD_TREE}" != "$(pwd -P)/"* ]] || die 'TMPDIR must place the private build outside the source checkout'
mkdir -- "${BUILD_TREE}"
git ls-files --stage -z > "${DEPLOY_WORK}/index"
if grep -zq '^160000 ' "${DEPLOY_WORK}/index"; then
  die 'source snapshot does not support Git submodules'
fi
source_paths > "${DEPLOY_WORK}/files"
source_archive "${DEPLOY_WORK}/files" > "${DEPLOY_WORK}/source.tar"
SOURCE_SHA256="$(sha256sum < "${DEPLOY_WORK}/source.tar" | cut -d' ' -f1)"
tar --no-same-owner --same-permissions -xf "${DEPLOY_WORK}/source.tar" -C "${BUILD_TREE}"
rm -- "${DEPLOY_WORK}/source.tar"

verify_checkout || die 'source checkout changed while capturing the build inputs'

(
  cd -- "${BUILD_TREE}"
  while IFS= read -r -d '' path; do
    if [[ -L "${path}" ]]; then
      resolved="$(realpath -m -- "${path}")"
      [[ "${resolved}" == "${BUILD_TREE}/"* ]] || die 'source symlink leaves the private build tree'
    fi
  done < "${DEPLOY_WORK}/files"

  log "verifying ${COMMIT}${DIRTY_SUFFIX} (source SHA-256 ${SOURCE_SHA256})"
  ./mvnw -B -ntp -T 1C "-Dbuild.commit=${COMMIT}" clean verify
  verified_sha="$(source_archive "${DEPLOY_WORK}/files" | sha256sum | cut -d' ' -f1)"
  [[ "${verified_sha}" == "${SOURCE_SHA256}" ]] || die 'Maven changed the captured source inputs'
)

mapfile -d '' -t JAR_CANDIDATES < <(find "${BUILD_TREE}/bootstrap/ioc-app/target" \
  -maxdepth 1 -type f -name 'ioc-app-*.jar' ! -name '*.original' -print0)
[[ "${#JAR_CANDIDATES[@]}" -eq 1 ]] \
  || die "clean build must produce exactly one application jar; found ${#JAR_CANDIDATES[@]}"
JAR="${JAR_CANDIDATES[0]}"
VERSION="${JAR##*/ioc-app-}"
VERSION="${VERSION%.jar}"
BUNDLE_DIR="${DEPLOY_WORK}/bundle"
DEVELOPMENT_ARGS=(--development --source-sha256 "${SOURCE_SHA256}")
[[ "${DIRTY}" != "true" ]] || DEVELOPMENT_ARGS+=(--dirty)
"${BUILD_TREE}/packaging/prepare-release-artifacts.sh" "${DEVELOPMENT_ARGS[@]}" \
  --project-version "${VERSION}" --commit "${COMMIT}" --jar "${JAR}" \
  --worker "${JAR%/*}/ioc-parser-worker.jar" --output-dir "${BUNDLE_DIR}"
BUNDLE="${BUNDLE_DIR}/ioc-extractor-${VERSION}.tar.gz"
BUNDLE_SHA256="$(sha256sum "${BUNDLE}" | awk '{print $1}')"
verify_checkout || die 'source checkout changed during verification or packaging; refusing activation'
log "activating release ${RELEASE_ID} (${BUNDLE_SHA256})"

sudo "${BUILD_TREE}/packaging/deploy-local-root.sh" \
  --prefix "${PREFIX}" \
  --bundle "${BUNDLE}" \
  --bundle-sha256 "${BUNDLE_SHA256}" \
  --release-id "${RELEASE_ID}" \
  --port "${PORT}" \
  --release-retention "${RELEASE_RETENTION}" \
  --backup-retention "${BACKUP_RETENTION}" \
  --health-attempts "${HEALTH_ATTEMPTS}" \
  --health-interval "${HEALTH_INTERVAL}"

log "release ${RELEASE_ID} is healthy at http://127.0.0.1:${PORT}/actuator/health"
