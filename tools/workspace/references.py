"""Offline local reference check over Git index objects. Run from the repository root."""
import ipaddress
import os
import posixpath
import re
import socket
import subprocess
import sys
import unicodedata
from collections import Counter
from html.parser import HTMLParser
from pathlib import PurePosixPath
from urllib.parse import unquote, urlsplit

from markdown_it import MarkdownIt

HTML = tuple(ext + suffix for ext in (".html", ".htm") for suffix in ("", ".in", ".j2"))
DOCS = HTML + tuple(ext + suffix for ext in (".md", ".markdown") for suffix in ("", ".in", ".j2"))
PROOF = re.compile(r"(?i)(?:evidence|proof|свидетельств\w*|доказательств\w*)"
                   r".{0,55}?(?:\.dev/|docs/worknotes?/)")
GIT = ["git", "--no-replace-objects"]
ENV = dict(os.environ, GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="")


def git(*args):
    return subprocess.check_output([*GIT, *args], env=ENV)


def index():
    if git("rev-parse", "--show-prefix").strip():
        raise ValueError("run from repository root")
    files = {}
    for entry in git("ls-files", "--stage", "-z").decode().split("\0")[:-1]:
        info, path = entry.split("\t", 1)
        mode, oid, stage = info.split()
        if stage != "0" or mode not in ("100644", "100755"):
            raise ValueError(f"unmerged, symlink or unsupported entry {path!r}")
        files[path] = oid
    if not files:
        raise ValueError("empty index")
    return files


def blobs(files):
    with subprocess.Popen([*GIT, "cat-file", "--batch"], env=ENV,
                          stdin=subprocess.PIPE, stdout=subprocess.PIPE) as proc:
        for path, oid in files.items():
            proc.stdin.write(oid.encode() + b"\n")
            proc.stdin.flush()
            key, kind, size = proc.stdout.readline().split()
            if key.decode() != oid or kind != b"blob" or int(size) > 64 * 1024**2:
                raise ValueError(f"unsupported object {path!r}")
            body = proc.stdout.read(int(size))
            if proc.stdout.read(1) != b"\n":
                raise ValueError("truncated Git response")
            yield path, body
        proc.stdin.close()
        if proc.wait():
            raise ValueError("incomplete Git read")


class Html(HTMLParser):
    def __init__(self):
        super().__init__()
        self.ids = set()
        self.urls = []
        self.line = None

    def handle_starttag(self, tag, attrs):
        for key, value in attrs:
            if value and (key == "id" or (tag == "a" and key == "name")):
                self.ids.add(value)
            if value and key in ("href", "src", "poster", "action", "xlink:href"):
                self.urls.append((self.line or self.getpos()[0], value))
            if value and tag == "object" and key == "data":
                self.urls.append((self.line or self.getpos()[0], value))
            if value and key == "srcset":
                for candidate in value.split(","):
                    if candidate.strip():
                        self.urls.append((self.line or self.getpos()[0], candidate.split()[0]))


def parse(md, path, text):
    page = Html()
    if path.lower().endswith(HTML):
        page.feed(text)
    else:
        tokens = md.parse(text)
        seen = set()
        for i, token in enumerate(tokens):
            if token.map:
                page.line = token.map[0] + 1
            if token.type == "heading_open":
                title = "".join(t.content for t in tokens[i+1].children
                                if t.type in ("text", "code_inline"))
                base = "".join(c for c in title.lower() if c in " -_" or
                               unicodedata.category(c)[0] in "LNM").replace(" ", "-")
                slug = base
                n = 0
                while slug in seen:
                    n += 1
                    slug = f"{base}-{n}"
                seen.add(slug)
                page.ids.add(slug)
            if token.type == "html_block":
                page.feed(token.content)
            for child in token.children or ():
                if child.type in ("link_open", "image"):
                    page.urls.append((page.line, child.attrGet("href") or child.attrGet("src") or ""))
                elif child.type == "text":
                    for bare in re.findall(r"(?i)\b(?:file|https?)://[^\s<>]+", child.content):
                        url = urlsplit(bare)
                        if url.scheme == "file" or len(url.scheme) == 1 or local_host(url.hostname or ""):
                            page.urls.append((page.line, bare))
                elif child.type == "html_inline":
                    page.feed(child.content)
    page.close()
    return page


def local_host(host):
    host = unquote(host, errors="strict").rstrip(".").lower()
    if host in ("localhost", "0.0.0.0") or host.endswith(".localhost"):
        return True
    try:
        addr = ipaddress.ip_address(host)
    except ValueError:
        try:
            addr = ipaddress.ip_address(socket.inet_aton(host))
        except OSError:
            return False
    addr = getattr(addr, "ipv4_mapped", None) or addr
    return addr.is_loopback or addr.is_unspecified


def check(source, raw, files, dirs, pages, lines, stats):
    url = urlsplit(raw)
    if "%" in url.netloc:
        url = urlsplit(url._replace(netloc=unquote(url.netloc, errors="strict")).geturl())
    path, fragment = (unquote(s, errors="strict") for s in (url.path, url.fragment))
    if "\\" in path or any(ord(c) < 32 for c in path):
        return "invalid path"
    if url.scheme == "file" or len(url.scheme) == 1 or local_host(url.hostname or ""):
        return "local URL"
    floating = re.fullmatch(r"/xORex-LC/ioc-extractor/(?:blob|tree)/(?:main|HEAD)/(.+)", path, re.I)
    if url.hostname == "github.com" and floating:
        path = floating[1]
        source = "."
    elif url.scheme or url.netloc:
        pin = re.fullmatch(r"/xORex-LC/ioc-extractor/blob/([a-f0-9]{40}|v\d+\.\d+\.\d+)/(.+)", path, re.I)
        if url.hostname != "github.com" or not pin:
            stats["external"] += 1
            return
        stats["historical"] += 1
        rev = pin[1] if not pin[1].startswith("v") else "refs/tags/" + pin[1]
        dest = rev + ":" + pin[2]
        if dest not in lines:
            info = git("--literal-pathspecs", "ls-tree", "-z", rev, "--", pin[2])
            meta, _, target = info.partition(b"\t")
            if target != pin[2].encode() + b"\0" or meta[:6] not in (b"100644", b"100755"):
                return "missing or unsupported historical target"
            oid = meta.split()[2].decode()
            if int(git("cat-file", "-s", oid)) > 64 * 1024**2:
                return "oversized historical target"
            body = git("cat-file", "blob", oid)
            lines[dest] = len(body.splitlines())
            if dest.lower().endswith(DOCS):
                pages[dest] = parse(parser(), dest, body.decode())
    if not (url.scheme or url.netloc) or (url.hostname == "github.com" and floating):
        stats["local"] += 1
        if path.startswith("/") or re.match("^[A-Za-z]:", path):
            return "absolute path"
        dest = posixpath.dirname(source) or "."
        for part in path.split("/"):
            if dest not in dirs:
                return "non-directory path component"
            dest = posixpath.normpath(posixpath.join(dest, part))
        if not path:
            dest = source
        if dest not in files and dest not in dirs:
            return "absent from index"
        if path.endswith("/") and dest not in dirs:
            return "not a directory"
    if fragment:
        stats["fragments"] += 1
        if dest in pages and fragment in pages[dest].ids:
            return
        match = re.fullmatch(r"L([0-9]+)(?:-L([0-9]+))?", fragment)
        if match and 1 <= int(match[1]) <= int(match[2] or match[1]) <= lines.get(dest, 0):
            if dest in pages:
                stats["markdown_source_lines"] += 1
                print(f"{source!r}: source line only, verify rendered navigation")
            return
        return "unknown fragment"


def parser():
    md = MarkdownIt("commonmark").enable(["table", "strikethrough"])
    # Inspect even file: links normally suppressed by the renderer.
    md.validateLink = lambda url: True
    return md


def main():
    files = index()
    dirs = {str(d) for f in files for d in PurePosixPath(f).parents}
    md = parser()
    stats = Counter(files=len(files))
    pages, lines = {}, {}
    for path, body in blobs(files):
        lines[path] = len(body.splitlines())
        if path.lower().endswith(DOCS):
            text = body.decode()
            for n, line in enumerate(text.splitlines(), 1):
                if PROOF.search(line):
                    print(f"{path!r}:{n}: review local evidence wording")
                    stats["manual_review"] += 1
            pages[path] = parse(md, path, text)
            stats["documents"] += 1
    for source, page in list(pages.items()):
        for line, raw in page.urls:
            issue = check(source, raw, files, dirs, pages, lines, stats)
            if issue:
                print(f"{source!r}:{line}: {issue}")
                stats["errors"] += 1
    if index() != files:
        raise ValueError("index changed during check")
    print(" ".join(f"{key}={value}" for key, value in sorted(stats.items())))
    return int(bool(stats["errors"]))


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, ValueError, subprocess.CalledProcessError) as exc:
        sys.exit(f"incomplete reference check: {exc}")
