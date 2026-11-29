# Implementation Plan: Method Parameters Encapsulation

**Branch**: `004-method-parameters-encapsulation` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/spec.md)

**Input**: Feature specification from `/specs/004-method-parameters-encapsulation/spec.md`

## Summary

Encapsulate all method signatures exceeding 3 parameters across `domain.port.*`, `application.usecase.*`, `application.services.*`, and `infrastructure.adapters.out.*` using immutable Java `record` types in `com.biopatternsg.domain.model` (and private context records for internal DFS/grouping/CLI helpers), updating all callers and unit tests while preserving 100% external API compatibility.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus 3.24.2, Lombok 1.18.34, MongoDB Panache, SLF4J  
**Storage**: MongoDB (no schema changes)  
**Testing**: JUnit 5 (`mvn test`), Mockito, ArchUnit (`ArchitectureLayerTest`)  
**Target Platform**: Linux container / JVM server  
**Project Type**: Hexagonal microservice (`inferences`)  
**Performance Goals**: Zero runtime overhead from immutable Java `record` carriers  
**Constraints**: Maximum 3 parameters on every method in `domain.port.*`, `application.*`, and `infrastructure.adapters.out.*`  
**Scale/Scope**: 9 domain `record` parameter types, 7 port interfaces, 5 use cases, 2 application services, 4 outbound adapters, `InferenceController`, and corresponding test suites

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Verification |
|-----------|--------|--------------|
| **I. Hexagonal Architecture & Strict Layer Isolation** | PASS | Command/Query records live in `domain.model`; ports and adapters remain strictly separated. |
| **II. Clean Java 21 & Static Pure Mappers** | PASS | Directly enforces the Maximum 3 Parameters rule using immutable Java `record`s. |
| **III. Security & Safe Observability** | PASS | Preserves `LogSanitizer.sanitize(...)` on all logged fields from encapsulated commands/queries. |
| **IV. Isolated & Bounded Concurrency** | PASS | Immutable `record`s are thread-safe across `ManagedExecutor` and `swipl` execution paths. |
| **V. Automated Verification Gates** | PASS | Verified via parameter-count scan, `ArchitectureLayerTest`, and unit tests. |

*Post-Design Re-check*: All 5 gates remain PASS after Phase 1 design.

## Project Structure

### Documentation (this feature)

```text
specs/004-method-parameters-encapsulation/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── parameter-objects-contract.md
└── tasks.md
```

### Source Code (repository root)

```text
src/main/java/com/biopatternsg/
├── domain/
│   ├── model/
│   │   ├── SaveClosingObjectsCommand.java
│   │   ├── PipelineInferenceCommand.java
│   │   ├── PathwayFilterQuery.java
│   │   ├── GroupedPathwaysQuery.java
│   │   ├── PipelineStepUpdate.java
│   │   ├── PrologDynamicExecutionRequest.java
│   │   ├── PathwayGroupingRequest.java
│   │   ├── PathwayGraphBuildRequest.java
│   │   └── PrologQueryRequest.java
│   └── port/
│       ├── in/ (SaveClosingObjects, RunPipelineInference, GetPathways, GetGroupedPathways)
│       └── out/ (ConfigAndControlRepository, PathwayRepository, PrologExecutionPort, PrologInferencePort)
├── application/
│   ├── services/ (PathwayGroupingService, PathwayGraphConsolidationService + impls)
│   └── usecase/ (SaveClosingObjectsUseCase, RunPipelineInferenceUseCase, GetPathwaysUseCase, GetGroupedPathwaysUseCase, FindRolesUseCase, UpdateBiologicalObjectsUseCase, ResetBiologicalObjectsRolesUseCase, ManageInferenceUseCase)
└── infrastructure/adapters/
    ├── in/restcontrollers/InferenceController.java
    └── out/ (ConfigAndControlRepositoryAdapter, PathwayRepositoryAdapter, PrologExecutionAdapter, SwiPrologCliExecutorAdapter)
```

**Structure Decision**: Standard Hexagonal Architecture layout under `src/main/java/com/biopatternsg`.

## Complexity Tracking

No constitution violations; no complexity justifications required.
