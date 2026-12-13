---
id: ING-17
status: closed
type: technical-debt
area: ingestion
owner: Project maintainer
github:
  publication: exclude
  management: managed
---
# Terminal state comparison

[Русская версия](ru/ING-17.md) · [Catalog](../KNOWN-ISSUES.md#ing-17)

## Verification evidence

Equivalent terminal CAS accepts only unchanged authority/evidence and verifies registration even on finalized retry. Completion regressions and the recorded corrected 100-DOCX run support closure; failed load windows remain failed. [Completion tests](../../core/ioc-application/src/test/java/com/iocextractor/application/ingest/admission/DocumentAdmissionCompletionTest.java), [history](../dev/native-capacity.md)
