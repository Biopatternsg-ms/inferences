# Tasks: Immutable Constructor Injection and Explicit String Representations

**Input**: Design documents from `/specs/006-constructor-injection-tostring/`
**Prerequisites**: [plan.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/006-constructor-injection-tostring/plan.md), [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/006-constructor-injection-tostring/spec.md), [research.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/006-constructor-injection-tostring/research.md), [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/006-constructor-injection-tostring/data-model.md), [contracts/tostring-and-injection-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/006-constructor-injection-tostring/contracts/tostring-and-injection-contract.md)

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2)
- Include exact file paths in descriptions

---

## Phase 1: Setup

**Purpose**: Baseline compile verification before editing adapters, models, and DTOs

- [X] T001 Verify baseline compilation (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o test-compile`) in `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`

---

## Phase 2: User Story 1 - Immutable Dependency Wiring in Outbound Adapters (Priority: P1) 🎯 MVP

**Goal**: Ensure every outbound adapter uses `private final` constructor injection with explicit `@Inject` and zero mutable field injection or unused injected fields.

**Independent Test**: Audit `src/main/java/com/biopatternsg/infrastructure/adapters/out/` for field-level `@Inject` / `@RestClient` / `@ConfigProperty` and verify `ArchitectureLayerTest` passes.

### Implementation for User Story 1

- [X] T002 [US1] Add explicit `@Inject` annotation to the constructor of `SwiPrologCliExecutorAdapter` and verify zero field-level injections across `ConfigAndControlRepositoryAdapter`, `OntologiesRepositoryAdapter`, `PubmedIntegrationRepositoryAdapter`, and `SwiPrologCliExecutorAdapter` in `src/main/java/com/biopatternsg/infrastructure/adapters/out/SwiPrologCliExecutorAdapter.java`

**Checkpoint**: All outbound adapters verified with `private final` constructor injection

---

## Phase 3: User Story 2 - Explicit String Representations on Domain Models and Payloads (Priority: P1)

**Goal**: Add Lombok `@ToString` to `domain.model.Inference` and all 8 non-record DTOs so 100% of classes in `domain.model.*` and `infrastructure.dtos.*` define an explicit `toString()`.

**Independent Test**: Run `ExplicitToStringTest` verifying `toString()` output on `Inference` and all 8 DTOs, plus `grep` check showing 0 classes missing explicit `toString()`.

### Implementation for User Story 2

- [X] T003 [P] [US2] Add Lombok `@ToString` to `Inference` in `src/main/java/com/biopatternsg/domain/model/Inference.java`
- [X] T004 [P] [US2] Add Lombok `@ToString` to `FindRolesRequestDTO` in `src/main/java/com/biopatternsg/infrastructure/dtos/FindRolesRequestDTO.java`
- [X] T005 [P] [US2] Add Lombok `@ToString` to `InferenceRequestDTO` in `src/main/java/com/biopatternsg/infrastructure/dtos/InferenceRequestDTO.java`
- [X] T006 [P] [US2] Add Lombok `@ToString` to `InferenceResponseDTO` in `src/main/java/com/biopatternsg/infrastructure/dtos/InferenceResponseDTO.java`
- [X] T007 [P] [US2] Add Lombok `@ToString` to `PathwayGraphEdgeDTO` in `src/main/java/com/biopatternsg/infrastructure/dtos/PathwayGraphEdgeDTO.java`
- [X] T008 [P] [US2] Add Lombok `@ToString` to `PathwayGraphNodeDTO` in `src/main/java/com/biopatternsg/infrastructure/dtos/PathwayGraphNodeDTO.java`
- [X] T009 [P] [US2] Add Lombok `@ToString` to `PathwayGraphResponseDTO` in `src/main/java/com/biopatternsg/infrastructure/dtos/PathwayGraphResponseDTO.java`
- [X] T010 [P] [US2] Add Lombok `@ToString` to `PathwayInferenceRequestDTO` in `src/main/java/com/biopatternsg/infrastructure/dtos/PathwayInferenceRequestDTO.java`
- [X] T011 [P] [US2] Add Lombok `@ToString` to `PathwayInferenceResponseDTO` in `src/main/java/com/biopatternsg/infrastructure/dtos/PathwayInferenceResponseDTO.java`
- [X] T012 [US2] Create `ExplicitToStringTest` verifying explicit `toString()` (including null-safe behavior) on `Inference` and all 8 DTOs in `src/test/java/com/biopatternsg/domain/model/ExplicitToStringTest.java`

**Checkpoint**: 100% of `domain.model.*` and `infrastructure.dtos.*` classes define explicit `toString()`

---

## Phase 4: Polish & Cross-Cutting Verification

**Purpose**: Confirm zero missing `toString()`, zero field injection, and passing ArchUnit & unit tests

- [X] T013 [P] Run audit checks confirming 0 field-level injections in `infrastructure.adapters.out` and 0 classes missing explicit `toString()` in `domain.model` and `infrastructure.dtos`
- [X] T014 Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=ArchitectureLayerTest,ExplicitToStringTest,PubmedIntegrationRepositoryAdapterTest,PathwayRepositoryAdapterTest` (plus full non-swipl unit test suite) in `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`

---

## Dependencies & Execution Order

- **Phase 1 (Setup)** → **Phase 2 (US1: T002)** and **Phase 3 (US2: T003–T011 in parallel, then T012)** → **Phase 4 (T013, T014)**.
- **MVP Scope**: Phase 1 + Phase 2 (`T001`–`T002`), followed by Phase 3 (`T003`–`T012`).
