# Implementation Plan: Decompose InferPathwaysUseCase

**Branch**: `003-decompose-infer-pathways-usecase` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/spec.md)

**Input**: Feature specification from `/specs/003-decompose-infer-pathways-usecase/spec.md`

## Summary

Decompose the 2,064-line `InferPathwaysUseCase` God Class into 7 single-responsibility inbound ports and use cases (`RunPipelineInferenceUseCase`, `GeneratePathwaysFromFilesUseCase`, `GetPathwaysUseCase`, `GetGroupedPathwaysUseCase`, `SetGroupedPathwayFavoriteUseCase`, `GetPathwayGraphUseCase`, `DeletePathwaysUseCase`), extract pathway grouping and graph consolidation into `@ApplicationScoped` application services (`PathwayGroupingServiceImpl`, `PathwayGraphConsolidationServiceImpl`), and move all filesystem I/O, `swipl` process execution, and Jackson JSON parsing into `PrologExecutionAdapter` behind `PrologExecutionPort`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus 3.24.2 (`quarkus-arc`, `quarkus-rest`, `quarkus-mongodb-panache`), Jackson (`ObjectMapper` isolated in `infrastructure`), SLF4J, Lombok 1.18.34  
**Storage**: MongoDB (via `PathwayRepository`, `KnowledgeBaseRepository`, `InferenceRepository`)  
**Testing**: JUnit 5 (`mvn test`), Mockito, ArchUnit (`ArchitectureLayerTest`)  
**Target Platform**: Linux container / JVM server  
**Project Type**: Hexagonal microservice (`inferences`)  
**Performance Goals**: Preserve O(1) event indexing and DFS pathway limits/timeouts  
**Constraints**: Zero `com.fasterxml.jackson.*`, `java.nio.file.*`, `BufferedReader`, or `ProcessBuilder` in `application..`; ArchUnit naming (`*UseCase`, `*Controller`, `*Adapter`) and layer isolation  
**Scale/Scope**: 1 domain record (`PrologExtractedEvents`), 1 outbound port (`PrologExecutionPort`), 1 outbound adapter (`PrologExecutionAdapter`), 2 application service interfaces + 2 implementations, 7 inbound ports + 7 use cases, 2 updated callers (`InferenceController`, `SaveClosingObjectsUseCase`), and updated/new unit tests

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Verification |
|-----------|--------|--------------|
| **I. Hexagonal Architecture & Strict Layer Isolation** | PASS | Removes Jackson/filesystem/subprocess leaks from `application`; separates inbound ports, application services, use cases, and outbound adapters. |
| **II. Clean Java 21 & Static Pure Mappers** | PASS | Uses `PrologExtractedEvents` Java `record`, constructor injection, and delegates mapping to static pure mappers. |
| **III. Security & Safe Observability** | PASS | Preserves `LogSanitizer.sanitize(...)` on all untrusted/external log values. |
| **IV. Isolated & Bounded Concurrency** | PASS | Preserves `swipl` temp-dir isolation, execution timeouts, pathway limits, and guaranteed temp cleanup in `PrologExecutionAdapter`. |
| **V. Automated Verification Gates** | PASS | Verified via `mvn clean test-compile`, `ArchitectureLayerTest`, and unit tests. |

*Post-Design Re-check*: All 5 gates remain PASS after Phase 1 design.

## Project Structure

### Documentation (this feature)

```text
specs/003-decompose-infer-pathways-usecase/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── decomposed-pathway-ports.md
└── tasks.md
```

### Source Code (repository root)

```text
src/main/java/com/biopatternsg/
├── domain/
│   ├── model/
│   │   └── PrologExtractedEvents.java                               # NEW
│   └── port/
│       ├── in/
│       │   ├── RunPipelineInference.java                            # NEW
│       │   ├── GeneratePathwaysFromFiles.java                       # NEW
│       │   ├── GetPathways.java                                     # NEW
│       │   ├── GetGroupedPathways.java                              # NEW
│       │   ├── SetGroupedPathwayFavorite.java                       # NEW
│       │   ├── GetPathwayGraph.java                                 # NEW
│       │   ├── DeletePathways.java                                  # NEW
│       │   └── InferPathways.java                                   # REMOVE after migration
│       └── out/
│           └── PrologExecutionPort.java                             # NEW
├── application/
│   ├── services/
│   │   ├── PathwayGroupingService.java                              # NEW
│   │   ├── PathwayGraphConsolidationService.java                    # NEW
│   │   └── impl/
│   │       ├── PathwayGroupingServiceImpl.java                      # NEW
│   │       └── PathwayGraphConsolidationServiceImpl.java            # NEW
│   └── usecase/
│       ├── RunPipelineInferenceUseCase.java                         # NEW
│       ├── GeneratePathwaysFromFilesUseCase.java                    # NEW
│       ├── GetPathwaysUseCase.java                                  # NEW
│       ├── GetGroupedPathwaysUseCase.java                           # NEW
│       ├── SetGroupedPathwayFavoriteUseCase.java                    # NEW
│       ├── GetPathwayGraphUseCase.java                              # NEW
│       ├── DeletePathwaysUseCase.java                               # NEW
│       ├── SaveClosingObjectsUseCase.java                           # UPDATE: inject RunPipelineInference
│       └── InferPathwaysUseCase.java                                # REMOVE after migration
└── infrastructure/
    └── adapters/
        ├── in/restcontrollers/
        │   └── InferenceController.java                             # UPDATE: inject 7 ports
        └── out/
            └── PrologExecutionAdapter.java                          # NEW: swipl + RAM-disk + Jackson
```

**Structure Decision**: Standard Hexagonal Architecture layout under `src/main/java/com/biopatternsg`.

## Complexity Tracking

No constitution violations; no complexity justifications required.
