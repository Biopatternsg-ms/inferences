# Tasks: Update Inference Service Integration for `knowledge-base-service` Rename

**Input**: Design documents from `/specs/010-knowledge-base-service-rename/`
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/knowledge-base-service-api.md`, `quickstart.md`

**Organization**: Tasks are grouped by user story to enable independent implementation and verification of each story while strictly preserving Hexagonal Architecture, Java 21 conventions, and scientific `pubmedIds` semantics.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: User story mapping (`[US1]`, `[US2]`, `[US3]`)
- All file paths are relative to `services/inferences/`

---

## Phase 1: Setup (Baseline Verification)

**Purpose**: Confirm clean starting state and exact file inventory before applying the coordinated rename.

- [X] T001 Verify current `pubmed-integration` reference inventory across `src/`, `.agents/`, and `docs/` matches the 9 target files documented in `specs/010-knowledge-base-service-rename/plan.md`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Update the shared REST client configuration and outbound domain port contract that all adapters, tests, and documentation depend on.

**⚠️ CRITICAL**: Complete this phase before implementing adapter, client, and test updates.

- [X] T002 Update MicroProfile REST Client configuration key, environment variable (`KNOWLEDGE_BASE_SERVICE_URL` defaulting to `http://knowledge-base-service:8080`), and preserved timeouts (`connect-timeout=5000`, `read-timeout=30000`) in `src/main/resources/application.properties`
- [X] T003 [P] Rename outbound domain port `PubmedIntegrationRepository` to `KnowledgeBaseServiceRepository` preserving `getEventsByPipeline(String)` and `getAllKbObjects(String)` in `src/main/java/com/biopatternsg/domain/port/out/repositories/KnowledgeBaseServiceRepository.java` and delete `src/main/java/com/biopatternsg/domain/port/out/repositories/PubmedIntegrationRepository.java`

**Checkpoint**: Configuration namespace `knowledge-base-service-api` and domain outbound port `KnowledgeBaseServiceRepository` are ready.

---

## Phase 3: User Story 1 - Seamless Knowledge Base Data Retrieval After Service Rename (Priority: P1) 🎯 MVP

**Goal**: Route all four knowledge base retrieval operations (`kb-config`, `aligned-results`, `kb-events/.../by-restriction`, `biological-objects`) to `knowledge-base-service` under `/knowledge-base/...` with preserved timeouts, error handling, and sanitized logging.

**Independent Test**: Invoke `KnowledgeBaseServiceRepositoryAdapter` against a mocked `KnowledgeBaseServiceHttpClient` and verify all four operations target `/knowledge-base/...` paths, respect restriction logic, preserve `pubmedIds`, and handle 404/error responses cleanly.

### Implementation for User Story 1

- [X] T004 [US1] Rename `PubmedIntegrationHttpClient` to `KnowledgeBaseServiceHttpClient`, update `@RegisterRestClient(configKey = "knowledge-base-service-api")`, and update all 4 `@Path` annotations to `/knowledge-base/kb-config/{pipelineId}`, `/knowledge-base/aligned-results/{pipelineId}`, `/knowledge-base/kb-events/{pipelineId}/by-restriction`, and `/knowledge-base/biological-objects/{pipelineId}` in `src/main/java/com/biopatternsg/infrastructure/clients/KnowledgeBaseServiceHttpClient.java` and delete `src/main/java/com/biopatternsg/infrastructure/clients/PubmedIntegrationHttpClient.java`
- [X] T005 [US1] Rename `PubmedIntegrationRepositoryAdapter` to `KnowledgeBaseServiceRepositoryAdapter` implementing `KnowledgeBaseServiceRepository`, inject `KnowledgeBaseServiceHttpClient`, update all log messages from `pubmed-integration` to `knowledge-base-service` with `LogSanitizer.sanitize(...)`, and preserve `toKbEvent`/`toKbObject` (including `pubmedIds`) in `src/main/java/com/biopatternsg/infrastructure/adapters/out/KnowledgeBaseServiceRepositoryAdapter.java` and delete `src/main/java/com/biopatternsg/infrastructure/adapters/out/PubmedIntegrationRepositoryAdapter.java`
- [X] T006 [US1] Update `KnowledgeBaseRepositoryAdapter` to inject `KnowledgeBaseServiceRepository` (field `knowledgeBaseServiceRepository`) and replace all `pubmed-integration` log messages with `knowledge-base-service` while preserving `findPubmedMapByPipelineId` and `pubmedIds` mapping in `src/main/java/com/biopatternsg/infrastructure/adapters/out/KnowledgeBaseRepositoryAdapter.java`

**Checkpoint**: Production code compiles against `knowledge-base-service` and fulfills `FR-001` through `FR-007`.

---

## Phase 4: User Story 2 - Consistent Terminology Across Integration Boundaries, Logs, and Documentation (Priority: P2)

**Goal**: Eliminate all residual `pubmed-integration` references from automated tests and active service documentation while passing ArchUnit and documentation governance checks.

**Independent Test**: Run `grep` across `src/`, `.agents/`, and `docs/` confirming zero legacy service references and verify `KnowledgeBaseServiceRepositoryAdapterTest`, `ArchitectureLayerTest`, and `DocumentationGovernanceTest` pass.

### Implementation for User Story 2

- [X] T007 [P] [US2] Rename `PubmedIntegrationRepositoryAdapterTest` to `KnowledgeBaseServiceRepositoryAdapterTest` and update mocks, imports, and class references to `KnowledgeBaseServiceHttpClient` and `KnowledgeBaseServiceRepositoryAdapter` in `src/test/java/com/biopatternsg/infrastructure/adapters/out/KnowledgeBaseServiceRepositoryAdapterTest.java` and delete `src/test/java/com/biopatternsg/infrastructure/adapters/out/PubmedIntegrationRepositoryAdapterTest.java`
- [X] T008 [P] [US2] Update `@InjectMock` field and import from `PubmedIntegrationRepository` to `KnowledgeBaseServiceRepository` in `src/test/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceControllerTest.java`
- [X] T009 [P] [US2] Update service name (`pubmed-integration` → `knowledge-base-service`), `configKey` (`knowledge-base-service-api`), and port/adapter/client names (`KnowledgeBaseServiceRepository`, `KnowledgeBaseServiceRepositoryAdapter`, `KnowledgeBaseServiceHttpClient`) in `.agents/architecture.md`
- [X] T010 [P] [US2] Update references from `pubmed-integration` to `knowledge-base-service` while preserving `List<String> pubmedIds` in `docs/PLAN_TAREAS_FASE2_PRODUCCION.md`

**Checkpoint**: All tests and active documentation reflect `knowledge-base-service` consistently (`FR-008`, `FR-009`).

---

## Phase 5: User Story 3 - Preservation of Scientific Publication References and Inference Outcomes (Priority: P3)

**Goal**: Explicitly verify that PubMed bibliographic identifiers (`pubmedIds`), event-to-publication mappings, Prolog inference logic, and MongoDB schemas remain completely unchanged.

**Independent Test**: Confirm unit tests assert `pubmedIds` propagation on `KbEvent` mapping and verify `grep -rn "pubmedIds" src/main/java/` matches all expected domain/DTO/mapper classes.

### Verification for User Story 3

- [X] T011 [US3] Verify `pubmedIds` preservation in `KnowledgeBaseServiceRepositoryAdapterTest` assertions (`src/test/java/com/biopatternsg/infrastructure/adapters/out/KnowledgeBaseServiceRepositoryAdapterTest.java`) and confirm `KbEvent`, `KbEventDTO`, `PathwayEvent`, `PathwayMapper`, and `GroupedPathwayMapper` retain `pubmedIds` unchanged

**Checkpoint**: Scientific publication metadata and inference behavior are verified unchanged (`FR-010`, `SC-004`).

---

## Phase 6: Polish & Cross-Cutting Verification

**Purpose**: Run final automated build, test, architecture, documentation governance, and zero-legacy reference gates from `quickstart.md`.

- [X] T012 Execute zero-legacy reference scan (`grep -rn -E "pubmed-integration|PUBMED_INTEGRATION|PubmedIntegration|pubmedIntegration|/pubmed/" src/ .agents/ docs/`) and confirm 0 matches
- [X] T013 Run `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw clean compile` and `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./mvnw test` (verifying `KnowledgeBaseServiceRepositoryAdapterTest`, `ArchitectureLayerTest`, `DocumentationGovernanceTest`, and full suite) per `specs/010-knowledge-base-service-rename/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: No dependencies — starts immediately.
- **Phase 2 (Foundational)**: Depends on Phase 1 — **BLOCKS** US1 and US2 (`T002` and `T003` can run in parallel).
- **Phase 3 (US1 - P1 MVP)**: Depends on `T002` and `T003`. Execution order inside US1: `T004` → `T005` → `T006`.
- **Phase 4 (US2 - P2)**: `T009` and `T010` (documentation) can run in parallel with US1; `T007` and `T008` (tests) depend on `T003`–`T005` and can run in parallel with each other.
- **Phase 5 (US3 - P3)**: Depends on `T005` and `T007`.
- **Phase 6 (Polish & Verification)**: Depends on all prior phases (`T001`–`T011`).

### Parallel Opportunities

```bash
# Phase 2 (parallel):
Task T002: Update src/main/resources/application.properties
Task T003: Rename PubmedIntegrationRepository -> KnowledgeBaseServiceRepository

# Phase 4 (parallel after T005):
Task T007: Rename PubmedIntegrationRepositoryAdapterTest -> KnowledgeBaseServiceRepositoryAdapterTest
Task T008: Update InferenceControllerTest.java
Task T009: Update .agents/architecture.md
Task T010: Update docs/PLAN_TAREAS_FASE2_PRODUCCION.md
```

## Implementation Strategy

### MVP First (User Story 1)
1. Complete Phase 1 + Phase 2 (`T001`–`T003`).
2. Complete Phase 3 (`T004`–`T006`) — production integration with `knowledge-base-service` is functionally complete.
3. Complete Phase 4 (`T007`–`T010`) — tests and active docs aligned.
4. Complete Phase 5 & Phase 6 (`T011`–`T013`) — validate `pubmedIds` preservation, zero legacy references, compilation, and full test suite.
