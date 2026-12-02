#!/usr/bin/env python3
"""Exercise the API gate with Java 21 JARs and the installed, pinned Roseau."""

import importlib.util
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.dont_write_bytecode = True
SPEC = importlib.util.spec_from_file_location('library_api', Path(__file__).parents[1] / 'ci/library-api.py')
API = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(API)


class LibraryApiTest(unittest.TestCase):
    def setUp(self):
        self.work = Path(self.enterContext(tempfile.TemporaryDirectory()))

    def fixture(self, name, declaration):
        directory = self.work / name
        directory.mkdir()
        source = directory / 'Example.java'
        source.write_text('package fixture; public ' + declaration)
        classes = directory / 'classes'
        javac, jar = (str(Path(os.environ['JAVA_HOME']) / 'bin' / name) if os.environ.get('JAVA_HOME') else name
                      for name in ('javac', 'jar'))
        subprocess.run([javac, '--release', '21', '-d', classes, source], check=True, timeout=30)
        archive = directory / 'library.jar'
        subprocess.run([jar, '--create', '--file', archive, '-C', classes, '.'], check=True, timeout=30)
        return archive

    def compare(self, name, old, new):
        reports = self.work / name
        reports.mkdir()
        binary, _ = API.tool()
        code, count = API.analyze(binary, old, new, [], [], reports)
        return code, count, json.loads((reports / 'report.json').read_text())

    def test_detects_removed_unused_method_and_allows_implementation_change(self):
        old = self.fixture('old', 'class Example { public int value() { return 1; } }')
        safe = self.fixture('safe', 'class Example { public int value() { return 2; } }')
        removed = self.fixture('removed', 'class Example {}')
        self.assertEqual(self.compare('pass', old, safe), (0, 0, []))
        code, count, findings = self.compare('break', old, removed)
        self.assertEqual((code, count), (1, 1))
        self.assertEqual(findings[0]['kind'], 'EXECUTABLE_REMOVED')
        self.assertEqual(findings[0]['impactedSymbol'], 'fixture.Example.value()')
        self.assertTrue(findings[0]['sourceBreaking'] and findings[0]['binaryBreaking'])

    def test_source_only_spi_change_fails(self):
        old = self.fixture('old', 'interface Example { void run(); }')
        new = self.fixture('new', 'interface Example { void run(); void close(); }')
        code, count, findings = self.compare('break', old, new)
        self.assertEqual((code, count), (1, 1))
        self.assertEqual(findings[0]['kind'], 'TYPE_NEW_ABSTRACT_METHOD')
        self.assertTrue(findings[0]['sourceBreaking'])
        self.assertFalse(findings[0]['binaryBreaking'])

    def test_missing_baseline_cannot_report_success(self):
        new = self.fixture('new', 'class Example {}')
        with self.assertRaisesRegex(ValueError, 'Roseau baseline failed'):
            self.compare('error', self.work / 'missing.jar', new)
        self.assertFalse((self.work / 'error/report.json').exists())

    def test_published_baseline_hash_is_verified_before_analysis(self):
        records = json.loads(API.BASELINES.read_text())
        with patch.object(API.PUB, 'request', return_value=b'unexpected bytes'), \
                self.assertRaisesRegex(ValueError, 'baseline checksum mismatch'):
            API.baseline('events', records, self.work)
        self.assertEqual(list(self.work.iterdir()), [])


if __name__ == '__main__':
    unittest.main()
