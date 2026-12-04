#!/usr/bin/env python3
"""Build a license inventory from the two application executables and shade inputs."""

import argparse
from collections import defaultdict
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import re
import sys
import zipfile


ROOT = Path(__file__).resolve().parents[2]
POLICY = ROOT / "packaging/licenses"
OWN_GROUPS = {"com.iocextractor", "io.github.xorex-lc"}
BOOT_GROUP = "org.springframework.boot"
COORDINATE = re.compile(r"\(([\w.-]+):([\w.-]+):([\w.+-]+) - .*\)$")
MAVEN_ENTRY = re.compile(r"META-INF/maven/([^/]+)/([^/]+)/pom.properties")
LEGAL_NAME = re.compile(
    r"(?:licen[cs]e|copies|copying|copyright|notice|third[-_ ]?party|dependencies|"
    r"about|al2\.0|lgpl2\.1)(?:[._ -].*|$)", re.IGNORECASE,
)
LICENSE_NAME = re.compile(r"licen[cs]e|copying|al2\.0|lgpl2\.1", re.IGNORECASE)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def file_sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def read_inventory():
    inventory = {}
    for line in (ROOT / "THIRD-PARTY-NOTICES.txt").read_text(encoding="utf-8").splitlines():
        if not line.startswith("     ("):
            continue
        match = COORDINATE.search(line)
        require(match, f"invalid Maven notice row: {line}")
        labels = []
        prefix = line[:match.start()].strip()
        while prefix.startswith("("):
            depth = 1
            for index, character in enumerate(prefix[1:], 1):
                depth += (character == "(") - (character == ")")
                if not depth:
                    break
            require(depth == 0, f"unbalanced license label: {line}")
            labels.append(prefix[1:index])
            prefix = prefix[index + 1:].lstrip()
        require(labels, f"missing license labels: {line}")
        coord = ":".join(match.groups())
        require(coord not in inventory, f"duplicate coordinate in Maven notice: {coord}")
        inventory[coord] = labels
    require(inventory, "Maven notice inventory is empty")
    return inventory


def maven_coordinates(jar):
    result = set()
    for name in jar.namelist():
        match = MAVEN_ENTRY.fullmatch(name)
        if not match:
            continue
        version = re.search(rb"^version=([\w.+-]+)\s*$", jar.read(name), re.MULTILINE)
        require(version, f"missing Maven version: {name}")
        result.add(":".join((*match.groups(), version[1].decode("ascii"))))
    return result


def collect_files(jar):
    files = {}
    for member in jar.infolist():
        path = PurePosixPath(member.filename)
        if member.is_dir() or not LEGAL_NAME.fullmatch(path.name):
            continue
        require(not path.is_absolute() and ".." not in path.parts and "\\" not in member.filename,
                f"unsafe legal resource path: {member.filename}")
        require(member.filename not in files, f"duplicate legal resource: {member.filename}")
        files[member.filename] = jar.read(member)
    return files


def app_components(app, inventory, components):
    with zipfile.ZipFile(app) as jar:
        manifest = jar.read("META-INF/MANIFEST.MF")
        version = re.search(rb"^Spring-Boot-Version: ([\w.+-]+)\s*$", manifest, re.MULTILINE)
        require(version, "application JAR has no Spring Boot version")
        boot = version[1].decode("ascii")
        jarmode = f"{BOOT_GROUP}:spring-boot-jarmode-tools:{boot}"
        loader = f"{BOOT_GROUP}:spring-boot-loader:{boot}"
        inventory = inventory | {jarmode: ["Apache-2.0"], loader: ["Apache-2.0"]}
        by_name = {}
        for coord in inventory:
            _, artifact, version = coord.split(":")
            by_name.setdefault(f"{artifact}-{version}.jar", []).append(coord)
        loader_files = None
        for member in sorted(jar.namelist()):
            if not member.startswith("BOOT-INF/lib/") or not member.endswith(".jar"):
                continue
            with zipfile.ZipFile(io.BytesIO(jar.read(member))) as library:
                metadata = maven_coordinates(library)
                filename = PurePosixPath(member).name
                matches = by_name.get(filename, [])
                if len(matches) != 1:
                    matches = [coord for coord in metadata if coord in inventory
                               and filename.startswith("-".join(coord.split(":")[1:]))]
                if not matches and any(coord.split(":")[0] in OWN_GROUPS for coord in metadata):
                    continue
                require(len(matches) == 1, f"no unique Maven coordinate for {member}: {matches}")
                coord = matches[0]
                files = collect_files(library)
                components[coord][f"application/{filename}"] = files
                if coord == jarmode:
                    loader_files = {name: files[name] for name in ("META-INF/LICENSE.txt", "META-INF/NOTICE.txt")}
        require(loader_files, "Spring Boot loader license evidence is unavailable")
        require(any(name.startswith("org/springframework/boot/loader/") for name in jar.namelist()),
                "application JAR has no Spring Boot loader")
        components[loader]["application/boot-loader"] = loader_files
    return inventory


def worker_components(worker, dependencies, components):
    staged = set()
    with zipfile.ZipFile(worker) as jar:
        actual = {coord for coord in maven_coordinates(jar) if coord.split(":")[0] not in OWN_GROUPS}
        require(actual, "worker JAR has no third-party Maven metadata")
        worker_names = set(jar.namelist())
        for path in sorted(dependencies.rglob("*.jar")):
            *group, artifact, version, _ = path.relative_to(dependencies).parts
            coord = ":".join((".".join(group), artifact, version))
            with zipfile.ZipFile(path) as source:
                if coord not in actual:
                    # Some upstream JARs omit Maven metadata. Compare actual class bytes.
                    require(any(jar.read(name) == source.read(name)
                                for name in source.namelist()
                                if name.endswith(".class") and name in worker_names),
                            f"staged dependency absent from the shaded worker: {coord}")
                components[coord][f"parser-worker/{path.name}"] = collect_files(source)
                staged.add(coord)
    require(staged, "worker license inputs are missing; run a clean Maven package")
    require(actual <= staged, f"shaded worker has unstaged dependencies: {', '.join(sorted(actual - staged))}")


def license_record(coord, declarations, policy):
    review = policy["review"].get(coord)
    if review:
        require(sorted(review["names"]) == sorted(declarations), f"license declarations changed: {coord}")
        return review
    aliases = {name: identifier for identifier, names in policy["aliases"].items() for name in names}
    require(len(declarations) == 1 and declarations[0] in aliases,
            f"unknown, multiple or potentially incompatible licenses for {coord}: {declarations}")
    identifier = aliases[declarations[0]]
    return {"expression": identifier, "text": [identifier]}


def save_outputs(output, components, inventory, policy, app, worker):
    reports = [
        "IOC Extractor — Third-party release inventory",
        "",
        f"ioc-app.jar SHA-256: {file_sha256(app)}",
        f"ioc-parser-worker.jar SHA-256: {file_sha256(worker)}",
        "",
        "Scope: libraries inside the application JAR and compiled into the parser worker.",
        "SPDX OR denotes upstream alternatives. Review entries identify special terms",
        "and keep upstream attribution alongside the applicable license texts.",
        "",
    ]
    notices = {"LICENSE": (ROOT / "LICENSE").read_bytes()}
    errors = []
    for coord, locations in sorted(components.items()):
        try:
            require(coord in inventory, f"dependency is absent from the Maven inventory: {coord}")
            record = license_record(coord, inventory[coord], policy)
            path = "components/" + coord.replace(":", "/")
            texts = record.get("text", [])
            files = record.get("files", []) + policy["supplements"].get(coord, [])
            for identifier in texts:
                name = f"texts/{identifier}.txt"
                notices[name] = (POLICY / name).read_bytes()
            for filename in files:
                notices[f"{path}/upstream/{filename}"] = (POLICY / "upstream" / filename).read_bytes()
            for location, resources in sorted(locations.items()):
                for filename, contents in resources.items():
                    notices[f"{path}/{location}/{filename}"] = contents
            require(texts or files or any(LICENSE_NAME.match(PurePosixPath(name).name)
                                          for resources in locations.values() for name in resources),
                    f"no license text found for {coord}")
            reports += [f"{coord} | {record['expression']} | {', '.join(sorted(locations))}"]
            if texts:
                reports.append("  License text: " + ", ".join(f"texts/{text}.txt" for text in texts))
            if any(locations.values()) or files:
                reports.append(f"  Upstream terms and notices: {path}/")
            if evidence := record.get("evidence"):
                reports.append(f"  Upstream evidence: {evidence}")
        except (ValueError, FileNotFoundError) as error:
            errors.append(str(error))
    require(not errors, "license review required:\n  " + "\n  ".join(errors))
    output.mkdir(parents=True, exist_ok=True)
    index = "\n".join(reports) + "\n"
    (output / "THIRD-PARTY-RELEASE.txt").write_text(index, encoding="utf-8", newline="\n")
    notices["THIRD-PARTY-RELEASE.txt"] = index.encode("utf-8")
    with zipfile.ZipFile(output / "THIRD-PARTY-LICENSES.zip", "w") as archive:
        for name, contents in sorted(notices.items()):
            # Fixed ZIP metadata keeps the support files reproducible.
            archive.writestr(zipfile.ZipInfo(name), contents, compress_type=zipfile.ZIP_DEFLATED)
    print(f"Recorded {len(components)} packaged dependencies and {len(notices)} license/support files")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    app_target = ROOT / "bootstrap/ioc-app/target"
    parser.add_argument("--jar", type=Path)
    parser.add_argument("--worker", type=Path, default=app_target / "ioc-parser-worker.jar")
    parser.add_argument("--worker-dependencies", type=Path,
                        default=ROOT / "bootstrap/ioc-parser-worker/target/license-inputs")
    parser.add_argument("--output", type=Path, default=ROOT / "target/release-licenses")
    args = parser.parse_args()
    try:
        app = args.jar
        if app is None:
            jars = sorted(app_target.glob("ioc-app-*.jar"))
            require(len(jars) == 1, "expected one application JAR; run a clean package or pass --jar")
            app = jars[0]
        components = defaultdict(dict)
        inventory = app_components(app, read_inventory(), components)
        worker_components(args.worker, args.worker_dependencies, components)
        policy = json.loads((POLICY / "policy.json").read_text(encoding="utf-8"))
        save_outputs(args.output, components, inventory, policy, app, args.worker)
    except (ValueError, OSError, KeyError, zipfile.BadZipFile) as error:
        print(f"release license inventory: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
