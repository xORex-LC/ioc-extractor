#!/usr/bin/env python3
"""Publish one read-only IOC time observation from the host's chronyd."""

import argparse
import fcntl
import ipaddress
import os
import re
import subprocess
import tempfile
import time
import uuid
from decimal import Decimal
from pathlib import Path


VERSION = "ioc-host-time-v1"
MAX_EXCHANGE_NS = 250_000_000
WALL_TOLERANCE_NS = 5_000_000
MAX_REFERENCE_AGE_NS = 120_000_000_000
DECIMAL_SECONDS = re.compile(r"[+-]?[0-9]{1,10}(?:\.[0-9]{1,9})?")


def nanoseconds(value):
    if not DECIMAL_SECONDS.fullmatch(value):
        raise ValueError("Invalid Chrony timing field")
    return int(Decimal(value) * 1_000_000_000)


def elapsed_basis():
    boot = uuid.UUID(Path("/proc/sys/kernel/random/boot_id").read_text().strip())
    namespace = os.readlink("/proc/self/ns/time")
    offsets = Path("/proc/self/timens_offsets").read_text().splitlines()
    return f"linux-boottime-v1:{boot}:{namespace}:" + " ".join(" ".join(line.split()) for line in offsets)


def observation(report, tick_before, wall_before, tick_after, wall_after):
    exchange = tick_after - tick_before
    if not 0 <= exchange <= MAX_EXCHANGE_NS:
        raise ValueError("Chrony observation exceeded the capture window")
    if abs(wall_after - wall_before - exchange) > WALL_TOLERANCE_NS:
        raise ValueError("Wall clock changed during Chrony observation")

    fields = report.rstrip("\n").split(",")
    if len(fields) != 14 or fields[13] != "Normal" or fields[0] in ("00000000", "7F7F0101"):
        raise ValueError("Chrony has no synchronized external reference")
    ipaddress.ip_address(fields[1])
    if not 1 <= int(fields[2]) <= 15:
        raise ValueError("Invalid Chrony stratum")
    reference = nanoseconds(fields[3])
    correction = nanoseconds(fields[4])
    delay, dispersion = (nanoseconds(value) for value in fields[10:12])
    if reference <= 0 or delay < 0 or dispersion < 0:
        raise ValueError("Invalid Chrony reference time or uncertainty")

    # The correction is UTC minus wall time, sampled inside the local bracket.
    # Include the full bracket and allowed wall discrepancy in the error.
    center = wall_after + correction
    radius = (delay + 1) // 2 + dispersion + exchange + WALL_TOLERANCE_NS + 1_000
    latest = center + radius
    age = latest - reference
    if not 0 <= age <= min(tick_after, MAX_REFERENCE_AGE_NS):
        raise ValueError("Chrony reference is stale or inconsistent")

    # Date the observation conservatively at the reference. Re-exporting the
    # same Chrony update must never reset the library's confirmation age.
    return tick_after - age, center - radius - age, reference


def publish(args):
    basis = elapsed_basis()
    with (args.output.parent / ".chrony-publisher.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        tick_before = time.clock_gettime_ns(time.CLOCK_BOOTTIME)
        wall_before = time.time_ns()
        report = subprocess.run(
            ["/usr/bin/chronyc", "-n", "-c", "-h", args.socket, "tracking"],
            stdin=subprocess.DEVNULL, capture_output=True, timeout=1, check=True,
            encoding="ascii", env={"LC_ALL": "C"},
        ).stdout
        wall_after = time.time_ns()
        tick_after = time.clock_gettime_ns(time.CLOCK_BOOTTIME)
        sample = observation(report, tick_before, wall_before, tick_after, wall_after)
        if args.output.exists():
            with args.output.open(encoding="ascii") as previous:
                fields = previous.read(512).splitlines()
            if len(fields) == 5 and fields[:2] == [VERSION, basis] and sample[2] <= int(fields[4]):
                return

        with tempfile.NamedTemporaryFile(mode="w", encoding="ascii", dir=args.output.parent,
                                         prefix=".observation-", delete=False) as pending:
            path = Path(pending.name)
            try:
                pending.write("\n".join(map(str, (VERSION, basis, *sample))) + "\n")
                pending.flush()
                os.fchmod(pending.fileno(), 0o644)
                path.replace(args.output)
            finally:
                path.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--socket", default="/run/chrony/chronyd.sock", help="absolute Chrony command socket path")
    parser.add_argument("--output", type=Path, default=Path("/run/ioc-trusted-time/observation"))
    args = parser.parse_args()
    if not args.output.is_absolute() or not Path(args.socket).is_absolute() or "," in args.socket:
        parser.error("require an absolute file path and one absolute Unix socket path")
    try:
        publish(args)
    except (OSError, ValueError, subprocess.SubprocessError) as failure:
        parser.exit(1, f"Could not publish Chrony observation ({type(failure).__name__})\n")


if __name__ == "__main__":
    main()
