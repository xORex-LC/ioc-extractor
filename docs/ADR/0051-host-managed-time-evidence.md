# ADR 0051 — Acquire time evidence on the host

Status accepted on 2026-12-04.

[Русская версия](ru/0051-host-managed-time-evidence.md)

## Context

Trusted Time provides bounded UTC for canonical lifecycle operations.
The development library originally included a client for ordinary NTP,
DNS resolution and source selection. Operators can already manage these
responsibilities in the host time service.

## Decision

The host time service owns the network exchange, approved sources and their
authentication. The first IOC integration reads a local observation file
published by an optional Chrony helper. The host owns the publisher directory
and gives the IOC service read access. The helper uses a fixed monitoring
command on a local socket. Trusted Time consumes evidence through
`confirm(TimeEvidence)` and keeps the elapsed clock, uncertainty, correction
policy and checkpoint recovery. IOC owns transactional proof and TTL decisions.

```mermaid
flowchart LR
    Peer["Approved time sources"] --> Chrony["Host time service"]
    Chrony --> Publisher["Host observation publisher"]
    Publisher --> File["Read-only observation"]
    File --> Time["Trusted Time"]
    Time --> IOC["IOC lifecycle admission"]
```

We considered keeping the Java NTP client pointed at a loopback Chrony
listener. The file avoids running a packet parser inside IOC and keeps
the Chrony command socket outside its privileges. Reading the system time
with a synchronization flag would leave the IOC decision exposed to wall
clock steps. The published observation carries its boot identity, elapsed
tick and UTC bounds. Reading it again preserves the original reference age.

## Consequences

The development API drops `NtpConfiguration` and `NtpSynchronizer` before
publication. The application adds a host evidence path. A deployment that
needs new confirmation must supply a trusted publisher and independently
qualify its source policy, permissions and uncertainty. Same-boot holdover
continues within the admitted bounds, and a reboot requires current evidence.
[Operator configuration](../guides/configuration.md#host-time-evidence).
