#!/usr/bin/env python3
"""Compare a publication bundle with its pinned Maven Central baseline."""

import argparse
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

sys.dont_write_bytecode = True
SPEC = importlib.util.spec_from_file_location('publication', Path(__file__).with_name('library-publication.py'))
PUB = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(PUB)

BASELINES = Path(__file__).with_name('library-api-baselines.json')
DEPENDENCY_GOAL = 'org.apache.maven.plugins:maven-dependency-plugin:3.11.0:build-classpath'
POM_NS = {'m': 'http://maven.apache.org/POM/4.0.0'}


def tool():
    pins = (PUB.ROOT / 'tools/tool-versions.env').read_text()
    version = re.search(r'^ROSEAU_VERSION=([\d.]+)$', pins, re.MULTILINE)[1]
    binary = PUB.ROOT / '.dev/tools' / ('roseau-' + version) / 'bin/roseau'
    PUB.require(binary.is_file(), 'run tools/dev/bootstrap.sh roseau first')
    return binary, version


def baseline(component, records, folder):
    """Fetch exactly the recorded JAR/POM from Central into this invocation's workspace."""
    descriptor, record = PUB.COMPONENTS[component], records[component]
    version = PUB.version_check(record['version'], release=True)
    PUB.require(re.fullmatch(r'[0-9a-f]{40}', record['source']), 'invalid baseline source')
    artifact = descriptor['artifact']
    relative = PUB.relative_path(version, descriptor)
    files = []
    for extension in ('jar', 'pom'):
        name = f'{artifact}-{version}.{extension}'
        data = PUB.request(f'{PUB.CENTRAL}/{relative.as_posix()}/{name}')
        PUB.require(PUB.digest(data) == record[extension + '_sha256'], f'baseline checksum mismatch: {name}')
        path = folder / name
        path.write_bytes(data)
        files.append(path)
    jar, pom = files
    return jar, pom, {'coordinate': f'{PUB.GROUP}:{artifact}:{version}', **record}


def candidate(component, bundle):
    """Select the exact verified primary files from the publication bundle."""
    descriptor = PUB.COMPONENTS[component]
    manifest = PUB.read_bundle(bundle, expected_component=descriptor)
    artifact, version = descriptor['artifact'], manifest['version']
    directory = PUB.relative_path(version, descriptor)
    jar, pom = (directory / f'{artifact}-{version}.{extension}' for extension in ('jar', 'pom'))
    return bundle / 'repository' / jar, bundle / 'repository' / pom, {
        'coordinate': f'{PUB.GROUP}:{artifact}:{version}', 'version': version, 'source': manifest['commit'],
        'dirty': manifest['dirty'], 'jar_sha256': manifest['files'][jar.as_posix()],
        'pom_sha256': manifest['files'][pom.as_posix()],
    }


def classpath(pom, work, evidence, core=None):
    """Resolve each POM outside the reactor in its own Maven cache."""
    dependencies = ET.parse(pom).findall('m:dependencies/m:dependency', POM_NS)
    if not dependencies:
        PUB.require(core is None, 'expected events dependency in adapter POM')
        return []
    work.mkdir()
    command = PUB.consumer_settings(work, 'central', PUB.CENTRAL)
    cache = work / 'cache'
    core_entry = None
    own = [dep for dep in dependencies if dep.findtext('m:groupId', namespaces=POM_NS) == PUB.GROUP]
    if core is not None:
        jar, core_pom, identity = core
        PUB.require(len(own) == 1
                    and own[0].findtext('m:artifactId', namespaces=POM_NS) == PUB.COMPONENTS['events']['artifact']
                    and own[0].findtext('m:version', namespaces=POM_NS) == identity['version'],
                    'events adapter POM must reference the supplied exact core version')
        target = cache / PUB.relative_path(identity['version'], PUB.COMPONENTS['events'])
        target.mkdir(parents=True)
        core_entry = target / jar.name
        shutil.copyfile(jar, core_entry)
        shutil.copyfile(core_pom, target / core_pom.name)
    else:
        PUB.require(not own, 'unexpected project-owned dependency')
    output = work / 'classpath.txt'
    with evidence.open('w') as log:
        subprocess.run([*command, '-f', str(pom), DEPENDENCY_GOAL, '-DincludeScope=compile',
                        '-Dmdep.outputFile=' + str(output)], cwd=work, env=PUB.consumer_environment(),
                       stdout=log, stderr=subprocess.STDOUT, check=True, timeout=300)
    paths = [Path(path).resolve() for path in output.read_text().strip().split(os.pathsep)]
    PUB.require(all(path.is_relative_to(cache) and path.is_file() and path.suffix == '.jar' for path in paths),
                'dependency classpath contains a missing or unexpected entry')
    own_paths = [path for path in paths if path.is_relative_to(cache / Path(*PUB.GROUP.split('.')))]
    PUB.require(own_paths == ([] if core_entry is None else [core_entry]), 'unexpected project-owned classpath')
    if core_entry is not None:
        PUB.require(PUB.digest(core_entry.read_bytes()) == core[2]['jar_sha256'], 'resolved events core checksum changed')
    return paths


def dependency_evidence(paths, cache):
    return [{'path': path.relative_to(cache).as_posix(), 'sha256': PUB.digest(path.read_bytes())} for path in paths]


def classpath_arg(flag, paths):
    if not paths:
        return []
    PUB.require(all(',' not in str(path) and os.pathsep not in str(path) for path in paths),
                'Roseau classpath entries cannot contain path separators or commas')
    return [flag + '=' + os.pathsep.join(map(str, paths))]


def roseau(binary, args, output, label, ok_codes):
    """Retain diagnostics and reject incomplete extraction even on a zero exit."""
    with (output / (label + '.stdout.log')).open('wb') as stdout, \
            (output / (label + '.stderr.log')).open('wb') as stderr:
        code = subprocess.run([binary, *args, '--plain'], stdout=stdout, stderr=stderr, timeout=120).returncode
    PUB.require(code in ok_codes and not (output / (label + '.stderr.log')).read_bytes().strip(),
                f'Roseau {label} failed or emitted diagnostics (exit {code})')
    return code


def analyze(binary, old, new, old_cp, new_cp, output):
    """Preserve both API inventories and the unfiltered source/binary diff."""
    for label, jar, cp in (('baseline', old, old_cp), ('candidate', new, new_cp)):
        inventory(binary, jar, cp, output, label)
    reports = [output / ('report.' + suffix) for suffix in ('json', 'csv', 'html')]
    code = roseau(binary, ['--diff', '--v1', old, '--v2', new, '--fail-on-bc',
                           *classpath_arg('--v1-classpath', old_cp), *classpath_arg('--v2-classpath', new_cp),
                           *[f'--report={path.suffix[1:].upper()}={path}' for path in reports]], output, 'diff', (0, 1))
    PUB.require(all(path.is_file() and path.stat().st_size for path in reports), 'missing Roseau report')
    findings = json.loads(reports[0].read_text())
    PUB.require(isinstance(findings, list) and bool(findings) == (code == 1), 'report and exit code disagree')
    return code, len(findings)


def inventory(binary, jar, cp, output, label):
    model = output / (label + '-api.json')
    roseau(binary, ['--api', '--v1', jar, '--api-json', model, *classpath_arg('--v1-classpath', cp)],
           output, label, (0,))
    types = json.loads(model.read_text())['allTypes']
    PUB.require(any(item['visibility'] == 'PUBLIC' for item in types), f'empty {label} API')


def first_release(args, record, binary, jar, pom, identity, work, output, receipt):
    PUB.require(record.keys() == {'first_release'} and args.dependency_bundle is None,
                'first release must have an explicit version and no component bundle')
    version = PUB.version_check(record['first_release'], release=True)
    PUB.require(identity['version'] in (version, version + '-SNAPSHOT'),
                'pin the published baseline before checking another version')
    component = PUB.COMPONENTS[args.component]
    directory = PUB.relative_path(version, component)
    name = f"{component['artifact']}-{version}.jar"
    prior = PUB.request(f'{PUB.CENTRAL}/{directory.as_posix()}/{name}', missing_ok=True)
    PUB.require(prior is None, 'first release is already public; pin its published baseline')
    path = work / 'candidate'
    cp = classpath(pom, path, output / 'candidate-maven.log')
    receipt['candidate']['classpath'] = dependency_evidence(cp, path / 'cache')
    inventory(binary, jar, cp, output, 'candidate')
    receipt.update(status='FIRST_RELEASE', baseline=None, first_release=version)
    return 0


def check(args, output, receipt):
    registry = BASELINES.read_bytes()
    records = json.loads(registry)
    PUB.require(records.keys() == PUB.COMPONENTS.keys(), 'baseline inventory differs from published components')
    receipt['baseline_registry_sha256'] = PUB.digest(registry)
    binary, version = tool()
    result = subprocess.run([binary, '--version'], check=True, text=True, capture_output=True, timeout=30)
    PUB.require(result.stdout.strip() == f'Roseau {version}', 'unexpected Roseau version')
    receipt['roseau'] = version
    new_jar, new_pom, new_identity = candidate(args.component, args.bundle)
    receipt['candidate'] = new_identity
    needs_core = args.component == 'events-spring'
    PUB.require(needs_core == (args.dependency_bundle is not None), 'events-spring alone requires an events bundle')
    with tempfile.TemporaryDirectory(prefix='ioc-library-api-') as scratch:
        work = Path(scratch)
        record = records[args.component]
        if 'first_release' in record:
            return first_release(args, record, binary, new_jar, new_pom, new_identity, work, output, receipt)
        old_jar, old_pom, old_identity = baseline(args.component, records, work)
        receipt['baseline'] = old_identity
        old_core = baseline('events', records, work) if needs_core else None
        new_core = candidate('events', args.dependency_bundle) if needs_core else None
        classpaths = {}
        for label, pom, core in (('baseline', old_pom, old_core), ('candidate', new_pom, new_core)):
            path = work / label
            classpaths[label] = classpath(pom, path, output / (label + '-maven.log'), core)
            receipt[label]['classpath'] = dependency_evidence(classpaths[label], path / 'cache')
            if core is not None:
                receipt[label]['events_core'] = core[2]
        code, count = analyze(binary, old_jar, new_jar, classpaths['baseline'], classpaths['candidate'], output)
    receipt.update(status='PASS' if code == 0 else 'BREAKING', findings=count)
    return code


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--component', required=True, choices=PUB.COMPONENTS)
    parser.add_argument('--bundle', required=True, type=lambda s: Path(s).resolve())
    parser.add_argument('--dependency-bundle', type=lambda s: Path(s).resolve())
    parser.add_argument('--output', required=True, type=lambda s: Path(s).resolve())
    args = parser.parse_args()
    try:
        args.output.mkdir(parents=True)
    except OSError as error:
        parser.exit(2, f'ERROR: use a fresh report directory ({error.strerror})\n')
    receipt = {'schema': 1, 'component': args.component, 'status': 'ERROR'}
    try:
        code = check(args, args.output, receipt)
    except (ValueError, KeyError, OSError, subprocess.SubprocessError, ET.ParseError) as error:
        receipt['error'] = str(error) if isinstance(error, ValueError) else type(error).__name__
        print(f"ERROR: {receipt['error']}", file=sys.stderr)
        code = 2
    finally:
        receipt['sha256'] = {path.name: PUB.digest(path.read_bytes()) for path in sorted(args.output.iterdir())}
        (args.output / 'receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
    print(f"{receipt['status']} {args.component} ({args.output})")
    return code


if __name__ == '__main__':
    sys.exit(main())
