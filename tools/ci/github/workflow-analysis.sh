#!/usr/bin/env bash
# Advisory lint job for x86_64 Linux. Verify bytes before unpacking either binary.
set -euo pipefail
cd "$(dirname -- "$0")/../../.."
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
fetch_binary() {
  local name="$1" path="$2" sha="$3"
  curl --proto '=https' --proto-redir '=https' --max-time 60 --fail --silent --show-error \
    --location "https://github.com/$path" --output "$work/$name.tgz"
  printf '%s  %s\n' "$sha" "$work/$name.tgz" | sha256sum --check
  tar -xzf "$work/$name.tgz" -C "$work" -- "$name"
}
fetch_binary actionlint rhysd/actionlint/releases/download/v1.7.12/actionlint_1.7.12_linux_amd64.tar.gz \
  8aca8db96f1b94770f1b0d72b6dddcb1ebb8123cb3712530b08cc387b349a3d8
fetch_binary zizmor zizmorcore/zizmor/releases/download/v1.33.1/zizmor-x86_64-unknown-linux-gnu.tar.gz \
  3e6a301c7a820a2501915f5a9de8c0486da82bdec7965f068477538a98743d43
"$work/actionlint" .github/workflows/*.yml
# Keep the initial inventory visible, distinguish findings from a tool error.
"$work/zizmor" --offline --format plain --no-exit-codes .github/workflows
