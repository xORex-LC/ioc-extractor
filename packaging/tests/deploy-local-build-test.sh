#!/usr/bin/env bash
set -Eeuo pipefail

TEST_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
PACKAGING_DIR="$(cd -- "${TEST_DIR}/.." && pwd)"
# shellcheck source=packaging/release-bundle.sh
. "${PACKAGING_DIR}/release-bundle.sh"

fail() {
  printf '[deploy-build] FAIL: %s\n' "$*" >&2
  exit 1
}

TEMP_ROOT="$(mktemp -d)"
trap 'rm -rf -- "${TEMP_ROOT}"' EXIT
export FIXTURE_REPO="${TEMP_ROOT}/checkout" FIXTURE_RESULT="${TEMP_ROOT}/result"
export XDG_RUNTIME_DIR="${TEMP_ROOT}/locks" TMPDIR="${TEMP_ROOT}/build"
export JAVA_HOME="${TEMP_ROOT}/jdk"
mkdir -p "${FIXTURE_REPO}/packaging" "${XDG_RUNTIME_DIR}" "${TMPDIR}" \
  "${JAVA_HOME}/bin" "${TEMP_ROOT}/bin"

cp -- "${PACKAGING_DIR}/"{deploy-local.sh,prepare-release-artifacts.sh,release-bundle.sh,deploy-local-root.sh} \
  "${FIXTURE_REPO}/packaging/"
if [[ "${EUID}" == 0 ]]; then
  # The fixture's sudo only records a bundle. Production still requires an ordinary user.
  # shellcheck disable=SC2016 # Match the literal variable reference in the copied script.
  sed -i '/^\[\[ "\${EUID}" -ne 0 \]\]/d' "${FIXTURE_REPO}/packaging/deploy-local.sh"
fi
cat > "${JAVA_HOME}/bin/java" <<'JAVA'
#!/usr/bin/env bash
set -euo pipefail
case "${*: -1}" in
  -version) echo 'openjdk version "21.0.13"' >&2 ;;
  --ioc.check-parser) sed -n '1,4p' "$2" ;;
  --version)
    commit="$(sed -n 's/^build\.commit=//p' "$2")"
    printf 'ioc-extractor 0.3.0-SNAPSHOT\ncommit: %.12s\nbuilt: 2026-01-01T00:00:00Z\n' "${commit}"
    ;;
  *) exit 92 ;;
esac
JAVA
cat > "${TEMP_ROOT}/bin/sudo" <<'SUDO'
#!/usr/bin/env bash
set -euo pipefail
[[ "$1" == "${TMPDIR}/"*/source/packaging/deploy-local-root.sh && -x "$1" ]] || exit 91
shift
while [[ $# -gt 0 ]]; do
  case "$1" in
    --bundle) cp -- "$2" "${FIXTURE_RESULT}/bundle.tar.gz" ;;
    --bundle-sha256) printf '%s\n' "$2" > "${FIXTURE_RESULT}/archive-sha256" ;;
  esac
  shift 2
done
SUDO
cat > "${FIXTURE_REPO}/mvnw" <<'MAVEN'
#!/usr/bin/env bash
set -euo pipefail
[[ "${PWD}" == "${TMPDIR}/"*/source && ! -e ignored.txt && ! -e .git ]] || exit 93
[[ "$*" == "-B -ntp -T 1C -Dbuild.commit=${FIXTURE_HEAD} clean verify" ]] || exit 94
[[ "$(stat -c %Y input.txt)" -gt 0 ]] || exit 99
printf 'built\n' > "${FIXTURE_RESULT}/maven-ran"
if [[ "${CASE}" == dirty || "${CASE}" == no-dirty ]]; then
  [[ "$(cat input.txt)" == 'working tree' && "$(cat 'extra file.txt')" == 'extra' ]] || exit 95
  [[ ! -e deleted.txt && "$(cat input-link)" == 'working tree' ]] || exit 96
fi
before="$(git -C "${FIXTURE_REPO}" status --porcelain --untracked-files=all)"
case "${CASE}" in
  same-status) printf 'later\n' > "${FIXTURE_REPO}/input.txt" ;;
  index) printf 'later\n' > "${FIXTURE_REPO}/input.txt"
    git -C "${FIXTURE_REPO}" add input.txt
    printf 'working tree\n' > "${FIXTURE_REPO}/input.txt" ;;
  untracked) printf 'later\n' > "${FIXTURE_REPO}/extra file.txt" ;;
  head) git -C "${FIXTURE_REPO}" -c core.hooksPath=/dev/null commit -qm 'advance clean HEAD' --allow-empty ;;
  restored) printf 'temporary\n' > "${FIXTURE_REPO}/input.txt"
    [[ "$(cat input.txt)" == original ]] || exit 97
    printf 'original\n' > "${FIXTURE_REPO}/input.txt" ;;
  build-edit) printf 'unexpected\n' > input.txt ;;
esac
after="$(git -C "${FIXTURE_REPO}" status --porcelain --untracked-files=all)"
[[ "${before}" == "${after}" ]] || exit 98
mkdir -p bootstrap/ioc-app/target
printf '%s\n' 'build.version=0.3.0-SNAPSHOT' "build.commit=${FIXTURE_HEAD}" \
  'build.time=2026-01-01T00:00:00Z' 'parser.protocol=2' > bootstrap/ioc-app/target/ioc-app-0.3.0-SNAPSHOT.jar
cat input.txt >> bootstrap/ioc-app/target/ioc-app-0.3.0-SNAPSHOT.jar
printf 'worker\n' > bootstrap/ioc-app/target/ioc-parser-worker.jar
MAVEN
chmod +x "${JAVA_HOME}/bin/java" "${TEMP_ROOT}/bin/sudo" "${FIXTURE_REPO}/mvnw"
export PATH="${TEMP_ROOT}/bin:${PATH}"
cd -- "${FIXTURE_REPO}"
git init -q
git config user.name Fixture
git config user.email fixture@example.invalid
git config commit.gpgsign false
git config core.hooksPath /dev/null
printf 'ignored.txt\n' > .gitignore
printf 'ignored\n' > ignored.txt
printf 'original\n' > input.txt
printf 'deleted\n' > deleted.txt
git add .
git commit -qm fixture
export FIXTURE_HEAD CASE
FIXTURE_HEAD="$(git rev-parse HEAD)"

run_case() {
  CASE="$1"
  local expected="$2" dirty="${3:-false}" digest
  local -a args=()
  git reset -q --hard "${FIXTURE_HEAD}"
  rm -f -- 'extra file.txt' input-link
  rm -rf -- "${FIXTURE_RESULT}"
  mkdir -- "${FIXTURE_RESULT}"

  case "${CASE}" in
    dirty|no-dirty|index)
      printf 'staged\n' > input.txt
      git add input.txt
      printf 'working tree\n' > input.txt
      ;;
    same-status) printf 'before\n' > input.txt ;;
  esac
  case "${CASE}" in
    dirty|no-dirty|untracked) printf 'extra\n' > 'extra file.txt' ;;
  esac
  case "${CASE}" in
    dirty|no-dirty)
      rm -- deleted.txt
      ln -s input.txt input-link
      ;;
    escaped) ln -s "${FIXTURE_REPO}/input.txt" input-link ;;
  esac
  if [[ "${dirty}" == true ]]; then
    args+=(--allow-dirty)
  fi

  if timeout --kill-after=5s 30s ./packaging/deploy-local.sh "${args[@]}" > "${FIXTURE_RESULT}/deploy.log" 2>&1; then
    [[ -z "${expected}" ]] || fail "${CASE} reached activation"
    mkdir -- "${FIXTURE_RESULT}/pair"
    digest="$(cat "${FIXTURE_RESULT}/archive-sha256")"
    ioc_unpack_bundle "${FIXTURE_RESULT}/bundle.tar.gz" "${digest}" "${FIXTURE_RESULT}/pair" \
      || fail "${CASE}: packaged bytes do not match activation digest"
    manifest="${FIXTURE_RESULT}/pair/manifest.properties"
    source_sha="$(ioc_manifest_value "${manifest}" build.source.sha256)"
    [[ "${source_sha}" =~ ^[0-9a-f]{64}$ ]] || fail "${CASE}: invalid source hash"
    grep -Fq "source SHA-256 ${source_sha}" "${FIXTURE_RESULT}/deploy.log" || fail "${CASE}: source receipt mismatch"
    [[ "$(ioc_manifest_value "${manifest}" build.commit)" == "${FIXTURE_HEAD}" &&
       "$(ioc_manifest_value "${manifest}" build.dirty)" == "${dirty}" ]] || fail "${CASE}: wrong source identity"
    expected_content=original
    [[ "${CASE}" != dirty ]] || expected_content='working tree'
    [[ "$(tail -1 "${FIXTURE_RESULT}/pair/ioc-app.jar")" == "${expected_content}" ]] || fail "${CASE}: wrong build input"
  else
    [[ -n "${expected}" && ! -e "${FIXTURE_RESULT}/bundle.tar.gz" ]] || fail "${CASE}: unexpected result"
    if ! grep -Fq -- "${expected}" "${FIXTURE_RESULT}/deploy.log"; then
      cat "${FIXTURE_RESULT}/deploy.log" >&2
      fail "${CASE}: unexpected failure"
    fi
    case "${CASE}" in
      no-dirty|escaped) [[ ! -e "${FIXTURE_RESULT}/maven-ran" ]] || fail "${CASE} started Maven" ;;
      *) [[ -f "${FIXTURE_RESULT}/maven-ran" ]] || fail "${CASE} did not reach Maven" ;;
    esac
  fi
  [[ -z "$(find "${TMPDIR}" -mindepth 1 -print -quit)" ]] || fail "${CASE}: private build survived"
}

run_case clean ''
clean_sha="${source_sha}"
run_case restored ''
[[ "${clean_sha}" == "${source_sha}" ]] || fail 'temporary source edit changed the captured digest'
run_case dirty '' true
[[ "${clean_sha}" != "${source_sha}" ]] || fail 'changed source inputs kept the original digest'
printf 'build.source.sha256=%s\n' "${source_sha}" >> "${manifest}"
if ioc_verify_bundle_files "${FIXTURE_RESULT}/pair" >/dev/null; then
  fail 'duplicate source digest was accepted'
fi
run_case no-dirty 'working tree is dirty'
run_case same-status 'source checkout changed during verification or packaging' true
run_case index 'source checkout changed during verification or packaging' true
run_case untracked 'source checkout changed during verification or packaging' true
run_case head 'source checkout changed during verification or packaging'
run_case build-edit 'Maven changed the captured source inputs'
run_case escaped 'source symlink leaves the private build tree' true

printf '[deploy-build] PASS\n'
