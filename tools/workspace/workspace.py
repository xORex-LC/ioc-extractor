"""Linux checkout accounting and narrowly scoped disposable file management."""
import argparse
import contextlib
import fcntl
import hashlib
import json
import os
import re
import signal
import stat
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path

DIRECTORY = os.O_DIRECTORY | os.O_NOFOLLOW
READ = os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK
NAME = re.compile(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,119}")
RECORD = ".resources.json"
JOURNAL = ".application.jsonl"


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def git(*args):
    return subprocess.check_output(["git", "--no-optional-locks", *args]).decode().strip()


def timestamp():
    return datetime.now(timezone.utc).isoformat()


def encode(obj):
    return json.dumps(obj, sort_keys=True, separators=(",", ":")).encode()


def mount(fd):
    for line in Path(f"/proc/self/fdinfo/{fd}").read_text().splitlines():
        if line.startswith("mnt_id:"):
            return int(line.split()[1])
    raise ValueError("mount identity unavailable")


@contextlib.contextmanager
def opened(parent, name, flags):
    fd = os.open(name, flags, 0o600, dir_fd=parent)
    try:
        yield fd
    finally:
        os.close(fd)


def report():
    """Charge each inode once. Group top-level entries and immediate .dev children."""
    seen = set()
    totals = {}
    skipped = []
    with opened(None, ".", DIRECTORY) as root:
        device = os.fstat(root).st_dev
        boundary = mount(root)

        def visit(fd, path, group):
            for name in sorted(os.listdir(fd)):
                rel = path + name
                bucket = rel if path in ("", ".dev/") else group
                s = os.stat(name, dir_fd=fd, follow_symlinks=False)
                if s.st_dev != device:
                    skipped.append(rel)
                    continue
                key = s.st_dev, s.st_ino
                if key in seen:
                    continue
                if stat.S_ISDIR(s.st_mode):
                    with opened(fd, name, DIRECTORY) as sub:
                        if mount(sub) != boundary:
                            skipped.append(rel)
                            continue
                        visit(sub, rel + "/", bucket)
                seen.add(key)
                row = totals.setdefault(bucket, [0, 0, 0])
                row[0] += s.st_blocks * 512
                row[1] += s.st_size
                row[2] += int(stat.S_ISLNK(s.st_mode))

        visit(root, "", "")
        fs = os.fstatvfs(root)
        print(json.dumps(dict(utc=timestamp(), device=device, available=fs.f_bavail*fs.f_frsize,
                              skipped_mounts=skipped, root_blocks_bytes=os.fstat(root).st_blocks*512)))
        print("allocated_bytes\tapparent_bytes\tsymlinks\tpath")
        for group, row in sorted(totals.items(), key=lambda item: -item[1][0]):
            print(*row, json.dumps(group), sep="\t")


def same_owner(s):
    require(s.st_uid == os.geteuid() and not s.st_mode & 0o022, "unsafe owner or permissions")


def scope(task):
    require(NAME.fullmatch(task), "invalid task")
    rel = ".dev/workspace/" + task
    require(not git("ls-files", "--", rel), "tracked resource")
    require(git("check-ignore", "--", rel + "/") == rel + "/", "unprotected scope")
    for entry in git("worktree", "list", "--porcelain", "-z").split("\0"):
        if entry.startswith("worktree "):
            tree = Path(entry[9:])
            target = Path.cwd() / rel
            require(not tree.is_relative_to(target) and
                    (tree == Path.cwd() or not target.is_relative_to(tree)), "live worktree")
    return rel


@contextlib.contextmanager
def directory(task, lock=True):
    rel = scope(task)
    with contextlib.ExitStack() as stack:
        fd = stack.enter_context(opened(None, ".", DIRECTORY))
        boundary = mount(fd)
        for part in rel.split("/"):
            fd = stack.enter_context(opened(fd, part, DIRECTORY))
            s = os.fstat(fd)
            same_owner(s)
            require(mount(fd) == boundary, "mount boundary")
            if part != ".dev":
                require(stat.S_IMODE(s.st_mode) == 0o700, "private directory required")
        if lock:
            fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
        yield fd


def identity(s):
    return [s.st_dev, s.st_ino, s.st_uid, s.st_gid, s.st_mode, s.st_nlink,
            s.st_size, s.st_mtime_ns, s.st_ctime_ns, s.st_blocks*512]


def regular(s):
    same_owner(s)
    require(stat.S_ISREG(s.st_mode) and s.st_nlink == 1, "not a private regular file")


def snapshot(parent, name, record=False):
    before = os.stat(name, dir_fd=parent, follow_symlinks=False)
    regular(before)
    require(before.st_size <= (1024**2 if record else 1024**3), "file too large")
    with opened(parent, name, READ) as fd:
        require(mount(fd) == mount(parent) and identity(os.fstat(fd)) == identity(before),
                "file changed or mounted")
        fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
        digest = hashlib.sha256()
        contents = bytearray()
        remaining = before.st_size
        while remaining:
            block = os.read(fd, min(remaining, 1024**2))
            require(block, "short read")
            remaining -= len(block)
            digest.update(block)
            if record:
                contents.extend(block)
        require(identity(os.fstat(fd)) == identity(before), "changed while reading")
    if record:
        obj = json.loads(contents)
        require(stat.S_IMODE(before.st_mode) == 0o600 and encode(obj) + b"\n" == contents,
                "registration must be canonical and private")
        require(isinstance(obj, dict) and "receipt" not in obj, "invalid registration")
        obj["receipt"] = identity(before)
        return obj
    return [identity(before), digest.hexdigest()]


def plan(fd, task, names):
    require(0 < len(names) <= 256 and len(set(names)) == len(names), "invalid selection")
    require(all(NAME.fullmatch(n) for n in names), "invalid file name")
    require(not any(re.search(r"\.(db|sqlite3?|key|pem|gpg|bundle)([-.].*)?$", n, re.I)
                    for n in names), "protected file type")
    require(set(os.listdir(fd)) - {RECORD} == set(names), "unknown or missing resources")
    s = os.fstat(fd)
    return dict(version=1, task=task, root=os.getcwd(), head=git("rev-parse", "HEAD"),
                branch=git("symbolic-ref", "--quiet", "HEAD"),
                directory=[s.st_dev, s.st_ino, s.st_uid], files={n: snapshot(fd, n) for n in names})


def write_line(fd, obj):
    line = encode(obj) + b"\n"
    require(os.write(fd, line) == len(line), "incomplete record")
    os.fsync(fd)


def register(fd, args):
    details = {key: getattr(args, key).strip() for key in ("owner", "purpose", "review", "replacement")}
    require(all(0 < len(v) <= 256 for v in details.values()), "missing or excessive metadata")
    record = dict(plan=plan(fd, args.task, args.files), created=timestamp(), **details)
    with opened(fd, RECORD, os.O_CREAT | os.O_EXCL | os.O_WRONLY) as out:
        write_line(out, record)
    os.fsync(fd)


def audit(fd, task):
    record = snapshot(fd, RECORD, True)
    require(all(isinstance(record[k], str) and record[k].strip()
                for k in ("owner", "purpose", "review", "replacement", "created")), "unknown owner")
    expected = record["plan"]
    require(plan(fd, task, sorted(expected["files"])) == expected, "registration drift")
    return record


def lease_break(_number, _frame):
    raise ValueError("concurrent write requested")


def apply(fd, task, record, digest):
    require(os.getenv("APPROVED_SHA256") == digest and os.getenv("EXCLUSIVE_TASK") == task,
            "explicit approval and exclusive access required")
    files = record["plan"]["files"]
    with contextlib.ExitStack() as stack:
        previous = signal.signal(signal.SIGIO, lease_break)
        stack.callback(signal.signal, signal.SIGIO, previous)
        leases = {}
        for name, (expected, _) in files.items():
            resource = stack.enter_context(opened(fd, name, READ))
            require(identity(os.fstat(resource)) == expected, "changed before lease")
            fcntl.fcntl(resource, fcntl.F_SETLEASE, fcntl.F_RDLCK)
            leases[name] = resource
        require(audit(fd, task) == record, "changed after preview")
        consume(fd, task, record, digest, leases)


def consume(fd, task, record, digest, leases):
    files = record["plan"]["files"]
    with opened(fd, JOURNAL, os.O_CREAT | os.O_EXCL | os.O_WRONLY) as journal:
        write_line(journal, dict(approved=digest, utc=timestamp()))
        os.fsync(fd)
        remaining = set(files)
        for name in sorted(files):
            write_line(journal, dict(pending=name))
            with directory(task, lock=False) as current:
                require(os.path.samestat(os.fstat(fd), os.fstat(current)), "moved task")
            require(git("rev-parse", "HEAD") == record["plan"]["head"] and
                    git("symbolic-ref", "--quiet", "HEAD") == record["plan"]["branch"],
                    "changed revision or branch")
            require(set(os.listdir(fd)) == remaining | {RECORD, JOURNAL}, "unexpected change")
            require(snapshot(fd, RECORD, True) == record, "changed registration")
            require(snapshot(fd, name) == files[name], "file drift")
            require(identity(os.stat(name, dir_fd=fd, follow_symlinks=False)) == files[name][0],
                    "replaced file")
            require(fcntl.fcntl(leases[name], fcntl.F_GETLEASE) == fcntl.F_RDLCK, "lease lost")
            os.unlink(name, dir_fd=fd)
            os.fsync(fd)
            remaining.remove(name)
            write_line(journal, dict(removed=name))
        write_line(journal, dict(complete=timestamp()))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="action", required=True)
    commands.add_parser("report")
    for action in ("register", "audit", "preview", "clean"):
        cmd = commands.add_parser(action)
        cmd.add_argument("--task", default=os.getenv("TASK", ""))
        if action == "register":
            for key in ("owner", "purpose", "review", "replacement"):
                cmd.add_argument("--" + key, required=True)
            cmd.add_argument("files", nargs="+")
    args = parser.parse_args()
    require(not git("rev-parse", "--show-prefix"), "run from repository root")
    if args.action == "report":
        report()
        return
    with directory(args.task) as fd:
        if args.action == "register":
            register(fd, args)
        record = audit(fd, args.task)
        digest = hashlib.sha256(encode(record)).hexdigest()
        print(json.dumps(record, sort_keys=True))
        print("allocated_bytes", sum(f[0][-1] for f in record["plan"]["files"].values()))
        print("plan_sha256", digest, flush=True)
        if args.action == "clean":
            apply(fd, args.task, record, digest)
            print("complete")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, TypeError, KeyError, subprocess.CalledProcessError) as exc:
        sys.exit(f"stopped: {exc}. Check any application journal before retrying.")
