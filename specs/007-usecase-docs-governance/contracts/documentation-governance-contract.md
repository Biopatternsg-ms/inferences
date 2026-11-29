# Contracts: Documentation Governance Rules

**Feature**: `007-usecase-docs-governance` | **Date**: 2026-11-29

## `DocumentationGovernanceTest` Assertions (`src/test/java/archtest/DocumentationGovernanceTest.java`)

1. **Use Case -> Doc Parity**: For every `*UseCase.java` in `src/main/java/com/biopatternsg/application/usecase/`, `.agents/use_cases/<UseCaseName>.md` MUST exist and be non-empty.
2. **No Orphaned Docs**: For every `*.md` in `.agents/use_cases/` (excluding `README.md`), `<UseCaseName>.java` MUST exist in `src/main/java/com/biopatternsg/application/usecase/`.
3. **Index & Architecture References**:
   - `.agents/use_cases/README.md` MUST exist and reference every `<UseCaseName>.md`.
   - `.agents/architecture.md` MUST reference every `<UseCaseName>.md`.
