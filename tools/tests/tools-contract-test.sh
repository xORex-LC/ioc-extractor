#!/usr/bin/env bash
set -Eeuo pipefail

TEST_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd)"
REPO_ROOT="$(cd -- "${TEST_DIR}/../.." >/dev/null 2>&1 && pwd)"
# shellcheck source=tools/dev/common.sh
. "${REPO_ROOT}/tools/dev/common.sh"

fail() {
  printf '[tools-contract] FAIL: %s\n' "$*" >&2
  exit 1
}

WORKSPACE="${DEV_ROOT}/tools-contract.$$"
cleanup() {
  dev_reset_workspace "${WORKSPACE}" 2>/dev/null || true
}
trap cleanup EXIT
dev_prepare_workspace "${WORKSPACE}"

COLORLESS_LOG="$(dev_log "captured output")"
[[ "${COLORLESS_LOG}" != *$'\033'* ]] \
  || fail "captured developer log contains ANSI escapes"
COLORLESS_WARNING="$(NO_COLOR=1 dev_warn "no color" 2>&1)"
[[ "${COLORLESS_WARNING}" != *$'\033'* ]] \
  || fail "NO_COLOR developer warning contains ANSI escapes"

if (dev_validate_workspace "/tmp/ioc-tools-contract" >/dev/null 2>&1); then
  fail "workspace validator accepted an external path"
fi
if (dev_validate_workspace "${DEV_ROOT}" >/dev/null 2>&1); then
  fail "workspace validator accepted the complete .dev root"
fi
mkdir -p "${WORKSPACE}/real"
ln -s "${WORKSPACE}/real" "${WORKSPACE}/linked"
if (dev_validate_workspace "${WORKSPACE}/linked/child" >/dev/null 2>&1); then
  fail "workspace validator accepted symlink traversal"
fi

FIRST="${WORKSPACE}/first.html"
SECOND="${WORKSPACE}/second.html"
THIRD="${WORKSPACE}/third.html"
java "${REPO_ROOT}/tools/dev/GenerateIocFixture.java" \
  --size 60 --seed 73 --duplicate-rate 0 --defang-rate 0.5 --output "${FIRST}" >/dev/null
java "${REPO_ROOT}/tools/dev/GenerateIocFixture.java" \
  --size 60 --seed 73 --duplicate-rate 0 --defang-rate 0.5 --output "${SECOND}" >/dev/null
java "${REPO_ROOT}/tools/dev/GenerateIocFixture.java" \
  --size 60 --seed 74 --duplicate-rate 0 --defang-rate 0.5 --output "${THIRD}" >/dev/null
cmp -s "${FIRST}" "${SECOND}" || fail "same seed did not produce identical fixture bytes"
cmp -s "${FIRST}" "${THIRD}" && fail "different seeds produced identical fixture bytes"
grep -q '"inputRows": 60' "${FIRST}.manifest.json" \
  || fail "manifest lost the requested row count"
grep -q '"uniqueInputValues": 60' "${FIRST}.manifest.json" \
  || fail "zero-duplicate fixture is not unique"
grep -q '<h2>БИБ-0001</h2>' "${FIRST}" \
  || fail "fixture lost source-attribution section markers"
if java "${REPO_ROOT}/tools/dev/GenerateIocFixture.java" \
    --size 1 --output "${FIRST}" >/dev/null 2>&1; then
  fail "generator overwrote an existing fixture without --force"
fi

LOG_WORKSPACE="${WORKSPACE}/logs-runtime"
LOG_FILE="${LOG_WORKSPACE}/var/logs/ioc-extractor.ecs.json"
mkdir -p -- "$(dirname -- "${LOG_FILE}")"
printf '%s\n' \
  '{"log":{"level":"INFO"},"event":{"action":"app_start"},"ioc":{"run":{"id":"run-1"}}}' \
  '{"log":{"level":"ERROR"},"event":{"action":"diagnostic_emit"},"ioc":{"run":{"id":"run-2"},"diagnostic":{"code":"PIPELINE.STAGE_FAILED"}}}' \
  > "${LOG_FILE}"
if command -v jq >/dev/null 2>&1; then
  [[ "$("${REPO_ROOT}/tools/dev/logs.sh" --workspace "${LOG_WORKSPACE}" errors | wc -l)" -eq 1 ]] \
    || fail "ECS error query returned the wrong number of events"
  "${REPO_ROOT}/tools/dev/logs.sh" --workspace "${LOG_WORKSPACE}" event app_start \
    | grep -q 'run-1' || fail "ECS event query missed the matching event"
  "${REPO_ROOT}/tools/dev/logs.sh" --workspace "${LOG_WORKSPACE}" run run-1 \
    | grep -q 'app_start' || fail "ECS run query missed the matching event"
  "${REPO_ROOT}/tools/dev/logs.sh" --workspace "${LOG_WORKSPACE}" \
    diagnostic PIPELINE.STAGE_FAILED \
    | grep -q 'run-2' || fail "ECS diagnostic query missed the matching event"
fi

CONTEXT_STATE="${WORKSPACE}/context-state"
mkdir -p -- "${CONTEXT_STATE}"
CURRENT_FINGERPRINT="$(dev_git_worktree_fingerprint)"
printf '%s\n' \
  'result=passed' \
  "commit=$(git -C "${REPO_ROOT}" rev-parse --verify HEAD)" \
  "fingerprint=${CURRENT_FINGERPRINT}" \
  'finished_at=2026-01-01T00:00:00Z' \
  > "${CONTEXT_STATE}/last-verify.env"
printf '%s\n' \
  'result=passed' \
  "commit=$(git -C "${REPO_ROOT}" rev-parse --verify HEAD)" \
  "fingerprint=${CURRENT_FINGERPRINT}" \
  'finished_at=2026-01-01T00:01:00Z' \
  > "${CONTEXT_STATE}/last-pmd.env"
CONTEXT_OUTPUT="$(NO_COLOR=1 DEV_STATE_ROOT="${CONTEXT_STATE}" \
  "${REPO_ROOT}/tools/dev/context.sh" --workspace "${LOG_WORKSPACE}")"
grep -Eq '^project\.version=[^[:space:]]+$' <<< "${CONTEXT_OUTPUT}" \
  || fail "developer context did not expose the Maven project version"
grep -Fqx "runtime.workspace=${LOG_WORKSPACE}" <<< "${CONTEXT_OUTPUT}" \
  || fail "developer context did not expose the selected runtime workspace"
grep -Fqx 'verify.result=passed' <<< "${CONTEXT_OUTPUT}" \
  || fail "developer context did not read verify evidence"
grep -Fqx 'verify.fresh=true' <<< "${CONTEXT_OUTPUT}" \
  || fail "developer context did not recognize current verify evidence"
grep -Fqx 'pmd.result=passed' <<< "${CONTEXT_OUTPUT}" \
  || fail "developer context did not read PMD policy evidence"
grep -Fqx 'pmd.fresh=true' <<< "${CONTEXT_OUTPUT}" \
  || fail "developer context did not recognize current PMD policy evidence"
[[ "${CONTEXT_OUTPUT}" != *$'\033'* ]] \
  || fail "developer context contains ANSI escapes"

SUBMIT_WORKSPACE="${WORKSPACE}/submit-runtime"
mkdir -p "${SUBMIT_WORKSPACE}/var/inbox"
SUBMIT_SOURCE="${WORKSPACE}/submit-source.html"
printf '<p>ioc-1.example.test</p>\n' > "${SUBMIT_SOURCE}"
SUBMITTED="$("${REPO_ROOT}/tools/dev/submit.sh" \
  --workspace "${SUBMIT_WORKSPACE}" "${SUBMIT_SOURCE}")"
[[ -f "${SUBMITTED}" && "${SUBMITTED}" == "${SUBMIT_WORKSPACE}/var/inbox/submit-source.html" ]] \
  || fail "atomic developer inbox submission did not publish the expected file"

if command -v sqlite3 >/dev/null 2>&1; then
  DB_WORKSPACE="${WORKSPACE}/database-runtime"
  mkdir -p "${DB_WORKSPACE}/var/db"
  sqlite3 "${DB_WORKSPACE}/var/db/ioc-dataframe.db" \
    'CREATE TABLE contract_row(id INTEGER PRIMARY KEY); PRAGMA user_version=3;'
  "${REPO_ROOT}/tools/dev/database.sh" \
    --workspace "${DB_WORKSPACE}" --db dataframe tables \
    | grep -q contract_row || fail "read-only database helper did not expose tables"
fi

ARCHIVE_DIR="${WORKSPACE}/archive"
ARCHIVE_HASH="$(printf 'lifecycle fixture' | sha256sum)"
ARCHIVE_HASH="${ARCHIVE_HASH%% *}"
[[ -z "$(dev_find_archived_document "${ARCHIVE_DIR}" initial.html "${ARCHIVE_HASH}")" ]] \
  || fail 'archived fixture lookup requires a pre-created done directory'
mkdir "${ARCHIVE_DIR}"
touch "${ARCHIVE_DIR}/observed__${ARCHIVE_HASH}-claimed__pending__not-initial.html.sealed" \
  "${ARCHIVE_DIR}/observed__wrong-hash-claimed__pending__initial.html.sealed"
[[ -z "$(dev_find_archived_document "${ARCHIVE_DIR}" initial.html "${ARCHIVE_HASH}")" ]] \
  || fail 'archived fixture lookup accepted another name or digest'
SEALED_ARCHIVE="${ARCHIVE_DIR}/observed__${ARCHIVE_HASH}-claimed__pending__initial.html.sealed"
touch "${SEALED_ARCHIVE}"
[[ "$(dev_find_archived_document "${ARCHIVE_DIR}" initial.html "${ARCHIVE_HASH}")" == "${SEALED_ARCHIVE}" ]] \
  || fail 'archived fixture lookup missed the sealed delivery'
LEGACY_ARCHIVE="${ARCHIVE_DIR}/observed__${ARCHIVE_HASH}-reappearance.html"
touch "${LEGACY_ARCHIVE}"
[[ "$(dev_find_archived_document "${ARCHIVE_DIR}" reappearance.html "${ARCHIVE_HASH}")" == "${LEGACY_ARCHIVE}" ]] \
  || fail 'archived fixture lookup missed the pre-seal delivery'

for script in \
    tools/dev/common.sh \
    tools/dev/context.sh \
    tools/dev/app.sh \
    tools/dev/bootstrap.sh \
    tools/dev/doctor.sh \
    tools/dev/fixture.sh \
    tools/dev/logs.sh \
    tools/dev/dataframe-import-load.sh \
    tools/dev/lifecycle-smoke.sh \
    tools/dev/release-notes-context.sh \
    tools/dev/database.sh \
    tools/dev/runtime.sh \
    tools/dev/smoke.sh \
    tools/dev/submit.sh \
    tools/ci/build.sh \
    tools/ci/codecov.sh \
    tools/ci/dependency-security.sh \
    tools/ci/docs.sh \
    tools/ci/packaging.sh \
    tools/ci/pmd.sh \
    tools/ci/test-pilots.sh \
    tools/tests/tools-contract-test.sh; do
  bash -n "${REPO_ROOT}/${script}"
done

"${REPO_ROOT}/tools/dev/doctor.sh" core >/dev/null
"${REPO_ROOT}/tools/dev/bootstrap.sh" --help >/dev/null
"${REPO_ROOT}/tools/dev/runtime.sh" --help >/dev/null
if UNSAFE_JVM_OUTPUT="$("${REPO_ROOT}/tools/dev/runtime.sh" \
    --jvm-arg -jar status 2>&1)"; then
  fail "runtime accepted an unsafe JVM argument"
fi
grep -Fq 'unsupported --jvm-arg' <<< "${UNSAFE_JVM_OUTPUT}" \
  || fail "runtime did not reject an unsafe JVM argument at validation"
if INDEXED_PROPERTY_OUTPUT="$("${REPO_ROOT}/tools/dev/runtime.sh" \
    --workspace "${WORKSPACE}/indexed-runtime" \
    --set 'ioc.example[0].name=value' status 2>&1)"; then
  fail "stopped runtime unexpectedly reported success for indexed-property validation"
fi
grep -Fq 'STOPPED' <<< "${INDEXED_PROPERTY_OUTPUT}" \
  || fail "runtime rejected a safe indexed JVM property"
"${REPO_ROOT}/tools/dev/smoke.sh" --help >/dev/null
"${REPO_ROOT}/tools/dev/lifecycle-smoke.sh" --help >/dev/null
"${REPO_ROOT}/tools/dev/dataframe-import-load.sh" --help >/dev/null
"${REPO_ROOT}/tools/dev/submit.sh" --help >/dev/null
"${REPO_ROOT}/tools/dev/database.sh" --help >/dev/null
"${REPO_ROOT}/tools/dev/release-notes-context.sh" --help >/dev/null
"${REPO_ROOT}/tools/ci/dependency-security.sh" --help >/dev/null
"${REPO_ROOT}/tools/ci/codecov.sh" --help >/dev/null
"${REPO_ROOT}/tools/ci/pmd.sh" --help >/dev/null
"${REPO_ROOT}/tools/ci/test-pilots.sh" --help >/dev/null
if "${REPO_ROOT}/tools/ci/test-pilots.sh" stability \
    --seed invalid --repeat 1 >/dev/null 2>&1; then
  fail "stability pilot accepted a non-numeric seed"
fi
RELEASE_CONTEXT="$("${REPO_ROOT}/tools/dev/release-notes-context.sh" \
  --previous-tag v0.1.0 --target HEAD)"
grep -Fq '# Release notes context' <<< "${RELEASE_CONTEXT}" \
  || fail "release-notes context lost its document title"
grep -Fq '## Changed Maven modules' <<< "${RELEASE_CONTEXT}" \
  || fail "release-notes context lost the Maven-module inventory"
grep -Fq '## Dependency and security candidates' <<< "${RELEASE_CONTEXT}" \
  || fail "release-notes context lost the security candidate inventory"
if "${REPO_ROOT}/tools/dev/release-notes-context.sh" \
    --previous-tag v0.0.0 --target HEAD >/dev/null 2>&1; then
  fail "release-notes context accepted a missing previous tag"
fi
if "${REPO_ROOT}/tools/dev/release-notes-context.sh" \
    --previous-tag v0.1.0 --target -h >/dev/null 2>&1; then
  fail "release-notes context accepted an option-like target ref"
fi
if env -u NVD_API_KEY DEPENDENCY_CHECK_DATA="${WORKSPACE}/missing-odc-data" \
    "${REPO_ROOT}/tools/ci/dependency-security.sh" scan \
    >"${WORKSPACE}/missing-odc.out" 2>&1; then
  fail "offline security scan accepted a missing local database"
fi
grep -Fq "run 'make security-update' first" "${WORKSPACE}/missing-odc.out" \
  || fail "offline security scan did not explain how to create the local database"
if env -u NVD_API_KEY DEPENDENCY_CHECK_DATA="${WORKSPACE}/odc-update" \
    "${REPO_ROOT}/tools/ci/dependency-security.sh" update >/dev/null 2>&1; then
  fail "security update accepted a missing NVD_API_KEY"
fi
MAKE_HELP_OUTPUT="$(make --no-print-directory -s -C "${REPO_ROOT}" help)"
grep -q 'test-one' <<< "${MAKE_HELP_OUTPUT}" \
  || fail "Make help lost the targeted-test command"
grep -q 'context' <<< "${MAKE_HELP_OUTPUT}" \
  || fail "Make help lost the cold-start context command"
grep -q 'release-notes-context' <<< "${MAKE_HELP_OUTPUT}" \
  || fail "Make help lost the release-notes context command"
grep -q 'lifecycle-load' <<< "${MAKE_HELP_OUTPUT}" \
  || fail "Make help lost the lifecycle load command"
grep -q 'dataframe-import-smoke' <<< "${MAKE_HELP_OUTPUT}" \
  || fail "Make help lost the managed import smoke command"
grep -q 'mutation-pilot' <<< "${MAKE_HELP_OUTPUT}" \
  || fail "Make help lost the mutation pilot command"
grep -q 'stability-pilot' <<< "${MAKE_HELP_OUTPUT}" \
  || fail "Make help lost the stability pilot command"
if grep -REq '^[[:space:]]*(run:[[:space:]]*)?make([[:space:]]|$)' \
    "${REPO_ROOT}/.github/workflows"; then
  fail "GitHub workflow depends on the developer-facing Make facade"
fi
grep -Fq 'run: tools/ci/build.sh' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "GitHub CI build does not call the canonical leaf script"
grep -Fq 'run: tools/ci/codecov.sh verify-input' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "GitHub CI does not revalidate the project-owned Codecov input"
grep -Fq 'run: tools/ci/codecov.sh require-report' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "GitHub CI does not validate the downloaded Codecov input"
[[ "$(grep -Fc 'continue-on-error: true' "${REPO_ROOT}/.github/workflows/ci.yml")" -eq 1 ]] \
  || fail "Codecov upload is not explicitly best-effort"
grep -Fq 'files: build-support/coverage-report/target/site/jacoco-aggregate/jacoco.xml' \
  "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "Codecov upload does not name the authoritative aggregate XML"
grep -Fq 'disable_search: true' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "Codecov upload may discover unintended reports"
grep -Fq 'disable_telem: true' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "Codecov uploader telemetry is not explicitly disabled"
grep -Fq 'plugins: noop' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "Codecov upload may run unintended report plugins"
grep -Fq 'use_oidc: true' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "Codecov upload is not authenticated with GitHub OIDC"
[[ "$(grep -Fc 'id-token: write' "${REPO_ROOT}/.github/workflows/ci.yml")" -eq 1 ]] \
  || fail "Codecov reporting job cannot request its scoped OIDC token"
grep -Fq 'version: v11.3.1' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "Codecov CLI version is not pinned"
[[ "$(grep -Fc 'informational: true' "${REPO_ROOT}/codecov.yml")" -eq 3 ]] \
  || fail "Codecov project/patch statuses are not all informational"
grep -Fq 'target: 75%' "${REPO_ROOT}/codecov.yml" \
  || fail "Codecov absolute project floor is missing"
grep -Fq 'target: auto' "${REPO_ROOT}/codecov.yml" \
  || fail "Codecov base-relative project ratchet is missing"
grep -Fq 'threshold: 0.1%' "${REPO_ROOT}/codecov.yml" \
  || fail "Codecov base-relative tolerance is not 0.1%"
grep -Fq 'target: 90%' "${REPO_ROOT}/codecov.yml" \
  || fail "Codecov changed-lines target is missing"
grep -Fq 'comment: false' "${REPO_ROOT}/codecov.yml" \
  || fail "Codecov PR comments are not explicitly disabled"
grep -Fq 'run: tools/ci/pmd.sh policy' "${REPO_ROOT}/.github/workflows/ci.yml" \
  || fail "GitHub CI PMD job does not call the canonical leaf script"
grep -Fq 'run: tools/ci/test-pilots.sh mutation' \
  "${REPO_ROOT}/.github/workflows/test-pilots.yml" \
  || fail "Test Diagnostics workflow does not call the mutation pilot leaf script"
grep -Fq 'run: tools/ci/test-pilots.sh stability --seed 42 --repeat 3' \
  "${REPO_ROOT}/.github/workflows/test-pilots.yml" \
  || fail "Test Diagnostics workflow does not call the stability pilot leaf script"
grep -Fq 'tools/ci/dependency-security.sh update' \
  "${REPO_ROOT}/.github/workflows/dependency-security.yml" \
  || fail "Dependency Security workflow does not update the NVD database explicitly"
grep -Fq 'tools/ci/dependency-security.sh scan' \
  "${REPO_ROOT}/.github/workflows/dependency-security.yml" \
  || fail "Dependency Security workflow does not call the canonical leaf script"
grep -Fq -- '-DautoUpdate=false' \
  "${REPO_ROOT}/tools/ci/dependency-security.sh" \
  || fail "Dependency Security scan is not pinned to the existing local database"
if grep -Fq 'deployment: false' \
    "${REPO_ROOT}/.github/workflows/dependency-security.yml"; then
  fail "Dependency Security workflow uses unsupported environment.deployment"
fi

python3 - "${REPO_ROOT}/.github/workflows/dependency-security.yml" <<'PY'
import datetime, json, os, pathlib, re, subprocess, sys, tempfile, textwrap

workflow = pathlib.Path(sys.argv[1]).read_text()
step = workflow.split('      - name: Select security scan targets and day\n', 1)[1]
match = re.search(r'        run: \|\n((?:          [^\n]*\n)+)', step)
assert match, 'security cadence script is missing'
script = textwrap.dedent(match.group(1))
assert 'ref: ${{ matrix.ref }}' in workflow, 'scan must check out its selected ref'
assert 'dependency-check-report-${{ matrix.ref }}-' in workflow, 'scan reports must have separate names'
assert 'dependency-check-${{ runner.os }}-${{ matrix.ref }}-' in workflow, 'scan caches must have separate keys'

with tempfile.TemporaryDirectory(prefix='ioc-security-cadence-') as directory:
    root = pathlib.Path(directory)
    date = root / 'date'
    date.write_text('#!/bin/sh\nprintf "%s\\n" "$FIXTURE_EPOCH"\n')
    date.chmod(0o700)
    output = root / 'output'
    env = {**os.environ, 'PATH': str(root) + ':' + os.environ['PATH'],
           'GITHUB_OUTPUT': str(output), 'EVENT_NAME': 'schedule',
           'SELECTED_REF': 'main', 'SELECTED_REF_TYPE': 'branch'}

    def invoke():
        output.write_text('')
        result = subprocess.run(['bash', '-euo', 'pipefail', '-c', script], env=env,
                                capture_output=True, text=True, timeout=5)
        values = dict(line.split('=', 1) for line in output.read_text().splitlines())
        return result.returncode, values

    # Independent dates include month/year boundaries and leap day.
    for day, expected in [('2026-11-20', 'false'), ('2026-11-21', 'true'),
                          ('2026-11-30', 'false'), ('2026-12-01', 'true'),
                          ('2026-12-31', 'true'), ('2027-01-01', 'false'),
                          ('2028-02-28', 'true'), ('2028-02-29', 'false'),
                          ('2028-03-01', 'true')]:
        instant = datetime.datetime.fromisoformat(day).replace(tzinfo=datetime.timezone.utc)
        env['FIXTURE_EPOCH'] = str(int(instant.timestamp()))
        status, values = invoke()
        assert status == 0 and values['scan'] == expected, (day, status, values)
        assert json.loads(values['refs']) == ['main', 'release-0.3.0'], values

    env['EVENT_NAME'] = 'workflow_dispatch'
    for branch in ['main', 'release-0.3.0', 'release-0.4.0']:
        env['SELECTED_REF'] = branch
        status, values = invoke()
        assert status == 0 and values['scan'] == 'true', (branch, status, values)
        assert json.loads(values['refs']) == [branch], values
    env['SELECTED_REF'] = 'feature/untrusted'
    assert invoke()[0] != 0, 'candidate scan admitted an unrelated branch'
    env['SELECTED_REF'] = 'release-0.3.0'
    env['SELECTED_REF_TYPE'] = 'tag'
    assert invoke()[0] != 0, 'candidate scan admitted a tag'
PY

LIBRARY_WORKFLOW="${REPO_ROOT}/.github/workflows/library-publication.yml"
grep -Fq "always() && inputs.operation == 'publish' &&" "${LIBRARY_WORKFLOW}" \
  || fail "library recovery can skip repository qualification after its build job is skipped"
grep -Fq "needs.admission.result == 'success' && needs.publish.result == 'success'" \
  "${LIBRARY_WORKFLOW}" \
  || fail "library qualification does not require successful admission and publication"
grep -Fq 'path: library-consumer-evidence/' "${LIBRARY_WORKFLOW}" \
  || fail "library consumer logs are not retained from an upload-visible path"
[[ "$(grep -Fc 'if-no-files-found: error' "${LIBRARY_WORKFLOW}")" -eq 4 ]] \
  || fail "library publication evidence can silently omit an expected artifact"

RELEASE_WORKFLOW="${REPO_ROOT}/.github/workflows/release.yml"
# shellcheck disable=SC2016 # GitHub expression must remain literal.
RECOVERY_SOURCE_REF='${{ github.event_name == '\''workflow_dispatch'\'' && inputs.create_draft && inputs.release_tag || github.ref }}'
[[ "$(grep -Fc "ref: ${RECOVERY_SOURCE_REF}" "${RELEASE_WORKFLOW}")" -eq 3 ]] \
  || fail "release recovery does not select the immutable tag in every source-validation job"
# shellcheck disable=SC2016 # GitHub expression must remain literal.
grep -Fq 'ref: ${{ needs.build.outputs.release_tag }}' "${RELEASE_WORKFLOW}" \
  || fail "draft release notes are not checked out from the validated release tag"
# shellcheck disable=SC2016 # Workflow shell variables must remain literal.
grep -Fq '"refs/tags/${release_tag}:${verified_tag_ref}"' "${RELEASE_WORKFLOW}" \
  || fail "release identity does not refetch the remote annotated tag object"
# shellcheck disable=SC2016 # Workflow command substitution must remain literal.
grep -Fq 'tag_type=$(git cat-file -t "${verified_tag_ref}")' "${RELEASE_WORKFLOW}" \
  || fail "release identity validates the checkout-mutated local tag ref"

TAG_REMOTE="${WORKSPACE}/release-remote.git"
TAG_SOURCE="${WORKSPACE}/release-source"
TAG_CHECKOUT="${WORKSPACE}/release-checkout"
git init --quiet --bare "${TAG_REMOTE}"
git init --quiet "${TAG_SOURCE}"
git -C "${TAG_SOURCE}" config user.name 'Tools Contract'
git -C "${TAG_SOURCE}" config user.email 'tools-contract@example.invalid'
printf 'release candidate\n' > "${TAG_SOURCE}/candidate.txt"
git -C "${TAG_SOURCE}" add candidate.txt
git -C "${TAG_SOURCE}" commit --quiet -m 'release candidate'
git -C "${TAG_SOURCE}" tag -a v9.8.7 -m 'v9.8.7'
git -C "${TAG_SOURCE}" remote add origin "${TAG_REMOTE}"
git -C "${TAG_SOURCE}" push --quiet origin HEAD:main refs/tags/v9.8.7

git init --quiet "${TAG_CHECKOUT}"
git -C "${TAG_CHECKOUT}" remote add origin "${TAG_REMOTE}"
TAG_COMMIT="$(git -C "${TAG_SOURCE}" rev-parse HEAD)"
git -C "${TAG_CHECKOUT}" fetch --quiet --no-tags origin "${TAG_COMMIT}"
git -C "${TAG_CHECKOUT}" checkout --quiet --detach FETCH_HEAD
# Reproduce actions/checkout's peeled local tag ref: it is a commit, even
# though the remote v9.8.7 ref still points to an annotated tag object.
git -C "${TAG_CHECKOUT}" update-ref refs/tags/v9.8.7 "${TAG_COMMIT}"
[[ "$(git -C "${TAG_CHECKOUT}" cat-file -t refs/tags/v9.8.7)" == 'commit' ]] \
  || fail "annotated-tag checkout fixture did not reproduce a peeled local ref"
VERIFIED_TAG_REF='refs/ioc-release-tags/v9.8.7'
git -C "${TAG_CHECKOUT}" fetch --quiet --force --no-tags origin \
  "refs/tags/v9.8.7:${VERIFIED_TAG_REF}"
[[ "$(git -C "${TAG_CHECKOUT}" cat-file -t "${VERIFIED_TAG_REF}")" == 'tag' ]] \
  || fail "private release ref did not preserve the remote annotated tag object"
[[ "$(git -C "${TAG_CHECKOUT}" rev-parse "${VERIFIED_TAG_REF}^{commit}")" == "${TAG_COMMIT}" ]] \
  || fail "private release ref does not peel to the checked-out source commit"

for workflow in "${REPO_ROOT}"/.github/workflows/*.yml; do
  workflow_header="$(sed -n '1,/^jobs:/p' "${workflow}")"
  grep -Fq 'permissions:' <<<"${workflow_header}" \
    || fail "workflow does not declare top-level permissions: ${workflow}"
  grep -Fq '  contents: read' <<<"${workflow_header}" \
    || fail "workflow does not default to contents: read: ${workflow}"
done

UNPINNED_ACTIONS="$(
  grep -REh '^[[:space:]]*(-[[:space:]]+)?uses:' "${REPO_ROOT}/.github/workflows" \
    | sed 's/[[:space:]]*#.*$//' \
    | grep -Ev 'uses:[[:space:]]+(\./[^[:space:]]+|[^[:space:]@]+@[0-9a-f]{40})$' \
    || true
)"
[[ -z "${UNPINNED_ACTIONS}" ]] \
  || fail "GitHub Actions must use a local path or full commit SHA: ${UNPINNED_ACTIONS}"


printf '[tools-contract] PASS\n'
