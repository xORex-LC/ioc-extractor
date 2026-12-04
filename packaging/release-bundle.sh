#!/usr/bin/env bash
# Shared archive contract. Callers own a private staging directory and verify
# the supplied archive digest against their trusted sidecar or build receipt.

ioc_sha256() {
  sha256sum < "$1" | awk '{print $1}'
}

ioc_verify_archive() {
  local archive="$1" digest="$2"
  [[ -f "${archive}" && ! -L "${archive}" && "${digest}" =~ ^[0-9a-f]{64}$ ]] &&
    [[ "$(ioc_sha256 "${archive}")" == "${digest}" ]]
}

ioc_read_sidecar() {
  local checksum="$1" name="$2" digest
  [[ -f "${checksum}" && ! -L "${checksum}" ]] || return 1
  read -r digest _ < "${checksum}" || return 1
  [[ "${digest}" =~ ^[0-9a-f]{64}$ ]] &&
    cmp -s "${checksum}" <(printf '%s  %s\n' "${digest}" "${name}") || return 1
  printf '%s\n' "${digest}"
}

ioc_manifest_value() {
  local manifest="$1" key="$2"
  awk -F= -v key="${key}" '$1 == key { count++; print substr($0, length(key) + 2) }
    END { if (count != 1) exit 1 }' "${manifest}"
}

ioc_verify_bundle_files() {
  local dir="$1" manifest archive_name version commit time protocol dirty app worker file source_digest format digest
  manifest="${dir}/manifest.properties"
  for file in manifest.properties ioc-app.jar ioc-parser-worker.jar; do
    [[ -s "${dir}/${file}" && -f "${dir}/${file}" && ! -L "${dir}/${file}" ]] || return 1
  done
  format="$(ioc_manifest_value "${manifest}" bundle.format)" || return 1
  case "${format}" in
    1)
      for file in THIRD-PARTY-RELEASE.txt THIRD-PARTY-LICENSES.zip; do
        [[ ! -e "${dir}/${file}" && ! -L "${dir}/${file}" ]] || return 1
      done
      ;;
    2)
      for file in THIRD-PARTY-RELEASE.txt THIRD-PARTY-LICENSES.zip; do
        [[ -s "${dir}/${file}" && -f "${dir}/${file}" && ! -L "${dir}/${file}" ]] || return 1
        digest="$(ioc_manifest_value "${manifest}" "${file}.sha256")" || return 1
        [[ "$(ioc_sha256 "${dir}/${file}")" == "${digest}" ]] || return 1
      done
      ;;
    *) return 1 ;;
  esac
  archive_name="$(ioc_manifest_value "${manifest}" bundle.name)" || return 1
  version="$(ioc_manifest_value "${manifest}" build.version)" || return 1
  commit="$(ioc_manifest_value "${manifest}" build.commit)" || return 1
  time="$(ioc_manifest_value "${manifest}" build.time)" || return 1
  dirty="$(ioc_manifest_value "${manifest}" build.dirty)" || return 1
  protocol="$(ioc_manifest_value "${manifest}" parser.protocol)" || return 1
  app="$(ioc_manifest_value "${manifest}" ioc-app.jar.sha256)" || return 1
  worker="$(ioc_manifest_value "${manifest}" ioc-parser-worker.jar.sha256)" || return 1
  if grep -q '^build\.source\.sha256=' "${manifest}"; then
    source_digest="$(ioc_manifest_value "${manifest}" build.source.sha256)" || return 1
    [[ "${source_digest}" =~ ^[0-9a-f]{64}$ ]] || return 1
  fi
  [[ "${version}" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-rc\.[1-9][0-9]*|-SNAPSHOT)?$ &&
     "${archive_name}" == "ioc-extractor-${version}.tar.gz" &&
     "${commit}" =~ ^([0-9a-f]{40}|[0-9a-f]{64})$ &&
     "${time}" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(\.[0-9]+)?Z$ &&
     ( "${dirty}" == true || "${dirty}" == false ) &&
     "${protocol}" =~ ^[1-9][0-9]*$ &&
     "${app}" =~ ^[0-9a-f]{64}$ && "${worker}" =~ ^[0-9a-f]{64}$ ]] || return 1
  [[ "$(ioc_sha256 "${dir}/ioc-app.jar")" == "${app}" &&
     "$(ioc_sha256 "${dir}/ioc-parser-worker.jar")" == "${worker}" ]]
}

ioc_unpack_bundle() {
  local archive="$1" digest="$2" dir="$3" listing
  local -a members=(manifest.properties ioc-app.jar ioc-parser-worker.jar)
  # Snapshot the external file before interpreting it or installing any member.
  # GNU tar's verbose listing identifies links and other special entries.
  install -m 0600 -- "${archive}" "${dir}/.archive" || return 1
  ioc_verify_archive "${dir}/.archive" "${digest}" || return 1
  listing="$(tar -tzf "${dir}/.archive")" || return 1
  if [[ "${listing}" != "$(printf '%s\n' "${members[@]}")" ]]; then
    members+=(THIRD-PARTY-RELEASE.txt THIRD-PARTY-LICENSES.zip)
    [[ "${listing}" == "$(printf '%s\n' "${members[@]}")" ]] || return 1
  fi
  tar -tvzf "${dir}/.archive" | awk 'substr($0,1,1) != "-" { exit 1 }' || return 1
  tar -xzf "${dir}/.archive" -C "${dir}" --no-same-owner --no-same-permissions -- "${members[@]}" || return 1
  rm -- "${dir}/.archive" || return 1
  ioc_verify_bundle_files "${dir}"
}

ioc_stage_bundle() {
  local archive="$1" digest="$2" dir="$3" work="$4" group="$5" release="$6"
  local staged="${work}/release" file
  install -d -o root -g "${group}" -m 0750 "${staged}" || return 1
  ioc_unpack_bundle "${archive}" "${digest}" "${staged}" || return 1
  printf 'release.id=%s\narchive.sha256=%s\n' "${release}" "${digest}" > "${staged}/release.properties" || return 1
  chown root:"${group}" "${staged}/release.properties" || return 1
  chmod 0644 "${staged}/"{manifest.properties,ioc-app.jar,ioc-parser-worker.jar,release.properties} || return 1
  for file in THIRD-PARTY-RELEASE.txt THIRD-PARTY-LICENSES.zip; do
    if [[ -f "${staged}/${file}" ]]; then
      chmod 0644 "${staged}/${file}" || return 1
    fi
  done
  if [[ -e "${dir}" || -L "${dir}" ]]; then
    [[ -d "${dir}" && ! -L "${dir}" ]] && ioc_verify_bundle_files "${dir}" &&
      cmp -s "${staged}/manifest.properties" "${dir}/manifest.properties" &&
      cmp -s "${staged}/release.properties" "${dir}/release.properties"
  else
    mv -T -- "${staged}" "${dir}"
  fi
}

# Compare the normal adapter's smoke receipt with the staged manifest. Launch
# as the daemon account so traversal and executable access are also exercised.
ioc_check_staged_parser() {
  local java="$1" dir="$2" user="$3" group="$4" systemd="$5" receipt expected key
  local -a launcher
  if [[ "${systemd}" == true ]]; then
    launcher=(systemd-run --quiet --wait --pipe --collect
      --unit="ioc-extractor-parser-check-$$" --property=Type=exec --property=RuntimeMaxSec=45s
      --property="User=${user}" --property="Group=${group}"
      --property=NoNewPrivileges=true --property=ProtectSystem=strict
      --property=ProtectHome=true --property=PrivateTmp=true)
  else
    launcher=(timeout --kill-after=5s 45s runuser -u "${user}" --)
  fi
  receipt=$("${launcher[@]}" "${java}" -Xms32m -Xmx128m -jar "${dir}/ioc-app.jar" --ioc.check-parser) || return 1
  receipt="$(sed -n '/^build\.\(version\|commit\|time\)=/p; /^parser\.protocol=/p' <<< "${receipt}")"
  expected="$(for key in build.version build.commit build.time parser.protocol; do
    printf '%s=%s\n' "${key}" "$(ioc_manifest_value "${dir}/manifest.properties" "${key}")"
  done)"
  [[ "${receipt}" == "${expected}" ]]
}

ioc_release_health() {
  local port="$1" release="$2" component body
  local -a components=(jdbcStorage dataframeStorage artifactStorage)
  # Releases prior to the bundled parser have no documentParser indicator.
  [[ ! -f "${release}/manifest.properties" ]] || components+=(documentParser)
  for component in "${components[@]}"; do
    body="$(curl --noproxy '*' --silent --fail --max-time 2 \
      "http://127.0.0.1:${port}/actuator/health/${component}" 2>/dev/null)" || return 1
    grep -Eq '"status"[[:space:]]*:[[:space:]]*"UP"' <<< "${body}" || return 1
  done
}

ioc_check_installed_config() {
  local java="$1" dir="$2" prefix="$3" user="$4" group="$5" port="$6"
  systemd-run --quiet --wait --pipe --collect \
    --unit="ioc-extractor-config-check-$$" \
    --property=Type=exec --property=RuntimeMaxSec=45s \
    --property="User=${user}" --property="Group=${group}" \
    --property="WorkingDirectory=${prefix}" --property="EnvironmentFile=${prefix}/etc/ioc-extractor.env" \
    --property=NoNewPrivileges=true --property=ProtectSystem=strict \
    --property=ProtectHome=true --property=PrivateTmp=true \
    "${java}" "\$JAVA_OPTS" -Xms32m -Xmx128m \
    -Duser.timezone=UTC -Dfile.encoding=UTF-8 -jar "${dir}/ioc-app.jar" \
    "--ioc.validate-config=${prefix}/etc/application.yml" \
    --ioc.runtime.mode=daemon "--server.port=${port}"
}
