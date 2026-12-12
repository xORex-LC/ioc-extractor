# Threat model

[Русская версия](ru/THREAT-MODEL.md)

This initial baseline describes supported flows and trust assumptions.
It provides a starting point for [change reviews](../conventions/security-engineering-convention.md#workflow).
Follow the [objectives](SECURITY-OBJECTIVES.md), [threats](THREAT-REGISTER.md)
and [risk decisions](RISK-REGISTER.md) for individual scenarios. Control
states belong to [Security Engineering](../SECURITY-ENGINEERING.md).

## Context and flows

```text
 [untrusted document] ── B1 ──┐
                              │
 [remote SMB source] ── B2 ───┤
                              ▼
                      [IOC runtime process]
                       │       │       │
                       │       │       └──▶ [logs / diagnostics]
                       │       └───────────▶ [SQLite truth + ledgers]
                       └───────────────────▶ [CSV/export + manifest]
                                                    │
                                                    └── B6 ──▶ [SMB/downstream consumer]

 [Maven repositories] ── B3 ──┐
                               ├──▶ [CI build] ──▶ [release jar + checksum]
 [GitHub/workflows] ──── B4 ───┘                         │
                                                         └── B6 ──▶ [operator host]

 [operator config + secrets] ───────── B5 ─────────────▶ [IOC runtime process]
```

## Trust assumptions

- Maintainers, operators and host administrators are privileged and fallible. Application controls assume a trusted host and administrative accounts.
- The supported deployment uses a single-tenant Linux host, dedicated service identity and host-owned settings. Deny other local users write access to runtime, configuration and release directories.
- Documents, remote metadata and bytes, Maven artifacts and action code still require checks inside the boundary. Individual input files carry no sender signature.
- Machine consumers depend on CSV values. Review spreadsheet use separately. Release identity and export integrity have separate owners.
- The actuator is local. Public APIs, an authentication boundary and multi-tenancy require new design review.

<a id="smb-fetch"></a>
## Boundary coverage

Use [STRIDE](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html)
as prompts for spoofing, tampering, repudiation, disclosure, denial of service
and privilege elevation. The table indexes recorded scenarios. A dash means
there is no separate entry in the current scope. Read the [register](THREAT-REGISTER.md)
for preconditions and gaps.

| Boundary | S | T | R | I | D | E |
|---|---:|---:|---:|---:|---:|---:|
| [B1 · Documents and IOC](THREAT-REGISTER.md#b1) | ✓ | ✓ | — | ✓ | ✓ | ✓ |
| [B2 · Remote SMB storage](THREAT-REGISTER.md#b2) | — | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B3 · Dependencies and build tooling](THREAT-REGISTER.md#b3) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| [B4 · GitHub Actions](THREAT-REGISTER.md#b4) | — | ✓ | — | ✓ | ✓ | ✓ |
| [B5 · Operator configuration](THREAT-REGISTER.md#b5) | — | ✓ | — | ✓ | — | ✓ |
| [B6 · Release delivery, hosts and output consumers](THREAT-REGISTER.md#b6) | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |

## Reassessment

Update the model with changes to parsers, formats, transports, network or
authentication interfaces, durable data and output channels. Revisit SEC-OUT-1
for source markers and free text, SEC-SCA-5 and provenance for library publication
or builder changes. Review changes in host trust, release channels, consumers
and exposure after incidents. Record any uncovered scenario with its owner
and a planned control or [tracked issue](../KNOWN-ISSUES.md).
