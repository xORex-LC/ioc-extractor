#!/usr/bin/env python3
"""Scan the resolved runtime JARs of the standalone library consumers."""

import hashlib
import json
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[2]
PUBLICATION = runpy.run_path(str(ROOT / 'tools/ci/library-publication.py'))
MAVEN = [str(ROOT / 'mvnw'), '-B', '-ntp']
NS = {'m': 'http://maven.apache.org/POM/4.0.0'}


def scan(output, scan_args):
    components = PUBLICATION['COMPONENTS']
    fixtures = {fixture for component in components.values() for fixture in component['fixtures']}
    fixture_root = ROOT / 'tools/fixtures'
    discovered = {pom.parent.name for pom in fixture_root.glob('*/pom.xml')}
    if fixtures != discovered:
        raise ValueError(f'consumer fixture inventory differs from publication registry: {sorted(fixtures ^ discovered)}')

    properties = ET.parse(ROOT / 'pom.xml').find('m:properties', NS)
    scanner_version = properties.findtext('m:dependency-check.version', namespaces=NS)
    dependency_version = properties.findtext('m:maven-dependency-plugin.version', namespaces=NS)
    version = subprocess.run(MAVEN + ['-N', '-q', 'help:evaluate', '-Dexpression=project.version',
                                      '-DforceStdout', '-Dstyle.color=never'],
                             cwd=ROOT, check=True, capture_output=True, text=True, timeout=180).stdout.strip()
    PUBLICATION['version_check'](version)
    modules = ','.join(component['module'] for component in components.values())
    PUBLICATION['run'](MAVEN + ['-Plibrary-publication', '-pl', modules, '-am', '-DskipTests', 'package'], cwd=ROOT)

    with tempfile.TemporaryDirectory(prefix='ioc-consumer-security-') as name:
        work = Path(name)
        repository = work / 'repository'
        for selector, component in components.items():
            bundle = work / 'bundles' / selector
            PUBLICATION['prepare'](bundle, version, component)
            metadata = PUBLICATION['read_bundle'](bundle)
            PUBLICATION['copy_primary_artifacts'](metadata, component, bundle / 'repository', repository)

        command = PUBLICATION['consumer_settings'](work, 'local', repository.as_uri())
        env = PUBLICATION['consumer_environment']()
        jars = work / 'runtime'
        for fixture in sorted(fixtures):
            project = work / 'fixtures' / fixture
            shutil.copytree(fixture_root / fixture, project, ignore=shutil.ignore_patterns('target'))
            profiles = [('default', [])]
            pom = ET.parse(project / 'pom.xml')
            if any(profile.text == 'application-bom' for profile in pom.findall('m:profiles/m:profile/m:id', NS)):
                profiles.append(('application-bom', ['-Papplication-bom']))
            for name, flags in profiles:
                destination = jars / fixture / name
                print(f'Resolving runtime dependencies for {fixture} ({name})', flush=True)
                PUBLICATION['run'](command + flags + [f'-Dlibrary.version={version}',
                                   f'org.apache.maven.plugins:maven-dependency-plugin:{dependency_version}:copy-dependencies',
                                   '-DincludeScope=runtime', '-Dmdep.useRepositoryLayout=true',
                                   f'-DoutputDirectory={destination}'], cwd=project, env=env)
                if not any(destination.rglob('*.jar')):
                    raise ValueError(f'no runtime JARs resolved for {fixture} ({name})')

        hashes = {}
        for path in sorted(jars.rglob('*.jar')):
            with path.open('rb') as binary:
                hashes[path.relative_to(jars).as_posix()] = hashlib.file_digest(binary, 'sha256').hexdigest()
        inventory = output / 'consumer-runtime-jars.txt'
        inventory.write_text(''.join(f'{digest}  {path}\n' for path, digest in hashes.items()))
        # Keep consumer scans outside the reactor suppression scope.
        (work / 'pom.xml').write_text('''<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>com.iocextractor</groupId>
  <artifactId>standalone-consumer-security</artifactId>
  <version>1</version>
</project>
''')
        PUBLICATION['run'](MAVEN + [f'org.owasp:dependency-check-maven:{scanner_version}:check',
                           f'-DscanDirectory={jars}', f'-Dodc.outputDirectory={output}',
                           '-DcentralAnalyzerEnabled=false', *scan_args], cwd=work)
        report = json.loads((output / 'dependency-check-report.json').read_text())
        scanned = {dependency.get('sha256') for dependency in report['dependencies']}
        missing = [path for path, digest in hashes.items() if digest not in scanned]
        if missing:
            raise ValueError(f'consumer JARs omitted from Dependency-Check report: {missing}')


if __name__ == '__main__':
    output = Path(sys.argv[1]).resolve()
    output.mkdir(parents=True, exist_ok=True)
    try:
        for report in ('dependency-check-report.html', 'dependency-check-report.json', 'consumer-runtime-jars.txt'):
            (output / report).unlink(missing_ok=True)
        scan(output, sys.argv[2:])
    except (OSError, ValueError, KeyError, subprocess.SubprocessError) as error:
        sys.exit(f'Consumer dependency scan failed: {error}')
