---

description: "Task list for Decompose InferPathwaysUseCase (003-decompose-infer-pathways-usecase)"
---

# Tasks: Decompose InferPathwaysUseCase

**Input**: Design documents from `/specs/003-decompose-infer-pathways-usecase/`
**Prerequisites**: [plan.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/plan.md), [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/spec.md), [research.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/research.md), [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/data-model.md), [decomposed-pathway-ports.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/003-decompose-infer-pathways-usecase/contracts/decomposed-pathway-ports.md)

**Tests**: Unit tests for decomposed use cases, application services, and ArchUnit checks are included.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., `US1`, `US2`, `US3`)
- Include exact file paths in descriptions

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Verify baseline compilation before decomposing `InferPathwaysUseCase`

- [X] T001 Verify baseline compilation via `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o test-compile` at repository root `pom.xml`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Extract infrastructure I/O, `swipl` process execution, and Jackson JSON parsing out of `application` behind a domain outbound port

**⚠️ CRITICAL**: Must be complete before `RunPipelineInferenceUseCase` and `GeneratePathwaysFromFilesUseCase`

- [X] T002 Create `PrologExtractedEvents` Java `record` (defaulting null lists to `List.of()`) in `src/main/java/com/biopatternsg/domain/model/PrologExtractedEvents.java`
- [X] T003 Create `PrologExecutionPort` interface (`executeDynamicProlog` and `generatePathwaysFromFiles`) in `src/main/java/com/biopatternsg/domain/port/out/PrologExecutionPort.java` (depends on T002)
- [X] T004 Create `PrologExecutionAdapter` encapsulating RAM-disk/temp directory lifecycle, `swipl` process execution, Jackson `ObjectMapper` JSON loading, and file-based legacy pathway generation in `src/main/java/com/biopatternsg/infrastructure/adapters/out/PrologExecutionAdapter.java` (depends on T003)

**Checkpoint**: Infrastructure I/O, subprocesses, and Jackson parsing are isolated in `PrologExecutionAdapter`

---

## Phase 3: User Story 1 - Separate Pathway Operations into Single-Responsibility Capabilities (Priority: P1) 🎯 MVP

**Goal**: Create the 7 single-responsibility inbound ports and 7 use cases replacing the 11-method `InferPathways` monolith, plus unit tests for the query/favorite/delete/file-generation use cases

**Independent Test**: Invoke each of the 7 inbound ports independently in unit tests and verify exact behavioral parity

### Inbound Ports (`domain.port.in`)

- [X] T005 [P] [US1] Create `RunPipelineInference` inbound port in `src/main/java/com/biopatternsg/domain/port/in/RunPipelineInference.java`
- [X] T006 [P] [US1] Create `GeneratePathwaysFromFiles` inbound port in `src/main/java/com/biopatternsg/domain/port/in/GeneratePathwaysFromFiles.java`
- [X] T007 [P] [US1] Create `GetPathways` inbound port in `src/main/java/com/biopatternsg/domain/port/in/GetPathways.java`
- [X] T008 [P] [US1] Create `GetGroupedPathways` inbound port in `src/main/java/com/biopatternsg/domain/port/in/GetGroupedPathways.java`
- [X] T009 [P] [US1] Create `SetGroupedPathwayFavorite` inbound port in `src/main/java/com/biopatternsg/domain/port/in/SetGroupedPathwayFavorite.java`
- [X] T010 [P] [US1] Create `GetPathwayGraph` inbound port in `src/main/java/com/biopatternsg/domain/port/in/GetPathwayGraph.java`
- [X] T011 [P] [US1] Create `DeletePathways` inbound port in `src/main/java/com/biopatternsg/domain/port/in/DeletePathways.java`

### Single-Responsibility Use Cases (`application.usecase`) & Unit Tests

- [X] T012 [P] [US1] Implement `GeneratePathwaysFromFilesUseCase` delegating to `PrologExecutionPort` in `src/main/java/com/biopatternsg/application/usecase/GeneratePathwaysFromFilesUseCase.java`
- [X] T013 [P] [US1] Implement `GetPathwaysUseCase` in `src/main/java/com/biopatternsg/application/usecase/GetPathwaysUseCase.java`
- [X] T014 [P] [US1] Implement `GetGroupedPathwaysUseCase` in `src/main/java/com/biopatternsg/application/usecase/GetGroupedPathwaysUseCase.java`
- [X] T015 [P] [US1] Implement `SetGroupedPathwayFavoriteUseCase` in `src/main/java/com/biopatternsg/application/usecase/SetGroupedPathwayFavoriteUseCase.java`
- [X] T016 [P] [US1] Implement `GetPathwayGraphUseCase` in `src/main/java/com/biopatternsg/application/usecase/GetPathwayGraphUseCase.java`
- [X] T017 [P] [US1] Implement `DeletePathwaysUseCase` in `src/main/java/com/biopatternsg/application/usecase/DeletePathwaysUseCase.java`
- [X] T018 [P] [US1] Create unit tests for query/mutation use cases (`GetPathwaysUseCase`, `GetGroupedPathwaysUseCase`, `SetGroupedPathwayFavoriteUseCase`, `GetPathwayGraphUseCase`, `DeletePathwaysUseCase`, `GeneratePathwaysFromFilesUseCase`) in `src/test/java/com/biopatternsg/application/usecase/PathwayQueryAndManagementUseCasesTest.java`

**Checkpoint**: 6 query/management/file-gen use cases are complete and tested; `RunPipelineInference` port is ready for US2 services

---

## Phase 4: User Story 2 - Isolate Reusable Grouping & Graph Algorithms and Remove Infrastructure Leaks (Priority: P2)

**Goal**: Extract pathway grouping and consolidated graph building into `@ApplicationScoped` application services behind `application.services` interfaces, and implement `RunPipelineInferenceUseCase` with zero Jackson/FS/subprocess imports

**Independent Test**: Test `PathwayGroupingServiceImpl` and `PathwayGraphConsolidationServiceImpl` with in-memory domain pathways, and verify zero `com.fasterxml.jackson.*`, `java.nio.file.*`, or `ProcessBuilder` imports in `application..`

### Application Services & `RunPipelineInferenceUseCase`

- [X] T019 [P] [US2] Create `PathwayGroupingService` interface in `src/main/java/com/biopatternsg/application/services/PathwayGroupingService.java`
- [X] T020 [P] [US2] Create `PathwayGraphConsolidationService` interface in `src/main/java/com/biopatternsg/application/services/PathwayGraphConsolidationService.java`
- [X] T021 [P] [US2] Implement `PathwayGroupingServiceImpl` in `src/main/java/com/biopatternsg/application/services/impl/PathwayGroupingServiceImpl.java` (depends on T019)
- [X] T022 [P] [US2] Implement `PathwayGraphConsolidationServiceImpl` in `src/main/java/com/biopatternsg/application/services/impl/PathwayGraphConsolidationServiceImpl.java` (depends on T020)
- [X] T023 [US2] Implement `RunPipelineInferenceUseCase` orchestrating KB loading, Prolog KB generation, `PrologExecutionPort`, DFS pathway construction, `PathwayGroupingService`, `PathwayGraphConsolidationService`, and repository persistence with zero Jackson/FS/process I/O in `src/main/java/com/biopatternsg/application/usecase/RunPipelineInferenceUseCase.java` (depends on T004, T005, T021, T022)
- [X] T024 [P] [US2] Create unit tests for `PathwayGroupingServiceImpl` and `PathwayGraphConsolidationServiceImpl` in `src/test/java/com/biopatternsg/application/services/impl/PathwayApplicationServicesTest.java`

**Checkpoint**: Application layer is pure Java orchestration; grouping and graph services are reusable and unit-tested

---

## Phase 5: User Story 3 - Preserve 100% API and Behavioral Compatibility Across Callers (Priority: P3)

**Goal**: Migrate `InferenceController`, `SaveClosingObjectsUseCase`, and existing tests to the 7 dedicated inbound ports, then remove legacy `InferPathways` and `InferPathwaysUseCase`

**Independent Test**: Run `SaveClosingObjectsUseCaseTest` and `InferPathwaysUseCaseDynamicTest` (migrated to `RunPipelineInferenceUseCase`) and verify `InferenceController` compiles and routes all endpoints identically

### Caller & Test Migration + Legacy Cleanup

- [X] T025 [P] [US3] Update `SaveClosingObjectsUseCase` to inject `RunPipelineInference` instead of `InferPathways` in `src/main/java/com/biopatternsg/application/usecase/SaveClosingObjectsUseCase.java`
- [X] T026 [P] [US3] Update `InferenceController` to inject the 7 dedicated inbound ports (`RunPipelineInference`, `GeneratePathwaysFromFiles`, `GetPathways`, `GetGroupedPathways`, `SetGroupedPathwayFavorite`, `GetPathwayGraph`, `DeletePathways`) instead of `InferPathways` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T027 [P] [US3] Update `SaveClosingObjectsUseCaseTest` to mock `RunPipelineInference` instead of `InferPathways` in `src/test/java/com/biopatternsg/application/usecase/SaveClosingObjectsUseCaseTest.java`
- [X] T028 [US3] Update `InferPathwaysUseCaseDynamicTest` to target `RunPipelineInferenceUseCase` (with `PrologExecutionAdapter`, `PathwayGroupingServiceImpl`, `PathwayGraphConsolidationServiceImpl`) in `src/test/java/com/biopatternsg/application/usecase/InferPathwaysUseCaseDynamicTest.java` (depends on T023)
- [X] T029 [US3] Remove legacy `InferPathways.java` (`src/main/java/com/biopatternsg/domain/port/in/InferPathways.java`) and `InferPathwaysUseCase.java` (`src/main/java/com/biopatternsg/application/usecase/InferPathwaysUseCase.java`) after all callers and tests are migrated (depends on T025, T026, T027, T028)

**Checkpoint**: Zero references to `InferPathways` or `InferPathwaysUseCase` remain; all callers use single-responsibility ports

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Audit application layer purity and run ArchUnit + unit tests

- [X] T030 Audit `src/main/java/com/biopatternsg/application/` to confirm zero imports of `com.fasterxml.jackson.*`, `java.nio.file.*`, `BufferedReader`, or `ProcessBuilder`
- [X] T031 Run ArchUnit and unit tests via `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,PathwayQueryAndManagementUseCasesTest,PathwayApplicationServicesTest,SaveClosingObjectsUseCaseTest` and validate against `specs/003-decompose-infer-pathways-usecase/quickstart.md`

---

## Dependencies & Execution Order

- **Phase 1 (`T001`)** → **Phase 2 (`T002` → `T003` → `T004`)**
- **Phase 3 (`T005`–`T011` in parallel → `T012`–`T018` in parallel)**
- **Phase 4 (`T019`–`T020` in parallel → `T021`–`T022` in parallel → `T023`, `T024`)**
- **Phase 5 (`T025`–`T028` → `T029`)**
- **Phase 6 (`T030` → `T031`)**
