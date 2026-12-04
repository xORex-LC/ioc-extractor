#!/usr/bin/env python3
"""Offline contracts for the license policy and its packaged input boundary."""

from collections import defaultdict
import hashlib
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile


ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("release_licenses", ROOT / "tools/ci/release-licenses.py")
LICENSES = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(LICENSES)


def jar_bytes(files):
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, "w") as archive:
        for name, value in files.items():
            archive.writestr(name, value)
    return stream.getvalue()


class ReleaseLicensesTest(unittest.TestCase):
    def setUp(self):
        self.policy = json.loads((LICENSES.POLICY / "policy.json").read_text())

    def test_normalizes_and_flags_declarations_without_choosing_an_alternative(self):
        self.assertEqual(LICENSES.license_record("org.example:library:1", ["Apache 2.0"], self.policy)
                         ["expression"], "Apache-2.0")
        for labels in (["GPL-3.0-only"], ["Unknown"], ["MIT", "LGPL-2.1-only"]):
            with self.subTest(labels=labels), self.assertRaisesRegex(ValueError, "potentially incompatible"):
                LICENSES.license_record("org.example:library:1", labels, self.policy)
        jna = "net.java.dev.jna:jna:5.19.1"
        self.assertEqual(
            LICENSES.license_record(jna, ["Apache-2.0", "LGPL-2.1-or-later"], self.policy)["expression"],
            "Apache-2.0 OR LGPL-2.1-or-later")
        with self.assertRaisesRegex(ValueError, "license declarations changed"):
            LICENSES.license_record(jna, ["Apache-2.0"], self.policy)

    def test_uses_the_two_packaged_inputs_and_preserves_distinct_upstream_files(self):
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            license_files = {"META-INF/LICENSE.txt": "complete test license", "META-INF/NOTICE.txt": "app notice"}
            libraries = {
                "BOOT-INF/lib/sample-1.jar": jar_bytes(license_files),
                "BOOT-INF/lib/spring-boot-jarmode-tools-4.0.8.jar": jar_bytes(license_files),
                "META-INF/MANIFEST.MF": "Spring-Boot-Version: 4.0.8\n",
                "org/springframework/boot/loader/Test.class": b"loader",
            }
            app = root / "app.jar"
            app.write_bytes(jar_bytes(libraries))
            worker = root / "worker.jar"
            worker_metadata = "META-INF/maven/org.example/shaded/pom.properties"
            worker.write_bytes(jar_bytes({worker_metadata: "version=2\n"}))
            dependencies = root / "dependencies"
            staged = dependencies / "org/example/shaded/2/shaded-2.jar"
            staged.parent.mkdir(parents=True)
            staged.write_bytes(jar_bytes({"META-INF/NOTICE.txt": "shine"}))
            components = defaultdict(dict)
            inventory = LICENSES.app_components(app, {
                "org.example:sample:1": ["Apache-2.0"],
                "org.example:shaded:2": ["Apache-2.0"],
                "org.example:unit-test-only:1": ["MIT"],
            }, components)
            LICENSES.worker_components(worker, dependencies, components)
            output = root / "reports"
            LICENSES.save_outputs(output, components, inventory, self.policy, app, worker)
            index = (output / "THIRD-PARTY-RELEASE.txt").read_text()
            self.assertIn(f"ioc-app.jar SHA-256: {hashlib.sha256(app.read_bytes()).hexdigest()}", index)
            self.assertIn("org.example:shaded:2 | Apache-2.0 | parser-worker/shaded-2.jar", index)
            self.assertNotIn("unit-test-only", index)
            with zipfile.ZipFile(output / "THIRD-PARTY-LICENSES.zip") as notices:
                self.assertEqual(notices.read("components/org.example/sample/1/application/sample-1.jar/"
                                              "META-INF/NOTICE.txt"), b"app notice")
                self.assertEqual(notices.read("components/org.example/shaded/2/parser-worker/shaded-2.jar/"
                                              "META-INF/NOTICE.txt"), b"shine")
                self.assertIn("texts/Apache-2.0.txt", notices.namelist())
            with patch.object(LICENSES, "POLICY", root):
                with self.assertRaisesRegex(ValueError, "license review required"):
                    LICENSES.save_outputs(root / "failed", components, inventory, self.policy, app, worker)
            self.assertFalse((root / "failed").exists())


if __name__ == "__main__":
    unittest.main()
