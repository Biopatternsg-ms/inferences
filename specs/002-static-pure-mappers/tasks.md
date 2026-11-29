---

description: "Task list for Static Pure Mappers (002-static-pure-mappers)"
---

# Tasks: Static Pure Mappers

**Input**: Design documents from `/specs/002-static-pure-mappers/`
**Prerequisites**: [plan.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/plan.md), [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/spec.md), [research.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/research.md), [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/data-model.md), [static-mappers-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/contracts/static-mappers-contract.md)

**Tests**: Unit tests for mappers, repository adapters, and ArchUnit verification are included as required by the specification and constitution.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., `US1`, `US2`, `US3`)
- Include exact file paths in descriptions

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Confirm baseline compilation and inspect all mapper usages before refactoring

- [X] T001 Verify baseline compilation and test health with Java 21 via `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o test-compile` at repository root `pom.xml`

---

## Phase 2: User Story 1 - Convert Data Mappers to Stateless Pure Utilities (Priority: P1) 🎯 MVP

**Goal**: Convert `InferenceMapper` into a `public final` non-instantiable static pure utility class with standardized `public static` null-safe methods and zero CDI annotations

**Independent Test**: Invoke `InferenceMapper.requestToModel`, `InferenceMapper.modelToResponse`, `InferenceMapper.modelToCollection`, and `InferenceMapper.collectionToModel` directly without a CDI container, verifying `null` inputs return `null` and valid inputs preserve all fields and defaults

### Tests & Implementation for User Story 1

- [X] T002 [US1] Refactor `InferenceMapper` to `public final class InferenceMapper` with `private` constructor throwing `UnsupportedOperationException`, remove `@ApplicationScoped`, and convert methods to standardized `public static` null-safe signatures (`requestToModel`, `modelToResponse`, `modelToCollection`, `collectionToModel`) in `src/main/java/com/biopatternsg/infrastructure/mapper/InferenceMapper.java`
- [X] T003 [P] [US1] Create unit tests verifying non-instantiability, `null` input safety, default role/depth resolution, and round-trip conversions in `src/test/java/com/biopatternsg/infrastructure/mapper/InferenceMapperTest.java`

**Checkpoint**: `InferenceMapper` is a pure static utility verified by `InferenceMapperTest`

---

## Phase 3: User Story 2 - Split Oversized Pathway Mapping into Cohesive Single-Focus Mappers (Priority: P2)

**Goal**: Decompose the 939-line `PathwayMapper` into three cohesive, `public final` static pure utility classes (`PathwayMapper`, `GroupedPathwayMapper`, `PathwayGraphMapper`) with zero CDI annotations, zero multi-line lambdas, and standardized null-safe static methods

**Independent Test**: Test `PathwayMapper`, `GroupedPathwayMapper`, and `PathwayGraphMapper` independently with valid, nested-null, and `null` inputs without CDI, and verify zero multi-line lambdas remain

### Implementation & Tests for User Story 2

- [X] T004 [P] [US2] Extract consolidated graph mapping (`PathwayGraph` ↔ `PathwayGraphCollection`, `GraphEdge` ↔ `GraphEdgeDocument`, `PathwayGraphResponseDTO`, `PathwayGraphNodeDTO`, `PathwayGraphEdgeDTO`) into `public final class PathwayGraphMapper` with `private` constructor and `public static` null-safe methods in `src/main/java/com/biopatternsg/infrastructure/mapper/PathwayGraphMapper.java`
- [X] T005 [P] [US2] Extract grouped pathway mapping and grouping/pagination helpers (`GroupedPathway` ↔ `GroupedPathwayCollection`, grouped sub-documents, `GroupedPathwayDTO`, `GroupedPathwaysResponseDTO`, `groupPathways`) into `public final class GroupedPathwayMapper` with `private` constructor, `public static` null-safe methods, and zero multi-line lambdas in `src/main/java/com/biopatternsg/infrastructure/mapper/GroupedPathwayMapper.java`
- [X] T006 [US2] Refactor `PathwayMapper` to `public final class PathwayMapper` focused solely on raw pathways (`BiologicalPathway` ↔ `PathwayCollection`), `PathwayEvent`/`PathwayObject` documents, `KbEventCollection`/`KbObjectCollection`, `DynamicExecutionResult` → `PathwayInferenceResponseDTO`, and `formatRoleDisplayType`, removing `@ApplicationScoped` and all multi-line lambdas in `src/main/java/com/biopatternsg/infrastructure/mapper/PathwayMapper.java` (depends on T004, T005)
- [X] T007 [P] [US2] Update `PathwayMapperTest` to invoke `PathwayMapper`, `GroupedPathwayMapper`, and `PathwayGraphMapper` static methods and add null-safety assertions in `src/test/java/com/biopatternsg/infrastructure/mapper/PathwayMapperTest.java`
- [X] T008 [P] [US2] Create unit tests for `GroupedPathwayMapper` covering `null` inputs, empty lists, non-instantiability, and grouping/DTO conversions in `src/test/java/com/biopatternsg/infrastructure/mapper/GroupedPathwayMapperTest.java`
- [X] T009 [P] [US2] Create unit tests for `PathwayGraphMapper` covering `null` inputs, non-instantiability, and graph/node/edge conversions in `src/test/java/com/biopatternsg/infrastructure/mapper/PathwayGraphMapperTest.java`

**Checkpoint**: `PathwayMapper`, `GroupedPathwayMapper`, and `PathwayGraphMapper` are cohesive static pure utilities verified by unit tests

---

## Phase 4: User Story 3 - Decouple Controllers and Persistence Adapters from Mapper Instances (Priority: P3)

**Goal**: Remove injected mapper fields from `InferenceController` and outbound repository adapters, invoking static mapper methods directly across production code and tests

**Independent Test**: Instantiate and run `InferenceController`, `InferenceRepositoryAdapter`, `KnowledgeBaseRepositoryAdapter`, `PathwayRepositoryAdapter`, and their test suites without injecting mapper instances

### Implementation & Test Updates for User Story 3

- [X] T010 [P] [US3] Remove injected `InferenceMapper` field and use static `InferenceMapper.*` calls in `src/main/java/com/biopatternsg/infrastructure/adapters/out/InferenceRepositoryAdapter.java`
- [X] T011 [P] [US3] Remove injected `PathwayMapper` field and use static `PathwayMapper.*` calls in `src/main/java/com/biopatternsg/infrastructure/adapters/out/KnowledgeBaseRepositoryAdapter.java`
- [X] T012 [P] [US3] Remove injected `PathwayMapper` field and use static `PathwayMapper.*`, `GroupedPathwayMapper.*`, and `PathwayGraphMapper.*` calls in `src/main/java/com/biopatternsg/infrastructure/adapters/out/PathwayRepositoryAdapter.java`
- [X] T013 [P] [US3] Remove injected `InferenceMapper` and `PathwayMapper` fields and use static `InferenceMapper.*`, `PathwayMapper.*`, `GroupedPathwayMapper.*`, and `PathwayGraphMapper.*` calls in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T014 [P] [US3] Update `PathwayRepositoryAdapterTest` to remove injected/mocked `PathwayMapper` field and verify adapter behavior with static mappers in `src/test/java/com/biopatternsg/infrastructure/adapters/out/PathwayRepositoryAdapterTest.java`

**Checkpoint**: All controllers, adapters, and tests use static mappers with zero injected mapper fields

---

## Phase 5: Polish & Cross-Cutting Concerns

**Purpose**: Verify zero CDI annotations or multi-line lambdas remain in mappers and run test/ArchUnit verification

- [X] T015 Audit `src/main/java/com/biopatternsg/infrastructure/mapper/` to confirm zero CDI annotations (`@ApplicationScoped`, `@Singleton`), `public final` classes, `private` constructors, and zero multi-line lambdas
- [X] T016 Run mapper, adapter, and ArchUnit tests via `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o clean test-compile surefire:test -Dtest=InferenceMapperTest,PathwayMapperTest,GroupedPathwayMapperTest,PathwayGraphMapperTest,PathwayRepositoryAdapterTest,ArchitectureLayerTest` and validate against `specs/002-static-pure-mappers/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies (`T001`).
- **User Story 1 (Phase 2)**: Depends on `T001` (`T002` → `T003`).
- **User Story 2 (Phase 3)**: Depends on `T001` (`T004` and `T005` in parallel → `T006` → `T007`, `T008`, `T009` in parallel).
- **User Story 3 (Phase 4)**: Depends on `T002` and `T006` (`T010`–`T014` all in parallel).
- **Polish (Phase 5)**: Depends on `US1`, `US2`, and `US3` (`T015` → `T016`).

### Parallel Opportunities

- `T004` (`PathwayGraphMapper`) and `T005` (`GroupedPathwayMapper`) can be written in parallel.
- `T007`, `T008`, `T009` (mapper unit tests) can run in parallel once `T006` completes.
- `T010`, `T011`, `T012`, `T013`, `T014` (all 4 production callers + `PathwayRepositoryAdapterTest`) touch separate files and can run in parallel.

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete `T001` + `T002`–`T003` (`InferenceMapper` static pure refactor + unit tests).
2. **STOP and VALIDATE**: Run `InferenceMapperTest`.

### Incremental Delivery

1. User Story 1 (`T002`–`T003`) → `InferenceMapper` pure static utility.
2. User Story 2 (`T004`–`T009`) → Split `PathwayMapper` into 3 cohesive static utilities + unit tests.
3. User Story 3 (`T010`–`T014`) → Decouple all controllers, adapters, and tests.
4. Polish (`T015`–`T016`) → Audit and run verification suite.
