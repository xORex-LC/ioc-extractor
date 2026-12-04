# Trusted Time

Trusted Time provides a UTC estimate advanced by Linux elapsed time. The
consumer receives trust, provenance and uncertainty together with the estimate.
This module is a development library in the reactor. The application uses it
for optional [canonical lifecycle admission](../../docs/dev/canonical-record-lifecycle.md#trusted-time-admission).

## Entry points

| API | Responsibility |
|---|---|
| `TrustedTime` | Owns an elapsed clock, observation policy and a checkpoint store. Opens from saved evidence, applies bounded corrections, exposes observations and creates a strict Java clock view. |
| `ElapsedClock` / `LinuxElapsedClock` | Associates elapsed nanoseconds with a continuity identity. The Linux adapter uses `CLOCK_BOOTTIME`, boot ID and the current time namespace. |
| `TimePolicy` / `TimeEvidence` / `TimeObservation` | Bounds the age, drift and uncertainty of evidence. A caller that constructs evidence owns the validation and interpretation of its source. |
| `CheckpointStore` / `FileCheckpointStore` | Stores opaque versioned records. The file adapter locks an existing private local directory and force-writes an atomic replacement. |

Call `observe()` when the operation needs provenance or accuracy. The strict
`Clock` view accepts confirmed and bounded holdover estimates, and throws
`TimeUnavailableException` when neither is available. The optional initial
wall-clock estimate is provisional. Unverified time is never saved as external
evidence. `inspect()` also reports the offset from wall UTC. Frequent reads
do no network or checkpoint work.
Consumers sharing a transactional store can persist the optional proof identifier
with the checkpoint bytes. An empty identifier means the checkpoint supplies
no usable proof. The file adapter uses the opaque record alone.

Callers pass validated measurements to `confirm(TimeEvidence)` and signal
provider outages with `sourceUnavailable()`. The caller owns source policy,
including authentication, the relationship to UTC and measurement error.
See [IOC host integration](../../docs/guides/configuration.md#host-time-evidence)
for one consumer of the contract.

On reopening the same boot/namespace, the saved anchor retains its original age.
A different continuous scale requires new evidence. A material correction on
a continuous timeline requires an explicit `rebase` with independently accepted
evidence. Remaining effects in other stores are the consumer's responsibility.
The file adapter targets an owner-private mode-0700 directory on a local Linux
filesystem supporting atomic replacement and directory sync. The checksum
detects damaged state. It supplies no replay protection against an actor with
write access. A checkpoint survives only within the storage guarantees actually
provided by the host. A process-local loss indication not persisted before a
crash is not a durable revocation.

## Verification

The module uses JNA internally. It has no IOC module
or Spring dependency. Linux support requires a 64-bit x86-64 or AArch64 ABI
and usable procfs boot/time namespace data. Qualification must be recorded per
target and kernel.

`./mvnw -B -ntp -pl platform/platform-trusted-time verify` runs deterministic
clock/policy checks and verifies checkpoint recovery in a separate Linux
process. The packaged consumer smoke
checks the ordinary Maven artifact outside the reactor. Neither local smoke
proves an accuracy budget on another host nor qualifies the eventual service
integration.
