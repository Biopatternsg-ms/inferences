---

description: "Task list for Log Injection Sanitization (001-log-injection-sanitization)"
---

# Tasks: Log Injection Sanitization

**Input**: Design documents from `/specs/001-log-injection-sanitization/`
**Prerequisites**: [plan.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/plan.md), [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/spec.md), [research.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/research.md), [data-model.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/data-model.md), [log-sanitizer-contract.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/contracts/log-sanitizer-contract.md)

**Tests**: Unit tests (`LogSanitizerTest.java`) and ArchUnit verification (`ArchitectureLayerTest.java`) are included as required by the specification and constitution.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., `US1`, `US2`, `US3`)
- Include exact file paths in descriptions

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Confirm baseline compilation and existing test suite health before applying sanitization changes

- [X] T001 Verify baseline compilation and existing tests pass via `mvn clean test` at repository root `pom.xml`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Create the pure, framework-free domain sanitization utility required by all user stories

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T002 Create `public final class LogSanitizer` with `private` constructor and `public static String sanitize(Object value)` (returning `"null"` for `null`, replacing `\r`, `\n`, and `\t` with `_`, preserving clean strings and `""`, and using zero imports outside `java.lang`) in `src/main/java/com/biopatternsg/domain/util/LogSanitizer.java`

**Checkpoint**: `LogSanitizer` exists in `com.biopatternsg.domain.util` — user story implementation can now begin in parallel

---

## Phase 3: User Story 1 - Sanitize User-Supplied Inputs in Service Logs (Priority: P1) 🎯 MVP

**Goal**: Neutralize all user-supplied identifiers, search parameters, headers, and request paths before logging across filters, controllers, and application use cases

**Independent Test**: Submit or invoke filter, controller, and use-case operations with identifiers, queries, or paths containing `\r`, `\n`, and `\t`, and verify all resulting log lines are single-line with those characters replaced by `_`

### Implementation for User Story 1

- [X] T003 [P] [US1] Wrap user-supplied request path/URI arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/infrastructure/filters/InferencesPathFilter.java`
- [X] T004 [P] [US1] Wrap all user-supplied path, query, header, and body identifier arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T005 [P] [US1] Wrap all dynamic/user-supplied arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/application/usecase/FindRolesUseCase.java`
- [X] T006 [P] [US1] Wrap all dynamic/user-supplied arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/application/usecase/GetBiologicalObjectsUseCase.java`
- [X] T007 [P] [US1] Wrap all dynamic/user-supplied arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/application/usecase/InferPathwaysUseCase.java`
- [X] T008 [P] [US1] Wrap all dynamic/user-supplied arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/application/usecase/ManageInferenceUseCase.java`
- [X] T009 [P] [US1] Wrap all dynamic/user-supplied arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/application/usecase/ResetBiologicalObjectsRolesUseCase.java`
- [X] T010 [P] [US1] Wrap all dynamic/user-supplied arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/application/usecase/SaveClosingObjectsUseCase.java`
- [X] T011 [P] [US1] Wrap all dynamic/user-supplied arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/application/usecase/UpdateBiologicalObjectsUseCase.java`

**Checkpoint**: All inbound filters, controllers, and use cases sanitize user-supplied log arguments (MVP complete)

---

## Phase 4: User Story 2 - Sanitize External System and Data Store Values in Logs (Priority: P2)

**Goal**: Neutralize all externally sourced identifiers, API responses, persistence values, and subprocess outputs/errors before logging across all outbound adapters

**Independent Test**: Simulate external REST responses, MongoDB records, and SWI-Prolog CLI outputs/errors containing `\r`, `\n`, and `\t`, and verify all outbound adapter log statements emit single-line sanitized values

### Implementation for User Story 2

- [X] T012 [P] [US2] Wrap all dynamic/external arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/out/KnowledgeBaseRepositoryAdapter.java`
- [X] T013 [P] [US2] Wrap all dynamic/external arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/out/OntologiesRepositoryAdapter.java`
- [X] T014 [P] [US2] Wrap all dynamic/external arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/out/PathwayRepositoryAdapter.java`
- [X] T015 [P] [US2] Wrap all dynamic/external arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/out/PubmedIntegrationRepositoryAdapter.java`
- [X] T016 [P] [US2] Wrap all dynamic/external arguments in SLF4J log calls with `LogSanitizer.sanitize(...)` in `src/main/java/com/biopatternsg/infrastructure/adapters/out/SwiPrologCliExecutorAdapter.java`

**Checkpoint**: Both User Stories 1 and 2 are complete; all 14 service classes sanitize untrusted/external log arguments

---

## Phase 5: User Story 3 - Provide a Single Reusable Sanitization Capability Across Layers (Priority: P3)

**Goal**: Verify `LogSanitizer` behavior in isolation and confirm architectural purity across all hexagonal layers

**Independent Test**: Run `LogSanitizerTest` and `ArchitectureLayerTest` to confirm `null`, `\r\n`, `\n`, `\r`, `\t`, empty, clean, and non-string inputs behave per contract with zero forbidden layer dependencies

### Tests & Verification for User Story 3

- [X] T017 [P] [US3] Create unit tests verifying `null` (`"null"`), CRLF (`\r\n` → `__`), LF (`\n` → `_`), CR (`\r` → `_`), tab (`\t` → `_`), empty string (`""`), clean strings, and non-string objects in `src/test/java/com/biopatternsg/domain/util/LogSanitizerTest.java`
- [X] T018 [US3] Verify domain purity (zero non-`java.lang` imports) in `src/main/java/com/biopatternsg/domain/util/LogSanitizer.java` and run ArchUnit checks in `src/test/java/archtest/ArchitectureLayerTest.java`

**Checkpoint**: All user stories are independently verified and compliant with hexagonal architecture rules

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Final audit and full Maven verification gate

- [X] T019 Audit all `log.info`, `log.warn`, `log.error`, and `log.debug` calls across `src/main/java/com/biopatternsg/` to confirm no unsanitized dynamic/untrusted arguments remain
- [X] T020 Run full verification suite (`mvn clean verify`) and validate outcomes against `specs/001-log-injection-sanitization/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately (`T001`).
- **Foundational (Phase 2)**: Depends on Setup (`T001`) — BLOCKS all user stories (`T002`).
- **User Story 1 (Phase 3)**: Depends on Foundational (`T002`) — `T003`–`T011` can all run in parallel.
- **User Story 2 (Phase 4)**: Depends on Foundational (`T002`) — `T012`–`T016` can all run in parallel and independently of US1.
- **User Story 3 (Phase 5)**: Depends on Foundational (`T002`) — `T017` can run in parallel with US1/US2; `T018` validates the full codebase.
- **Polish (Phase 6)**: Depends on completion of US1, US2, and US3 (`T019` → `T020`).

### Parallel Opportunities

- **Within US1**: All 9 file updates (`T003`–`T011`) touch distinct files and can run concurrently.
- **Within US2**: All 5 adapter updates (`T012`–`T016`) touch distinct files and can run concurrently.
- **Across Stories**: After `T002`, US1, US2, and `T017` (US3 unit tests) can proceed in parallel.

### Parallel Example: User Story 1

```text
T003 (InferencesPathFilter.java)
T004 (InferenceController.java)
T005 (FindRolesUseCase.java)
T006 (GetBiologicalObjectsUseCase.java)
T007 (InferPathwaysUseCase.java)
T008 (ManageInferenceUseCase.java)
T009 (ResetBiologicalObjectsRolesUseCase.java)
T010 (SaveClosingObjectsUseCase.java)
T011 (UpdateBiologicalObjectsUseCase.java)
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1 (`T001`) + Phase 2 (`T002`).
2. Complete Phase 3 (`T003`–`T011`) to neutralize all user-supplied inputs in filters, controllers, and use cases.
3. **STOP and VALIDATE**: Run `mvn test` and verify inbound log sanitization.

### Incremental Delivery

1. Setup + Foundational (`T001`–`T002`) → Shared sanitizer ready.
2. User Story 1 (`T003`–`T011`) → Inbound & application layers protected (MVP).
3. User Story 2 (`T012`–`T016`) → Outbound adapters protected.
4. User Story 3 (`T017`–`T018`) → Unit test & ArchUnit verification.
5. Polish (`T019`–`T020`) → Full audit and `mvn clean verify`.
