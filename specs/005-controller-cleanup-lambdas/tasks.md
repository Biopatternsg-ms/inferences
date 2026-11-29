# Tasks: Controller Cleanup, Async Error Fix, and Lambda Simplification

**Input**: Design documents from `/specs/005-controller-cleanup-lambdas/`
**Prerequisites**: [plan.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/005-controller-cleanup-lambdas/plan.md), [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/005-controller-cleanup-lambdas/spec.md), [research.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/005-controller-cleanup-lambdas/research.md), [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/005-controller-cleanup-lambdas/data-model.md), [contracts/controller-cleanup-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/005-controller-cleanup-lambdas/contracts/controller-cleanup-contract.md)

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3, US4)
- Include exact file paths in descriptions

---

## Phase 1: Setup

**Purpose**: Baseline compile check before modifying controller, domain, and mapper classes

- [X] T001 Verify baseline compilation (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o test-compile`) in `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`

---

## Phase 2: Foundational (Domain & Pure Mapper Building Blocks)

**Purpose**: Add domain emptiness behavior and pure DTO mapper required before controller delegation

- [X] T002 [P] Add `public boolean isEmpty()` to `GroupedPathwaysPage` (`totalRawPathways == 0 && totalGroups == 0 && (availableLengths == null || availableLengths.isEmpty()) && (groups == null || groups.isEmpty())`) in `src/main/java/com/biopatternsg/domain/model/GroupedPathwaysPage.java`
- [X] T003 [P] Create stateless `public final` pure mapper `BiologicalObjectMapper` with `public static BiologicalObjectDTO modelToResponse(BiologicalObject domain)` (null-safe) in `src/main/java/com/biopatternsg/infrastructure/mapper/BiologicalObjectMapper.java`

**Checkpoint**: Domain emptiness method and pure mapper ready for controller integration

---

## Phase 3: User Story 1 - Reliable Asynchronous Role Discovery Error Handling (Priority: P1) 🎯 MVP

**Goal**: Fix the unguarded `findRoles.execute(...)` call so exceptions thrown during asynchronous role discovery are caught and logged safely inside the async execution boundary.

**Independent Test**: Unit test / inspection confirming `findRoles.execute(...)` runs inside `runAsyncSafely(...)` -> `executeSafely(...)` `try/catch` with `LogSanitizer.sanitize(...)`.

### Implementation for User Story 1

- [X] T004 [US1] Add reusable async execution helpers `runAsyncSafely(String operation, String pipelineId, Runnable task)`, `executeSafely(String operation, String pipelineId, Runnable task)`, and `logUnhandledAsyncError(String operation, String pipelineId, Throwable ex)` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T005 [US1] Refactor `findRoles` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java` to dispatch `() -> findRoles.execute(requestDTO.getPipelineId(), requestDTO.getAlignedObjects(), userId)` via `runAsyncSafely("findRoles", requestDTO.getPipelineId(), ...)`

**Checkpoint**: `findRoles` async error boundary fixed and independently verifiable

---

## Phase 4: User Story 2 - Thin Entry-Point Responsibilities and Delegated Domain/Mapping Logic (Priority: P1)

**Goal**: Delegate domain emptiness checking to `GroupedPathwaysPage.isEmpty()`, delegate `BiologicalObject` -> `BiologicalObjectDTO` conversion to `BiologicalObjectMapper::modelToResponse`, and extract `resolveEffectiveUser` and `buildInferenceErrorResponse` helpers in `InferenceController`.

**Independent Test**: Run `GroupedPathwaysPageTest`, `BiologicalObjectMapperTest`, and `ArchitectureLayerTest` to verify domain emptiness, null-safe mapping, and hexagonal boundaries.

### Implementation for User Story 2

- [X] T006 [US2] Replace inline `hasNoDataAtAll` evaluation in `getGroupedPathways` with `pageModel == null || pageModel.isEmpty()` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T007 [US2] Replace inline `BiologicalObjectDTO` construction in `getBiologicalObjects` with `domainList.stream().map(BiologicalObjectMapper::modelToResponse).toList()` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T008 [US2] Extract `resolveEffectiveUser(PathwayInferenceRequestDTO request, String headerUser)` and `buildInferenceErrorResponse(Response.Status status, String pipelineId, String message)` and use them in `runPathwayInference` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T009 [P] [US2] Create `GroupedPathwaysPageTest` covering all `isEmpty()` combinations in `src/test/java/com/biopatternsg/domain/model/GroupedPathwaysPageTest.java`
- [X] T010 [P] [US2] Create `BiologicalObjectMapperTest` covering `null` input and full field mapping in `src/test/java/com/biopatternsg/infrastructure/mapper/BiologicalObjectMapperTest.java`

**Checkpoint**: Controller delegates domain emptiness, DTO mapping, user resolution, and error building cleanly

---

## Phase 5: User Story 3 - Concise Asynchronous Dispatch Without Multi-Line Lambdas (Priority: P2)

**Goal**: Replace the remaining multi-line `CompletableFuture.runAsync` / `whenComplete` lambdas in `updateBiologicalObjects` and `saveClosingObjects` with `runAsyncSafely(...)`.

**Independent Test**: Verify 0 multi-line lambdas remain in `InferenceController.java` and async controller endpoints compile and behave identically.

### Implementation for User Story 3

- [X] T011 [US3] Refactor `updateBiologicalObjects` to use `runAsyncSafely("updateBiologicalObjects", pipelineId, () -> updateBiologicalObjects.execute(pipelineId, requestDTO.roles(), userId))` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T012 [US3] Refactor `saveClosingObjects` to use `runAsyncSafely("saveClosingObjects", pipelineId, () -> saveClosingObjects.execute(new SaveClosingObjectsCommand(pipelineId, closingObjects, summarize, maxDepth, userId)))` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`

**Checkpoint**: Zero multi-line lambdas remain in `InferenceController.java`

---

## Phase 6: User Story 4 - Removal of Redundant Legacy Query Overload (Priority: P3)

**Goal**: Remove the unannotated 6-parameter `getGroupedPathways` legacy overload from `InferenceController`.

**Independent Test**: Compile main and test sources cleanly with zero references to the removed 6-parameter overload.

### Implementation for User Story 4

- [X] T013 [US4] Remove the unannotated 6-parameter `getGroupedPathways(String, String, String, String, int, int)` overload from `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`

**Checkpoint**: Legacy overload removed with clean compilation

---

## Phase 7: Polish & Cross-Cutting Verification

**Purpose**: Verify zero multi-line lambdas, ArchUnit compliance, and passing unit tests

- [X] T014 [P] Verify `InferenceController.java` has zero multi-line lambdas, zero inline DTO builders, and zero inline `hasNoDataAtAll` domain emptiness checks
- [X] T015 Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,BiologicalObjectMapperTest,GroupedPathwaysPageTest` (plus all non-swipl unit tests) in `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`

---

## Dependencies & Execution Order

- **Phase 1 (Setup)** → **Phase 2 (Foundational: T002, T003 in parallel)** → **Phase 3–6 (US1–US4 on `InferenceController.java` sequentially; T009 & T010 in parallel)** → **Phase 7 (Verification: T014, T015)**.
- **MVP Scope**: Phase 1 + Phase 2 + Phase 3 (US1) fixes the unguarded `findRoles` async exception bug immediately.
