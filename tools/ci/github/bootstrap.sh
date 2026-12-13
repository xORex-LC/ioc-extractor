#!/usr/bin/env bash
# Install only pinned binary distributions in a dedicated local environment.
set -euo pipefail
cd "$(dirname -- "$0")/../../.."
python3 -m venv .dev/github-venv
.dev/github-venv/bin/python -m pip install --disable-pip-version-check --no-cache-dir \
  --only-binary=:all: --require-hashes --no-deps -r tools/ci/github/requirements.txt
