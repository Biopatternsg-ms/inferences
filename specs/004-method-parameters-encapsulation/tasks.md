---

description: "Task list for Method Parameters Encapsulation (004-method-parameters-encapsulation)"
---

# Tasks: Method Parameters Encapsulation

**Input**: Design documents from `/specs/004-method-parameters-encapsulation/`
**Prerequisites**: [plan.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/plan.md), [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/spec.md), [research.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/research.md), [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/data-model.md), [parameter-objects-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/contracts/parameter-objects-contract.md)

**Tests**: Unit tests and ArchUnit verification are included, plus automated parameter-count verification (`<= 3` parameters).

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., `US1`, `US2`, `US3`)
- Include exact file paths in descriptions

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Confirm baseline compilation before refactoring signatures

- [X] T001 Verify baseline compilation via `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o test-compile` at repository root `pom.xml`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Create the 9 immutable Java `record` Command, Query, StepUpdate, and Request types in `com.biopatternsg.domain.model`

**⚠️ CRITICAL**: Must be complete before refactoring ports, use cases, services, and adapters

- [X] T002 [P] Create `SaveClosingObjectsCommand` record in `src/main/java/com/biopatternsg/domain/model/SaveClosingObjectsCommand.java`
- [X] T003 [P] Create `PipelineInferenceCommand` record in `src/main/java/com/biopatternsg/domain/model/PipelineInferenceCommand.java`
- [X] T004 [P] Create `PathwayFilterQuery` record in `src/main/java/com/biopatternsg/domain/model/PathwayFilterQuery.java`
- [X] T005 [P] Create `GroupedPathwaysQuery` record in `src/main/java/com/biopatternsg/domain/model/GroupedPathwaysQuery.java`
- [X] T006 [P] Create `PipelineStepUpdate` record in `src/main/java/com/biopatternsg/domain/model/PipelineStepUpdate.java`
- [X] T007 [P] Create `PrologDynamicExecutionRequest` record in `src/main/java/com/biopatternsg/domain/model/PrologDynamicExecutionRequest.java`
- [X] T008 [P] Create `PathwayGroupingRequest` record in `src/main/java/com/biopatternsg/domain/model/PathwayGroupingRequest.java`
- [X] T009 [P] Create `PathwayGraphBuildRequest` record in `src/main/java/com/biopatternsg/domain/model/PathwayGraphBuildRequest.java`
- [X] T010 [P] Create `PrologQueryRequest` record in `src/main/java/com/biopatternsg/domain/model/PrologQueryRequest.java`

**Checkpoint**: All 9 immutable parameter records exist in `com.biopatternsg.domain.model`

---

## Phase 3: User Story 1 - Encapsulate Multi-Parameter Use Case & Inbound Port Inputs (Priority: P1) 🎯 MVP

**Goal**: Ensure every method in inbound ports, application use cases, and application services accepts at most 3 parameters

**Independent Test**: Invoke `SaveClosingObjects`, `RunPipelineInference`, `GetPathways`, `GetGroupedPathways`, `PathwayGroupingService`, and `PathwayGraphConsolidationService` using their encapsulated records

### Implementation for User Story 1

- [X] T011 [P] [US1] Update `SaveClosingObjects` inbound port to `execute(SaveClosingObjectsCommand)` in `src/main/java/com/biopatternsg/domain/port/in/SaveClosingObjects.java`
- [X] T012 [P] [US1] Update `RunPipelineInference` inbound port to `runPipelineInference(PipelineInferenceCommand)` in `src/main/java/com/biopatternsg/domain/port/in/RunPipelineInference.java`
- [X] T013 [P] [US1] Update `GetPathways` inbound port to `getPathways(PathwayFilterQuery)` in `src/main/java/com/biopatternsg/domain/port/in/GetPathways.java`
- [X] T014 [P] [US1] Update `GetGroupedPathways` inbound port to `getGroupedPathways(GroupedPathwaysQuery)` in `src/main/java/com/biopatternsg/domain/port/in/GetGroupedPathways.java`
- [X] T015 [P] [US1] Update `PathwayGroupingService` and `PathwayGroupingServiceImpl` (including private helpers) to accept `<= 3` parameters via `PathwayGroupingRequest` and internal context records in `src/main/java/com/biopatternsg/application/services/PathwayGroupingService.java` and `src/main/java/com/biopatternsg/application/services/impl/PathwayGroupingServiceImpl.java`
- [X] T016 [P] [US1] Update `PathwayGraphConsolidationService` and `PathwayGraphConsolidationServiceImpl` to accept `PathwayGraphBuildRequest` in `src/main/java/com/biopatternsg/application/services/PathwayGraphConsolidationService.java` and `src/main/java/com/biopatternsg/application/services/impl/PathwayGraphConsolidationServiceImpl.java`
- [X] T017 [US1] Update `SaveClosingObjectsUseCase` to accept `SaveClosingObjectsCommand` in `src/main/java/com/biopatternsg/application/usecase/SaveClosingObjectsUseCase.java`
- [X] T018 [US1] Update `GetPathwaysUseCase` to accept `PathwayFilterQuery` in `src/main/java/com/biopatternsg/application/usecase/GetPathwaysUseCase.java`
- [X] T019 [US1] Update `GetGroupedPathwaysUseCase` to accept `GroupedPathwaysQuery` in `src/main/java/com/biopatternsg/application/usecase/GetGroupedPathwaysUseCase.java`
- [X] T020 [US1] Update `RunPipelineInferenceUseCase` (public `runPipelineInference(PipelineInferenceCommand)` and private DFS/builder helpers `buildUniquePathways`, `collectShortPatterns`, `intermediosDFSOptimized`, `encadenarPatronOptimized`, `buildDomainPathways`) to accept `<= 3` parameters using internal context records in `src/main/java/com/biopatternsg/application/usecase/RunPipelineInferenceUseCase.java`

**Checkpoint**: Zero methods in `domain.port.in`, `application.usecase`, and `application.services` exceed 3 parameters

---

## Phase 4: User Story 2 - Encapsulate Multi-Parameter Outbound Ports & Adapters (Priority: P2)

**Goal**: Ensure every method in outbound ports and outbound adapters accepts at most 3 parameters

**Independent Test**: Invoke `ConfigAndControlRepositoryAdapter`, `PathwayRepositoryAdapter`, `PrologExecutionAdapter`, and `SwiPrologCliExecutorAdapter` using their encapsulated records

### Implementation for User Story 2

- [X] T021 [P] [US2] Update `ConfigAndControlRepository` and `ConfigAndControlRepositoryAdapter` to `updateStep(PipelineStepUpdate)` in `src/main/java/com/biopatternsg/domain/port/out/repositories/ConfigAndControlRepository.java` and `src/main/java/com/biopatternsg/infrastructure/adapters/out/ConfigAndControlRepositoryAdapter.java`
- [X] T022 [P] [US2] Update `PathwayRepository` and `PathwayRepositoryAdapter` (`findByPipelineId(PathwayFilterQuery)`, `findGroupedByPipelineId(GroupedPathwaysQuery)`, `countGroupedByPipelineId(GroupedPathwaysQuery)`, and private `buildGroupedQuery(GroupedPathwaysQuery)`) in `src/main/java/com/biopatternsg/domain/port/out/repositories/PathwayRepository.java` and `src/main/java/com/biopatternsg/infrastructure/adapters/out/PathwayRepositoryAdapter.java`
- [X] T023 [P] [US2] Update `PrologExecutionPort` and `PrologExecutionAdapter` (`executeDynamicProlog(PrologDynamicExecutionRequest)` and private helpers `buildDynamicRunnerScript`, `collectShortLegacyPathways`, `intermediosDFSLegacy`, `encadenarPatronLegacy`) to accept `<= 3` parameters in `src/main/java/com/biopatternsg/domain/port/out/PrologExecutionPort.java` and `src/main/java/com/biopatternsg/infrastructure/adapters/out/PrologExecutionAdapter.java`
- [X] T024 [P] [US2] Update `PrologInferencePort` and `SwiPrologCliExecutorAdapter` (`findEndEvents(PrologQueryRequest)`, `findMiddleEvents(PrologQueryRequest)`, and private helpers `explorePathway`, `registerFullPathway`, `executeQuery`, `runProcess`) to accept `<= 3` parameters in `src/main/java/com/biopatternsg/domain/port/out/PrologInferencePort.java` and `src/main/java/com/biopatternsg/infrastructure/adapters/out/SwiPrologCliExecutorAdapter.java`

**Checkpoint**: Zero methods in `domain.port.out` and `infrastructure.adapters.out` exceed 3 parameters

---

## Phase 5: User Story 3 - Update Callers and Verify Zero Regressions Across Existing Workflows (Priority: P3)

**Goal**: Update all remaining callers (`InferenceController`, use cases calling `ConfigAndControlRepository`) and all affected unit tests

**Independent Test**: Run `ArchitectureLayerTest` and all updated unit tests with zero regressions

### Implementation & Test Updates for User Story 3

- [X] T025 [P] [US3] Update `InferenceController` to construct `PipelineInferenceCommand`, `PathwayFilterQuery`, `GroupedPathwaysQuery`, and `SaveClosingObjectsCommand` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T026 [P] [US3] Update `ConfigAndControlRepository.updateStep(PipelineStepUpdate)` calls in `FindRolesUseCase.java`, `UpdateBiologicalObjectsUseCase.java`, `ResetBiologicalObjectsRolesUseCase.java`, and `ManageInferenceUseCase.java`
- [X] T027 [P] [US3] Update `SaveClosingObjectsUseCaseTest` for `SaveClosingObjectsCommand`, `PipelineInferenceCommand`, and `PipelineStepUpdate` in `src/test/java/com/biopatternsg/application/usecase/SaveClosingObjectsUseCaseTest.java`
- [X] T028 [P] [US3] Update `PathwayQueryAndManagementUseCasesTest` for `PathwayFilterQuery` and `GroupedPathwaysQuery` in `src/test/java/com/biopatternsg/application/usecase/PathwayQueryAndManagementUseCasesTest.java`
- [X] T029 [P] [US3] Update `PathwayApplicationServicesTest` for `PathwayGroupingRequest` and `PathwayGraphBuildRequest` in `src/test/java/com/biopatternsg/application/services/impl/PathwayApplicationServicesTest.java`
- [X] T030 [P] [US3] Update `PathwayRepositoryAdapterTest` for `PathwayFilterQuery` and `GroupedPathwaysQuery` in `src/test/java/com/biopatternsg/infrastructure/adapters/out/PathwayRepositoryAdapterTest.java`
- [X] T031 [P] [US3] Update `FindRolesUseCaseTest`, `InferPathwaysUseCaseDynamicTest`, and `SwiPrologCliExecutorAdapterTest` (if referencing `updateStep` / `findEndEvents` / `findMiddleEvents` / `runPipelineInference`) in `src/test/java/`

**Checkpoint**: All callers and tests compile and pass with encapsulated parameter objects

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Verify 0 methods > 3 parameters and run ArchUnit + unit tests

- [X] T032 Run Python parameter-count scan across `domain/port`, `application`, and `infrastructure/adapters/out` confirming 0 methods exceed 3 parameters
- [X] T033 Run ArchUnit and unit tests via `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,PathwayQueryAndManagementUseCasesTest,PathwayApplicationServicesTest,SaveClosingObjectsUseCaseTest,PathwayRepositoryAdapterTest,FindRolesUseCaseTest` and validate against `specs/004-method-parameters-encapsulation/quickstart.md`

---

## Dependencies & Execution Order

- **Phase 1 (`T001`)** → **Phase 2 (`T002`–`T010` in parallel)**
- **Phase 3 (`T011`–`T020`)** and **Phase 4 (`T021`–`T024`)** depend on Phase 2
- **Phase 5 (`T025`–`T031`)** depends on Phases 3 and 4
- **Phase 6 (`T032` → `T033`)** depends on Phase 5
