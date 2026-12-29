"""Contract checks use a synthetic checkout and never target the caller's repository."""
import contextlib
import hashlib
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import workspace

TOOLS = Path(__file__).resolve().parent


class Checkout(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.env = {k: v for k, v in os.environ.items()
                    if not k.startswith("GIT_") and k not in ("APPROVED_SHA256", "EXCLUSIVE_TASK")}
        self.env.update(GIT_CONFIG_GLOBAL=os.devnull, GIT_CONFIG_NOSYSTEM="1", TASK="demo")
        self.git("init", "-q")
        (self.root / ".gitignore").write_text(".dev/\n")
        self.git("add", ".gitignore")
        self.git("-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                 "commit", "-qm", "base")
        self.task = self.root / ".dev/workspace/demo"
        self.task.parent.mkdir(parents=True, mode=0o700)
        self.task.mkdir(mode=0o700)
        self.a = self.task / "a.txt"
        self.a.write_text("test")

    def git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.root, env=self.env, timeout=10)

    def cli(self, *args, ok=True, tool="workspace"):
        proc = subprocess.run([sys.executable, "-B", TOOLS / (tool + ".py"), *args],
                              env=self.env, cwd=self.root, text=True, capture_output=True, timeout=10)
        self.assertEqual(proc.returncode == 0, ok, proc.stdout + proc.stderr)
        return proc.stdout + proc.stderr

    def register(self, *names, ok=True):
        return self.cli("register", "--owner", "tester", "--purpose", "probe",
                        "--review", "now", "--replacement", "regenerate fixture",
                        *(names or ("a.txt",)), ok=ok)

    def approve(self):
        self.env.update(EXCLUSIVE_TASK="demo",
                        APPROVED_SHA256=self.cli("preview").split("plan_sha256 ")[1].strip())

    def test_exact_consent_and_no_replay(self):
        self.register()
        preview = self.cli("preview")
        self.assertEqual(preview, self.cli("preview"))
        self.assertEqual(self.cli("audit"), preview)
        self.cli("clean", ok=False)
        self.env.update(APPROVED_SHA256="0"*64, EXCLUSIVE_TASK="demo")
        self.cli("clean", ok=False)
        self.assertEqual(self.a.read_text(), "test")
        self.approve()
        self.cli("clean")
        self.assertFalse(self.a.exists())
        self.cli("clean", ok=False)
        log = (self.task / workspace.JOURNAL).read_text().splitlines()
        self.assertEqual(json.loads(log[-2]), {"removed": "a.txt"})
        self.assertIn("complete", json.loads(log[-1]))

    def test_new_data_and_same_length_change(self):
        self.register()
        self.approve()
        old = self.a.stat()
        self.a.write_text("edit")
        os.utime(self.a, ns=(old.st_atime_ns, old.st_mtime_ns))
        self.cli("clean", ok=False)
        self.assertEqual(self.a.read_text(), "edit")

    def test_unknown_and_tracked(self):
        self.cli("preview", ok=False)
        self.register()
        self.approve()
        extra = self.task / "new"
        extra.write_text("valuable")
        self.cli("clean", ok=False)
        extra.unlink()
        self.git("add", "-f", ".dev/workspace/demo/a.txt")
        self.a.write_text("unsaved")
        self.assertIn("tracked", self.cli("clean", ok=False))
        self.assertTrue(self.a.exists())

    def test_open_writer(self):
        self.register()
        self.approve()
        with self.a.open("r+"):
            self.cli("clean", ok=False)
        self.assertTrue(self.a.exists())
        self.assertFalse((self.task / workspace.JOURNAL).exists())

    def test_links_and_boundary(self):
        outside = self.root / "outside"
        self.a.rename(outside)
        self.a.symlink_to(outside)
        self.register(ok=False)
        self.a.unlink()
        os.link(outside, self.a)
        self.register(ok=False)
        self.cli("audit", "--task", "../demo", ok=False)
        self.task.rename(self.task.parent / "other")
        self.task.symlink_to("other")
        self.register(ok=False)
        self.assertEqual(outside.read_text(), "test")

    def test_worktree(self):
        self.git("worktree", "add", "-q", "--detach", ".dev/workspace/live", "HEAD")
        self.assertIn("live worktree", self.cli("preview", "--task", "live", ok=False))

    def test_interruption_preserves_uncertain_and_later_files(self):
        for name in ("b", "c"):
            (self.task / name).write_text(name)
        self.register("a.txt", "b", "c")
        self.approve()
        unlink = os.unlink

        def interrupt(name, **kwargs):
            if name == "b":
                raise OSError("fault")
            unlink(name, **kwargs)

        with contextlib.chdir(self.root), patch.dict(os.environ, self.env, clear=True):
            with workspace.directory("demo") as fd:
                record = workspace.audit(fd, "demo")
                digest = hashlib.sha256(workspace.encode(record)).hexdigest()
                with patch.object(os, "unlink", interrupt), self.assertRaisesRegex(OSError, "fault"):
                    workspace.apply(fd, "demo", record, digest)
        self.assertFalse(self.a.exists())
        self.assertEqual(json.loads((self.task / workspace.JOURNAL).read_text().splitlines()[-1]),
                         {"pending": "b"})
        self.cli("clean", ok=False)
        self.assertTrue(all((self.task / name).exists() for name in ("b", "c")))

    def test_report_deduplicates_and_does_not_follow_links(self):
        os.link(self.a, self.task / "hard")
        (self.task / "link").symlink_to(self.root)
        rows = self.cli("report").splitlines()
        group = next(row for row in rows if row.endswith('".dev/workspace"'))
        self.assertEqual(group.split("\t")[2], "1")
        self.assertEqual(int(group.split("\t")[1]), sum(p.lstat().st_size for p in
                         (self.task.parent, self.task, self.a, self.task / "link")))

    def check_docs(self, content, ok):
        (self.root / ".hidden.md").write_text(content)
        self.git("add", ".hidden.md")
        return self.cli(tool="references", ok=ok)

    def test_markdown_html_and_index(self):
        (self.root / "a b.md").write_text('# Раздел\n\n# Раздел\n\n<a id="old"></a>')
        self.git("add", "a b.md")
        (self.root / "a b.md").write_text("unstaged")
        self.check_docs('Run and write `.dev/result`.\n\n[doc][ref]\n\n'
                        '[ref]: a%20b.md#раздел-1\n\n<img src="a%20b.md">\n\n'
                        '[alias](a%20b.md#old)\n\n[dir](./)', True)
        for link in ("[x](.dev/workspace/demo/a.txt)", "[x][ref]\n\n[ref]: .dev/workspace/demo/a.txt",
                     "![x](missing)", "[x](a%20b.md#missing)", '<a href="file:///tmp/x">x</a>',
                     "[x](http://127.0.0.1/x)", "[x](%2e%2e/secret)", "[x](file:///tmp/x)"):
            with self.subTest(link=link):
                self.assertIn("errors=1", self.check_docs(link, False))

    def test_index_symlink(self):
        (self.root / "alias").symlink_to(".dev/workspace/demo/a.txt")
        self.git("add", "alias")
        self.assertIn("symlink", self.check_docs("[x](alias)", False))

    def test_registration_metadata_and_branch_are_bound(self):
        self.register()
        self.approve()
        self.git("switch", "-q", "-c", "another")
        self.cli("clean", ok=False)
        self.git("switch", "-q", "-")
        record = self.task / workspace.RECORD
        record.chmod(0o644)
        self.cli("clean", ok=False)
        record.chmod(0o600)
        with record.open("a") as out:
            out.write(" ")
        self.cli("clean", ok=False)
        self.assertTrue(self.a.exists())

    def test_templates_and_url_forms(self):
        for url in ("http://[::]/x", "http://[::1]/x", "http://[::ffff:127.0.0.1]/x",
                    "http://127.1/x", "http://%6cocalhost/x", "C:/local.md",
                    "https://github.com/xORex-LC/ioc-extractor/blob/main/local.md",
                    ".gitignore/../.gitignore"):
            with self.subTest(url=url):
                self.check_docs(f"[link]({url})", False)
        self.check_docs("See file:///tmp/local.md", False)
        self.assertIn("manual_review=1", self.check_docs("Evidence in `.dev/result.tsv`.", True))
        (self.root / "note.md.in").write_text("[link](missing)")
        (self.root / "note.html.j2").write_text(
            '<img src=".gitignore" srcset="absent 2x">\n\n<object data="missing"></object>')
        self.git("add", "note.md.in", "note.html.j2")
        self.assertIn("errors=3", self.cli(tool="references", ok=False))

    def test_archived_object_mode_and_anchors(self):
        (self.root / "alias").symlink_to("missing")
        (self.root / "page.md").write_text("# Page")
        self.git("add", "page.md", "alias")
        self.git("-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                 "commit", "-qm", "history")
        rev = self.git("rev-parse", "HEAD").decode().strip()
        self.git("rm", "-q", "alias")
        base = f"https://github.com/xORex-LC/ioc-extractor/blob/{rev}/"
        self.check_docs(f"[a]({base}page.md)\n\n[b]({base}page.md#page)", True)
        self.check_docs(f"[x]({base}alias)", False)
