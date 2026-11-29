# Implementation Plan: English Use Case Documentation and Governance Parity

**Branch**: `007-usecase-docs-governance` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/007-usecase-docs-governance/spec.md)
**Input**: Feature specification from `specs/007-usecase-docs-governance/spec.md`

## Summary

Author English technical documentation under `.agents/use_cases/<UseCaseName>.md` for all 13 concrete `*UseCase` classes in `com.biopatternsg.application.usecase`, create an English index at `.agents/use_cases/README.md`, update Section 5 of `.agents/architecture.md` to reflect the decomposed use cases and link to all 13 documents, and implement `src/test/java/archtest/DocumentationGovernanceTest.java` to enforce 100% bidirectional parity in CI.

## Technical Context

**Language/Version**: Java 21, Markdown + Mermaid `sequenceDiagram`  
**Primary Dependencies**: JUnit 5 (`org.junit.jupiter.api.*`), `java.nio.file.*`  
**Storage**: N/A (documentation + JUnit governance test)  
**Testing**: JUnit 5 (`DocumentationGovernanceTest`), ArchUnit (`ArchitectureLayerTest`)  
**Target Platform**: Linux / JVM 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)  
**Project Type**: Hexagonal microservice (`inferences`)  
**Constraints**:
- All `.agents/use_cases/*.md` documents and `.agents/use_cases/README.md` must be authored in English.
- Each use-case doc must include: business problem & purpose, input/output contracts (inbound port, outbound ports, application services), step-by-step execution flow, Mermaid `sequenceDiagram`, and edge cases / idempotency / validation failure scenarios.
- `DocumentationGovernanceTest` must verify:
  1. Every `*UseCase.java` in `src/main/java/com/biopatternsg/application/usecase` has a matching `.agents/use_cases/<UseCaseName>.md`.
  2. Every `<UseCaseName>.md` (excluding `README.md`) is referenced in both `.agents/use_cases/README.md` and `.agents/architecture.md`.
  3. Zero orphaned `.agents/use_cases/*.md` files exist without a corresponding `*UseCase.java`.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Compliance | Notes |
| --- | --- | --- |
| I. Hexagonal Architecture & Strict Layer Isolation | PASS | No production code modified; `DocumentationGovernanceTest` sits alongside `ArchitectureLayerTest` in `src/test/java/archtest/`. |
| II. Clean Java 21 & Static Pure Mappers | PASS | `DocumentationGovernanceTest` uses clean Java 21 `Files`/`Path` helpers with shallow nesting. |
| III. Security & Safe Observability | PASS | Documentation accurately notes `LogSanitizer` / `try-with-resources` / timeout safeguards where applicable. |
| IV. Isolated & Bounded Concurrency | PASS | Documentation accurately captures `ManagedExecutor`, semaphores, timeouts, and pathway limits. |
| V. Automated Verification Gates | PASS | `mvn -o test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest` passes in CI. |

## Project Structure

### Documentation (this feature)

```text
specs/007-usecase-docs-governance/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
└── contracts/
    └── documentation-governance-contract.md
```

### Target Repository Files

```text
.agents/
├── architecture.md                                          # Update Section 5 with all 13 Use Case links
└── use_cases/
    ├── README.md                                            # English index of all 13 Use Cases
    ├── DeletePathwaysUseCase.md
    ├── FindRolesUseCase.md
    ├── GeneratePathwaysFromFilesUseCase.md
    ├── GetBiologicalObjectsUseCase.md
    ├── GetGroupedPathwaysUseCase.md
    ├── GetPathwayGraphUseCase.md
    ├── GetPathwaysUseCase.md
    ├── ManageInferenceUseCase.md
    ├── ResetBiologicalObjectsRolesUseCase.md
    ├── RunPipelineInferenceUseCase.md
    ├── SaveClosingObjectsUseCase.md
    ├── SetGroupedPathwayFavoriteUseCase.md
    └── UpdateBiologicalObjectsUseCase.md
src/test/java/archtest/
└── DocumentationGovernanceTest.java                         # Bidirectional parity test
```

## Complexity Tracking

No constitution violations or exemptions needed.
