# ADR 0052 — Isolate import queues by logical source

[Русская версия](ru/0052-source-scoped-import-queues.md)

2026-12-12 · Direction selected by the project owner. Implementation proposal pending SI-3 review. The [current import protocol](../dev/dataframe-import.md) still uses one global head.

## Context

An unavailable SMB source can delay unrelated local CSV updates even after the second snapshot is ready. More online feeds, external databases, NFS and S3 would couple unrelated failure domains. These are prospective integrations. Today the scope is managed import from local and SMB inboxes.

## Decision and alternatives

1. Use a durable logical queue per configured source ID. Preserve FIFO within each source, including retry and recovery. Keep the delivery identity and global sequence of [ADR 0024](0024-managed-dataframe-import.md). Select the minimum unfinished sequence per source before testing eligibility. A global sequence remains useful for audit. It grants no cross-source veto.
2. Use events to prompt work. Reconcile from durable state at startup and periodically. Recheck source binding, eligibility and version before effects. One active owner per delivery, bounded fair scheduling among eligible sources and a serialized commit stage are compatible. Isolation of queues does not guarantee independent disks, endpoints or database availability.
3. Keep [platform-events](../../platform/platform-events/README.md) focused on local control events. RabbitMQ is a candidate external adapter. No physical queue topology, delivery protocol or dependency is selected. Before adopting a broker decide authenticated producer mapping, minimal versioned envelope, durable publication and acknowledgement points, deduplication, retry limits, poison message handling and recovery during broker outages. Review that trust boundary separately.

Retaining global FIFO preserves one processing order but couples availability. Skipping arbitrary delayed deliveries breaks order within a source. Partitioning by transport or endpoint still couples distinct producers. A broker alone cannot decide conflicting canonical writes.

<a id="merge"></a>
## Cross-source merge decision · 2026-12-12

The project owner selected three factors for resolving overlapping IOC updates. Each field’s merge policy determines which changes are permissible within the source’s authority. For competing eligible values the policy must account for source priority and observation time. Priority cannot grant write access or override a prohibition on replacement.

The [current import contract](../dev/dataframe-import.md) uses registration order for selected mutable fields. This rank records admission, not when a producer observed an IOC. Preserve it across retries. Do not silently substitute worker completion, file modification or message arrival time for observation time.

The project owner selected configurable precedence per field. After eligibility checks, compare by source priority first and observation time second, or by observation time first and source priority second. Use the second criterion only when the first is equal. The same trusted field configuration governs all competing sources. A delivery cannot choose its own comparison order.

For example, if both fields allow replacement, an older high-priority observation can supply `score` while a newer lower-priority observation supplies `description`. This illustrates two configuration choices. Neither field has an assigned default here.

<a id="observation-time"></a>
### Time used for field comparison

Use the producer’s observation time for the IOC only when the source is trusted to supply it and the timestamp passes contract validation. Otherwise use the time the service recorded at the first durable registration of the delivery. Keep the chosen time and its origin with the observation across retries and restart. Processing completion never determines freshness. This choice does not change the lifecycle clock or grant permission to renew an IOC.

The current JDBC ledger populates `created_at_ms` from `detectedAt`. Detection can precede registration. Verify or provide a registration timestamp before implementing the fallback.

<a id="exact-ties"></a>
### Equal priority and observation time

When eligible values have equal source priority and effective observation time, compare their normalized values. Equal values do not constitute a conflict. For different values, keep the established field value and its origin by default. Record a diagnostic with the field identifier, reason and safe correlation identifiers. Omit field contents and raw input. A trusted per-field setting may select another deterministic outcome within the existing authority and merge policy. The conflict remains observable.

For a first insertion with conflicting eligible values from different sources, equal priority and equal effective observation time, choose the lexicographically smallest stable source ID configured by the operator. Store the winning value and its origin together and report the conflict. For example, `feed-a` wins over `feed-b` in either completion order. This last criterion applies only when no value existed before the competing observations. It grants no additional authority.

For comparison we propose using the exact ID with case-sensitive Java `String.compareTo` ordering, independent of locale. Before implementation define how to identify the same competing observations across scheduling and restart. Treating the first worker’s write as a pre-existing value would defeat this rule. Hold any unresolved delivery as a whole.

Before enabling overlap, specify the trusted priority configuration, timestamp validation and permitted skew, comparison defaults, the boundary of the first-insertion candidate set and the treatment of historical deliveries during operator replay. Preserve value and origin together. Field selection alone cannot authorize validity renewal. Verify [SD-SMB-02 B-07](../security/requirements/SD-SMB-02.md#acceptance).

## Consequences and open decisions

- For A1 delayed, A2 ready and independent B1 ready, B1 must be able to commit while A2 waits. A permanent rejection or operator hold remains local to A. Preserve [ADR 0025](0025-managed-import-smb-service-namespace-and-terminal-retention.md) ownership and retention constraints.
- Before enabling overlapping sources, specify a deterministic outcome for each merge policy and authority, including first insertion, observation rank, expiry, renewal, provenance, slot allocation and document interaction. Compare both completion orders. For fields whose existing rank does not resolve a conflict, keep overlapping writes disabled until a rule is approved. A file with an unresolved conflict cannot be partly committed.
- Plan a fenced cutover. Stop old workers, reconcile outstanding claims and receipts, preserve IDs, ranks and deadlines, then rebuild source heads. Reject ambiguous source renames or reuse. Qualify rollback before switching writers. Decide scheduling bounds, shared quotas and per-source health. [Review and cases](../security/requirements/SD-SMB-02.md#acceptance).
