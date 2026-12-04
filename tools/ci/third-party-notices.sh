#!/usr/bin/env bash
set -Eeuo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd -- "${SCRIPT_DIR}/../.."

mode="${1:-check}"
if [[ $# -gt 1 || ( "${mode}" != check && "${mode}" != update ) ]]; then
  printf 'Usage: %s [check|update]\n' "${0##*/}" >&2
  exit 2
fi

work="$(mktemp -d)"
trap 'rm -rf -- "${work}"' EXIT
# The plugin applies the group filter within groupId:artifactId.
./mvnw -B -ntp org.codehaus.mojo:license-maven-plugin:aggregate-add-third-party \
  '-Dlicense.excludedGroups=\A(?:com\.iocextractor|io\.github\.xorex-lc)(?=:)' \
  "-Dlicense.outputDirectory=${work}"

# Write only after successful Maven resolution and license validation.
notice=THIRD-PARTY-NOTICES.txt
{
  cat <<'HEADER'
IOC Extractor — Third-party notices
Generated from the Maven reactor by make third-party-notices.

This inventory covers direct and transitive project dependencies, including
test dependencies. The listed license names come from upstream Maven metadata
and reviewed overrides. Distributed components retain their own license texts
and notices. The IOC Extractor project itself is licensed under MIT (LICENSE).
HEADER
  cat "${work}/THIRD-PARTY.txt"
} > "${work}/notice.txt"

if [[ "${mode}" == update ]]; then
  install -m 0644 -- "${work}/notice.txt" "${notice}"
elif ! diff -u -- "${notice}" "${work}/notice.txt"; then
  printf 'Third-party notices differ. Run make third-party-notices and review the diff.\n' >&2
  exit 1
fi
