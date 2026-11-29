# Research: Decompose InferPathwaysUseCase

**Feature**: `003-decompose-infer-pathways-usecase`  
**Date**: 2026-11-29  
**Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/spec.md)

## Research Decisions

### 1. Seven Single-Responsibility Inbound Ports & Use Cases

- **Decision**: Replace the monolithic `InferPathways` port and `InferPathwaysUseCase` (2,064 lines) with 7 focused inbound ports in `com.biopatternsg.domain.port.in` and 7 `@ApplicationScoped` use cases in `com.biopatternsg.application.usecase`:
  1. `RunPipelineInference` / `RunPipelineInferenceUseCase`
  2. `GeneratePathwaysFromFiles` / `GeneratePathwaysFromFilesUseCase`
  3. `GetPathways` / `GetPathwaysUseCase`
  4. `GetGroupedPathways` / `GetGroupedPathwaysUseCase`
  5. `SetGroupedPathwayFavorite` / `SetGroupedPathwayFavoriteUseCase`
  6. `GetPathwayGraph` / `GetPathwayGraphUseCase`
  7. `DeletePathways` / `DeletePathwaysUseCase`
- **Rationale**:
  - `grep -rn "inferPathways\." src/` confirmed all 8 call sites in `InferenceController` and 1 call site in `SaveClosingObjectsUseCase` map cleanly onto these 7 ports.
  - Removing `InferPathways` and `InferPathwaysUseCase` after migrating callers and tests eliminates the God Class completely.
- **Alternatives considered**:
  - Keeping `InferPathwaysUseCase` as a delegating facade (rejected: `ArchitectureLayerTest.layerApplicationUsesCasesTest` forbids `application.usecase` from being accessed by other layers, and `InferenceController` should inject the specific inbound ports directly).

### 2. Reusable Application Services (`application.services` & `application.services.impl`)

- **Decision**: Extract pathway grouping and consolidated graph construction into:
  - `PathwayGroupingService` / `PathwayGroupingServiceImpl`
  - `PathwayGraphConsolidationService` / `PathwayGraphConsolidationServiceImpl`
- **Rationale**:
  - Grouping pathways into `GroupedPathway` models and building `PathwayGraph` (nodes/edges) are pure domain/application algorithms used during inference execution and testable independently without repositories or `swipl`.
  - Placing interfaces in `com.biopatternsg.application.services` and `@ApplicationScoped` implementations in `com.biopatternsg.application.services.impl` complies with `ArchitectureLayerTest.layerApplicationTest` and `.agents/architecture-rules.md`.

### 3. Moving Filesystem, Subprocess, and Jackson I/O to Infrastructure

- **Decision**: Introduce `PrologExecutionPort` in `com.biopatternsg.domain.port.out` and `PrologExecutionAdapter` in `com.biopatternsg.infrastructure.adapters.out` to encapsulate:
  - Writing Prolog KB/rules/runner files into RAM-disk or temp directories and cleaning them up in `finally`
  - Running `swipl` subprocesses (`ProcessBuilder`, `BufferedReader`, timeout handling)
  - Parsing Prolog JSON outputs (`inicios.json`, `finales.json`, `intermedios.json`, `evento_especial.json`, `final_especial.json`) via Jackson `ObjectMapper`
  - File-based legacy generation (`generateFromFiles`)
- **Rationale**:
  - Eliminates all `com.fasterxml.jackson.*`, `java.nio.file.*`, `java.io.BufferedReader`, and `ProcessBuilder` usage from `application..`.
  - Obeys `ArchitectureLayerTest.adaptersNamingConventionTest` (`*Adapter` suffix in `infrastructure.adapters.out`).
- **Alternatives considered**:
  - Adding these methods to `PrologInferencePort` / `SwiPrologCliExecutorAdapter` (rejected: `SwiPrologCliExecutorAdapter` already has 339 lines for legacy `executeQuery`; a dedicated `PrologExecutionPort` / `PrologExecutionAdapter` keeps responsibilities clean and avoids bloating `SwiPrologCliExecutorAdapter`).
