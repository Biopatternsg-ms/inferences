# Tasks: English Use Case Documentation and Governance Parity

**Input**: Design documents from `/specs/007-usecase-docs-governance/`
**Prerequisites**: [plan.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/007-usecase-docs-governance/plan.md), [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/007-usecase-docs-governance/spec.md), [research.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/007-usecase-docs-governance/research.md), [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/007-usecase-docs-governance/data-model.md), [contracts/documentation-governance-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/007-usecase-docs-governance/contracts/documentation-governance-contract.md)

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3)
- Include exact file paths in descriptions

---

## Phase 1: Setup

**Purpose**: Verify concrete `*UseCase` inventory in `src/main/java/com/biopatternsg/application/usecase/`

- [X] T001 Verify the 13 concrete `*UseCase.java` classes in `src/main/java/com/biopatternsg/application/usecase/`

---

## Phase 2: User Story 1 - Complete English Use Case Documentation (Priority: P1) 🎯 MVP

**Goal**: Create English documentation with contracts, execution flow, Mermaid `sequenceDiagram`, and edge cases/validation scenarios for every concrete `*UseCase`.

**Independent Test**: Verify all 13 `.agents/use_cases/<UseCaseName>.md` files exist, are written in English, and contain `sequenceDiagram`, contracts, execution flow, and edge cases.

### Implementation for User Story 1

- [X] T002 [P] [US1] Write English documentation for `ManageInferenceUseCase` in `.agents/use_cases/ManageInferenceUseCase.md`
- [X] T003 [P] [US1] Write English documentation for `FindRolesUseCase` in `.agents/use_cases/FindRolesUseCase.md`
- [X] T004 [P] [US1] Write English documentation for `GetBiologicalObjectsUseCase` in `.agents/use_cases/GetBiologicalObjectsUseCase.md`
- [X] T005 [P] [US1] Write English documentation for `UpdateBiologicalObjectsUseCase` in `.agents/use_cases/UpdateBiologicalObjectsUseCase.md`
- [X] T006 [P] [US1] Write English documentation for `ResetBiologicalObjectsRolesUseCase` in `.agents/use_cases/ResetBiologicalObjectsRolesUseCase.md`
- [X] T007 [P] [US1] Write English documentation for `SaveClosingObjectsUseCase` in `.agents/use_cases/SaveClosingObjectsUseCase.md`
- [X] T008 [P] [US1] Write English documentation for `RunPipelineInferenceUseCase` in `.agents/use_cases/RunPipelineInferenceUseCase.md`
- [X] T009 [P] [US1] Write English documentation for `GeneratePathwaysFromFilesUseCase` in `.agents/use_cases/GeneratePathwaysFromFilesUseCase.md`
- [X] T010 [P] [US1] Write English documentation for `GetPathwaysUseCase` in `.agents/use_cases/GetPathwaysUseCase.md`
- [X] T011 [P] [US1] Write English documentation for `GetGroupedPathwaysUseCase` in `.agents/use_cases/GetGroupedPathwaysUseCase.md`
- [X] T012 [P] [US1] Write English documentation for `SetGroupedPathwayFavoriteUseCase` in `.agents/use_cases/SetGroupedPathwayFavoriteUseCase.md`
- [X] T013 [P] [US1] Write English documentation for `GetPathwayGraphUseCase` in `.agents/use_cases/GetPathwayGraphUseCase.md`
- [X] T014 [P] [US1] Write English documentation for `DeletePathwaysUseCase` in `.agents/use_cases/DeletePathwaysUseCase.md`

**Checkpoint**: All 13 concrete Use Cases documented in English under `.agents/use_cases/`

---

## Phase 3: User Story 2 - Central Index and Architecture Cross-References (Priority: P1)

**Goal**: Index all 13 Use Cases in `.agents/use_cases/README.md` and update Section 5 of `.agents/architecture.md` with links to all 13 Use Case documents.

**Independent Test**: Verify `.agents/use_cases/README.md` and `.agents/architecture.md` both reference all 13 `<UseCaseName>.md` files.

### Implementation for User Story 2

- [X] T015 [P] [US2] Create English Use Case index linking all 13 Use Cases in `.agents/use_cases/README.md`
- [X] T016 [P] [US2] Update Section 5 of `.agents/architecture.md` to list all 13 current Use Cases with links to `.agents/use_cases/<UseCaseName>.md`

**Checkpoint**: Index and architecture documentation synchronized with all 13 Use Cases

---

## Phase 4: User Story 3 - Automated Documentation Governance Verification (Priority: P2)

**Goal**: Enforce documentation parity automatically in CI via `DocumentationGovernanceTest`.

**Independent Test**: Run `mvn -o test-compile surefire:test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest` and confirm all tests pass.

### Implementation for User Story 3

- [X] T017 [US3] Create `DocumentationGovernanceTest` verifying 1:1 parity between `*UseCase.java`, `.agents/use_cases/<UseCaseName>.md`, `.agents/use_cases/README.md`, and `.agents/architecture.md` in `src/test/java/archtest/DocumentationGovernanceTest.java`

**Checkpoint**: Automated governance test passing in CI

---

## Phase 5: Polish & Cross-Cutting Verification

**Purpose**: Final verification of ArchUnit + DocumentationGovernanceTest + non-swipl unit tests

- [X] T018 Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 mvn -o test-compile surefire:test -Dtest=ArchitectureLayerTest,DocumentationGovernanceTest` in `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`

---

## Dependencies & Execution Order

- **Phase 1 (`T001`)** → **Phase 2 (`T002`–`T014` in parallel)** → **Phase 3 (`T015`–`T016` in parallel)** → **Phase 4 (`T017`)** → **Phase 5 (`T018`)**.
- **MVP Scope**: Phase 1 + Phase 2 (`T001`–`T014`).
