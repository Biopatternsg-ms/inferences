# Tasks: Single-Responsibility Inference and Closing-Objects Use Cases

**Input**: Design documents from `/specs/008-single-responsibility-usecases/`
**Prerequisites**: [plan.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/008-single-responsibility-usecases/plan.md), [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/008-single-responsibility-usecases/spec.md), [research.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/008-single-responsibility-usecases/research.md), [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/008-single-responsibility-usecases/data-model.md), [contracts/single-responsibility-usecases-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/008-single-responsibility-usecases/contracts/single-responsibility-usecases-contract.md)

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3)
- Include exact file paths in descriptions

---

## Phase 1: Setup

**Purpose**: Baseline compile check before decomposing inference and closing-objects use cases

- [X] T001 Verify baseline compilation (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o test-compile`) in `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`

---

## Phase 2: User Story 1 - Split Inference Management into Single-Responsibility Operations (Priority: P1) 🎯 MVP

**Goal**: Replace `InferenceUseCase` / `ManageInferenceUseCase` with four dedicated single-`execute(...)` ports and use cases (`CreateInference`, `GetInferenceByPipelineId`, `GetInferenceById`, `GetAllInferences`).

**Independent Test**: Run `CreateInferenceUseCaseTest` and `InferenceQueryUseCasesTest` independently.

### Implementation for User Story 1

- [X] T002 [P] [US1] Create `CreateInference` inbound port (`Inference execute(Inference inference, String userId)`) in `src/main/java/com/biopatternsg/domain/port/in/CreateInference.java`
- [X] T003 [P] [US1] Create `GetInferenceByPipelineId` inbound port (`Optional<Inference> execute(String pipelineId)`) in `src/main/java/com/biopatternsg/domain/port/in/GetInferenceByPipelineId.java`
- [X] T004 [P] [US1] Create `GetInferenceById` inbound port (`Optional<Inference> execute(String id)`) in `src/main/java/com/biopatternsg/domain/port/in/GetInferenceById.java`
- [X] T005 [P] [US1] Create `GetAllInferences` inbound port (`List<Inference> execute()`) in `src/main/java/com/biopatternsg/domain/port/in/GetAllInferences.java`
- [X] T006 [P] [US1] Implement `CreateInferenceUseCase` in `src/main/java/com/biopatternsg/application/usecase/CreateInferenceUseCase.java`
- [X] T007 [P] [US1] Implement `GetInferenceByPipelineIdUseCase` in `src/main/java/com/biopatternsg/application/usecase/GetInferenceByPipelineIdUseCase.java`
- [X] T008 [P] [US1] Implement `GetInferenceByIdUseCase` in `src/main/java/com/biopatternsg/application/usecase/GetInferenceByIdUseCase.java`
- [X] T009 [P] [US1] Implement `GetAllInferencesUseCase` in `src/main/java/com/biopatternsg/application/usecase/GetAllInferencesUseCase.java`
- [X] T010 [P] [US1] Create `CreateInferenceUseCaseTest` and `InferenceQueryUseCasesTest` in `src/test/java/com/biopatternsg/application/usecase/CreateInferenceUseCaseTest.java` and `src/test/java/com/biopatternsg/application/usecase/InferenceQueryUseCasesTest.java`

**Checkpoint**: Four dedicated inference ports, use cases, and unit tests implemented

---

## Phase 3: User Story 2 - Split Closing-Objects Write Orchestration from Retrieval (Priority: P1)

**Goal**: Extract `GetClosingObjects` / `GetClosingObjectsUseCase` from `SaveClosingObjects` / `SaveClosingObjectsUseCase`.

**Independent Test**: Run `SaveClosingObjectsUseCaseTest` and `GetClosingObjectsUseCaseTest` independently.

### Implementation for User Story 2

- [X] T011 [P] [US2] Create `GetClosingObjects` inbound port (`List<String> execute(String pipelineId)`) in `src/main/java/com/biopatternsg/domain/port/in/GetClosingObjects.java`
- [X] T012 [P] [US2] Implement `GetClosingObjectsUseCase` in `src/main/java/com/biopatternsg/application/usecase/GetClosingObjectsUseCase.java`
- [X] T013 [US2] Remove `getClosingObjects(String pipelineId)` from `SaveClosingObjects` and `SaveClosingObjectsUseCase` in `src/main/java/com/biopatternsg/domain/port/in/SaveClosingObjects.java` and `src/main/java/com/biopatternsg/application/usecase/SaveClosingObjectsUseCase.java`
- [X] T014 [P] [US2] Extract `GetClosingObjectsUseCaseTest` and update `SaveClosingObjectsUseCaseTest` in `src/test/java/com/biopatternsg/application/usecase/GetClosingObjectsUseCaseTest.java` and `src/test/java/com/biopatternsg/application/usecase/SaveClosingObjectsUseCaseTest.java`

**Checkpoint**: Closing-objects write orchestration and retrieval cleanly separated

---

## Phase 4: User Story 3 - Seamless Entry-Point Wiring, Cleanup, and Governance Parity (Priority: P2)

**Goal**: Wire the 5 new inbound ports into `InferenceController`, remove legacy `InferenceUseCase` / `ManageInferenceUseCase` (+ `ManageInferenceUseCaseTest`), and update `.agents/use_cases/*` and `.agents/architecture.md`.

**Independent Test**: Compile main/test sources and run `ArchitectureLayerTest`, `DocumentationGovernanceTest`, and unit tests.

### Implementation for User Story 3

- [X] T015 [US3] Update `InferenceController` to inject `CreateInference`, `GetInferenceByPipelineId`, `GetInferenceById`, `GetAllInferences`, and `GetClosingObjects` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T016 [US3] Remove legacy `InferenceUseCase.java`, `ManageInferenceUseCase.java`, and `ManageInferenceUseCaseTest.java`
- [X] T017 [P] [US3] Remove `.agents/use_cases/ManageInferenceUseCase.md`, create English docs for `CreateInferenceUseCase`, `GetInferenceByPipelineIdUseCase`, `GetInferenceByIdUseCase`, `GetAllInferencesUseCase`, `GetClosingObjectsUseCase`, update `SaveClosingObjectsUseCase.md`, `.agents/use_cases/README.md`, and Section 5 of `.agents/architecture.md`

**Checkpoint**: Controller wired, legacy classes removed, and documentation governance parity restored

---

## Phase 5: Polish & Cross-Cutting Verification

**Purpose**: Final verification of legacy removal, ArchUnit rules, documentation governance, and unit tests

- [X] T018 Verify zero references to `InferenceUseCase` or `ManageInferenceUseCase` and run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest,CreateInferenceUseCaseTest,InferenceQueryUseCasesTest,SaveClosingObjectsUseCaseTest,GetClosingObjectsUseCaseTest,ExplicitToStringTest,BiologicalObjectMapperTest,GroupedPathwaysPageTest,PathwayQueryAndManagementUseCasesTest,PathwayApplicationServicesTest,PathwayRepositoryAdapterTest,PubmedIntegrationRepositoryAdapterTest,FindRolesUseCaseTest,ResetBiologicalObjectsRolesUseCaseTest,UpdateBiologicalObjectsUseCaseTest` in `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`

---

## Dependencies & Execution Order

- **Phase 1 (`T001`)** → **Phase 2 (`T002`–`T010`)** and **Phase 3 (`T011`–`T014`)** → **Phase 4 (`T015`–`T017`)** → **Phase 5 (`T018`)**.
- **MVP Scope**: Phase 1 + Phase 2 (`T001`–`T010`).
