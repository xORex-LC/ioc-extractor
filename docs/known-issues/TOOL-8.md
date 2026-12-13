---
id: TOOL-8
status: closed
type: technical-debt
area: libraries
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Publication recovery

[Русская версия](ru/TOOL-8.md) · [Catalog](../KNOWN-ISSUES.md#tool-8)

## Verification evidence

Publication tooling: protected [recovery 46845953175](https://github.com/xORex-LC/ioc-extractor/actions/runs/46845953175) reused the original configuration RC tag, signed files, validation `40087127800` and Central deployment, with build/signing skipped and owner environment approval. Both cold repository consumers passed API/recipe, dependency and routing checks; actual log/receipt hashes, four primary hashes/origins and original/recovered bundle equality were reviewed. The original Central failure hidden by `tee` and corrected local recovery remain separate historical evidence. [Component record](../../.github/release-notes/ioc-config-spring-boot-0.3.0-rc.1.md#protected-ci-recovery-2026-12-02).

## History

`closed` 2026-12-02
