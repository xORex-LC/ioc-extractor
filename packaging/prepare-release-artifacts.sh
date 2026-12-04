#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'USAGE'
Usage:
  prepare-release-artifacts.sh --tag TAG --project-version VERSION --validate-only
  prepare-release-artifacts.sh --tag TAG --project-version VERSION \
    --commit SHA --jar FILE --worker FILE --output-dir DIR
  prepare-release-artifacts.sh --development [--dirty] [--source-sha256 SHA256] --project-version VERSION \
    --commit SHA --jar FILE --worker FILE --output-dir DIR

Verifies the packaged identity and runs a bounded parser smoke check.
Writes ioc-extractor-VERSION.tar.gz and its SHA-256 sidecar.

Metadata for GitHub Actions is written as key=value lines to stdout. Progress
and validation diagnostics are written to stderr.
USAGE
}

die() {
  printf 'release preparation: %s\n' "$*" >&2
  exit 1
}

require_value() {
  local option=$1
  local value=${2-}
  [[ -n "${value}" ]] || die "${option} requires a value"
}

validate_release_identity() {
  local expected_version

  [[ "${release_tag}" =~ ^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(-rc\.([1-9][0-9]*))?$ ]] \
    || die "tag must match vX.Y.Z or vX.Y.Z-rc.N (N starts at 1): ${release_tag}"

  expected_version=${release_tag#v}
  [[ "${project_version}" != *-SNAPSHOT ]] \
    || die "SNAPSHOT versions cannot be released: ${project_version}"
  [[ "${project_version}" == "${expected_version}" ]] \
    || die "tag ${release_tag} does not match Maven version ${project_version}"
}

script_dir=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
# shellcheck source=packaging/release-bundle.sh
. "${script_dir}/release-bundle.sh"

release_tag=''
project_version=''
commit=''
jar_file=''
worker_file=''
development=false
dirty=false
source_sha256=''
output_dir=''
validate_only=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --tag)
      require_value "$1" "${2-}"
      release_tag=$2
      shift 2
      ;;
    --project-version)
      require_value "$1" "${2-}"
      project_version=$2
      shift 2
      ;;
    --commit)
      require_value "$1" "${2-}"
      commit=$2
      shift 2
      ;;
    --jar)
      require_value "$1" "${2-}"
      jar_file=$2
      shift 2
      ;;
    --worker)
      require_value "$1" "${2-}"
      worker_file=$2
      shift 2
      ;;
    --development) development=true; shift ;;
    --dirty) dirty=true; shift ;;
    --source-sha256)
      require_value "$1" "${2-}"
      source_sha256=$2
      shift 2
      ;;
    --output-dir)
      require_value "$1" "${2-}"
      output_dir=$2
      shift 2
      ;;
    --validate-only)
      validate_only=true
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      die "unknown argument: $1"
      ;;
  esac
done

if [[ "${development}" == true ]]; then
  [[ -z "${release_tag}" && "${validate_only}" == false ]] || die 'development mode requires an untagged build'
  [[ "${project_version}" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-rc\.[1-9][0-9]*|-SNAPSHOT)?$ ]] || die 'invalid development version'
  [[ -z "${source_sha256}" || "${source_sha256}" =~ ^[0-9a-f]{64}$ ]] || die 'invalid source snapshot SHA-256'
else
  [[ "${dirty}" == false ]] || die '--dirty requires --development'
  [[ -z "${source_sha256}" ]] || die '--source-sha256 requires --development'
  validate_release_identity
fi

if [[ "${validate_only}" == true ]]; then
  [[ -z "${commit}${jar_file}${worker_file}${output_dir}" ]] \
    || die '--validate-only cannot be combined with artifact options'
  printf 'Validated release identity %s -> %s\n' "${release_tag}" "${project_version}" >&2
  exit 0
fi

[[ "${commit}" =~ ^([0-9a-f]{40}|[0-9a-f]{64})$ ]] \
  || die '--commit must be a full 40- or 64-character hexadecimal Git object ID'
[[ -n "${jar_file}" ]] || die '--jar is required unless --validate-only is used'
[[ -f "${jar_file}" && ! -L "${jar_file}" ]] \
  || die "jar must be a regular non-symlink file: ${jar_file}"
[[ -f "${worker_file}" && ! -L "${worker_file}" ]] \
  || die "--worker must name a regular non-symlink file: ${worker_file}"
[[ -n "${output_dir}" ]] || die '--output-dir is required unless --validate-only is used'

command -v sha256sum >/dev/null 2>&1 || die 'sha256sum is required'

if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
  java_bin="${JAVA_HOME}/bin/java"
else
  java_bin=$(command -v java || true)
  [[ -n "${java_bin}" ]] || die 'Java runtime is required'
fi

jar_file=$(realpath "${jar_file}")
mkdir -p "${output_dir}"
output_dir=$(realpath "${output_dir}")

asset_name="ioc-extractor-${project_version}.tar.gz"
checksum_name="${asset_name}.sha256"
asset_path="${output_dir}/${asset_name}"
checksum_path="${output_dir}/${checksum_name}"

[[ ! -e "${asset_path}" && ! -L "${asset_path}" ]] \
  || die "refusing to overwrite existing release asset: ${asset_path}"
[[ ! -e "${checksum_path}" && ! -L "${checksum_path}" ]] \
  || die "refusing to overwrite existing checksum: ${checksum_path}"

metadata_dir=$(mktemp -d "${output_dir}/.ioc-bundle.XXXXXX")
cleanup() {
  rm -rf -- "${metadata_dir}"
}
trap cleanup EXIT

pair="${metadata_dir}/pair"
mkdir "${pair}"
install -m 0644 -- "${jar_file}" "${pair}/ioc-app.jar"
install -m 0644 -- "${worker_file}" "${pair}/ioc-parser-worker.jar"
receipt=$(cd "${pair}" && timeout --kill-after=5s 45s "${java_bin}" -jar ioc-app.jar --ioc.check-parser) \
  || die 'staged parser pair failed its smoke check'
printf '%s\n' "${receipt}" > "${metadata_dir}/receipt"
embedded_version=$(ioc_manifest_value "${metadata_dir}/receipt" build.version)
embedded_commit=$(ioc_manifest_value "${metadata_dir}/receipt" build.commit)
embedded_time=$(ioc_manifest_value "${metadata_dir}/receipt" build.time)
protocol=$(ioc_manifest_value "${metadata_dir}/receipt" parser.protocol)
[[ "${embedded_version}" == "${project_version}" && "${embedded_commit}" == "${commit}" ]] \
  || die 'staged parser pair does not match the requested version and source commit'

version_output=$(cd "${pair}" && timeout --kill-after=5s 15s "${java_bin}" -jar ioc-app.jar --version 2>&1)
expected_output=$(printf 'ioc-extractor %s\ncommit: %s\nbuilt: %s' \
  "${project_version}" "${commit:0:12}" "${embedded_time}")
[[ "${version_output}" == "${expected_output}" ]] \
  || die 'lightweight --version output does not match embedded build identity'

bundle_format=1
members=(manifest.properties ioc-app.jar ioc-parser-worker.jar)
if [[ "${development}" == false ]]; then
  # Shipping notices are derived from the exact executable pair staged above.
  python3 -B "${script_dir}/../tools/ci/release-licenses.py" \
    --jar "${pair}/ioc-app.jar" --worker "${pair}/ioc-parser-worker.jar" --output "${pair}" >&2
  bundle_format=2
  members+=(THIRD-PARTY-RELEASE.txt THIRD-PARTY-LICENSES.zip)
fi

printf '%s\n' "bundle.format=${bundle_format}" "bundle.name=${asset_name}" "build.version=${embedded_version}" \
  "build.commit=${embedded_commit}" "build.time=${embedded_time}" "build.dirty=${dirty}" "parser.protocol=${protocol}" \
  "ioc-app.jar.sha256=$(ioc_sha256 "${pair}/ioc-app.jar")" \
  "ioc-parser-worker.jar.sha256=$(ioc_sha256 "${pair}/ioc-parser-worker.jar")" > "${pair}/manifest.properties"
if [[ -n "${source_sha256}" ]]; then
  printf 'build.source.sha256=%s\n' "${source_sha256}" >> "${pair}/manifest.properties"
fi
if [[ "${bundle_format}" == 2 ]]; then
  for file in THIRD-PARTY-RELEASE.txt THIRD-PARTY-LICENSES.zip; do
    printf '%s.sha256=%s\n' "${file}" "$(ioc_sha256 "${pair}/${file}")" >> "${pair}/manifest.properties"
  done
fi
ioc_verify_bundle_files "${pair}" || die 'invalid executable manifest'
tar -czf "${metadata_dir}/${asset_name}" -C "${pair}" "${members[@]}"
asset_sha256=$(ioc_sha256 "${metadata_dir}/${asset_name}")
printf '%s  %s\n' "${asset_sha256}" "${asset_name}" > "${metadata_dir}/${checksum_name}"
# Hard links publish complete files without overwriting an existing asset.
ln -- "${metadata_dir}/${asset_name}" "${asset_path}"
if ! ln -- "${metadata_dir}/${checksum_name}" "${checksum_path}"; then
  rm -- "${asset_path}"
  die 'could not publish the checksum sidecar'
fi

if [[ "${project_version}" == *-rc.* ]]; then
  prerelease=true
else
  prerelease=false
fi

printf 'Prepared %s (%s)\n' "${asset_name}" "${asset_sha256}" >&2
printf 'release_tag=%s\n' "${release_tag}"
printf 'release_version=%s\n' "${project_version}"
printf 'prerelease=%s\n' "${prerelease}"
printf 'asset_name=%s\n' "${asset_name}"
printf 'checksum_name=%s\n' "${checksum_name}"
printf 'asset_sha256=%s\n' "${asset_sha256}"
