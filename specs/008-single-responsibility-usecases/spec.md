# Feature Specification: Single-Responsibility Inference and Closing-Objects Use Cases

**Feature Branch**: `008-single-responsibility-usecases`

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/08-single-responsibility-inference-and-closing-usecases"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Split Inference Management into Single-Responsibility Operations (Priority: P1)

Currently, inference configuration management bundles creation/updates (plus pipeline step notifications) with three distinct read queries (by pipeline identifier, by inference identifier, and listing all configurations) inside a single multi-method port and implementation. Splitting this into four focused, action-oriented operations (`CreateInference`, `GetInferenceByPipelineId`, `GetInferenceById`, `GetAllInferences`) ensures each operation has a single reason to change and a clear single entry point.

**Why this priority**: Decoupling write orchestration from read queries prevents unrelated read changes from affecting pipeline step notifications and keeps each operation concise and independently testable.

**Independent Test**: Exercise each of the four focused operations (`CreateInference`, `GetInferenceByPipelineId`, `GetInferenceById`, `GetAllInferences`) independently and verify identical persistence, step-notification, and query behavior.

**Acceptance Scenarios**:

1. **Given** a valid inference configuration and user identifier, **When** `CreateInference` executes, **Then** the configuration is persisted with normalized defaults and `CONFIGURE_INFERENCES` is reported as completed.
2. **Given** an existing inference configuration, **When** `GetInferenceByPipelineId`, `GetInferenceById`, or `GetAllInferences` executes, **Then** each returns the matching configuration(s) independently without write-side dependencies.
3. **Given** the legacy multi-method inference management port and implementation, **When** migration completes, **Then** the legacy port and multi-method implementation are removed with zero remaining callers.

---

### User Story 2 - Split Closing-Objects Write Orchestration from Retrieval (Priority: P1)

Currently, closing-object persistence and inference triggering share a port and implementation with closing-object retrieval. Extracting `GetClosingObjects` into its own dedicated read operation leaves `SaveClosingObjects` focused solely on saving target closing objects, updating step status, and triggering pathway inference.

**Why this priority**: Separating read retrieval from write/orchestration removes mixed responsibilities and aligns closing-object operations with the single-entry-point convention.

**Independent Test**: Invoke `SaveClosingObjects` for persistence/inference triggering and `GetClosingObjects` for retrieval independently and verify identical behavior and error handling.

**Acceptance Scenarios**:

1. **Given** a pipeline identifier and closing objects command, **When** `SaveClosingObjects` executes, **Then** closing objects are persisted, step notifications are emitted, and pathway inference is triggered.
2. **Given** a pipeline identifier, **When** `GetClosingObjects` executes, **Then** saved closing objects are returned (or an empty list when the identifier is blank or no configuration exists).

---

### User Story 3 - Seamless Entry-Point Wiring and Governance Parity (Priority: P2)

The service's external entry point must route incoming requests to the new single-responsibility inbound ports while preserving all existing external routes, status codes, and response payloads. Automated architectural, documentation-governance, and unit verification must pass without regression.

**Why this priority**: Consumers must experience zero breaking changes, and repository documentation governance requires 1:1 parity between use cases and documentation.

**Independent Test**: Compile the service, run architectural layer checks, documentation governance checks, and all unit tests covering the split use cases.

**Acceptance Scenarios**:

1. **Given** external HTTP requests for creating/querying inferences and saving/retrieving closing objects, **When** handled by the entry point, **Then** all routes, headers, status codes, and JSON payloads behave identically to before the split.
2. **Given** the updated set of concrete use cases, **When** architectural and documentation governance checks execute, **Then** 100% of checks pass with zero orphaned or undocumented use cases.

---

### Edge Cases

- What happens when `GetClosingObjects` receives a null or blank `pipelineId`, or when no inference configuration exists? It returns an empty list gracefully without throwing.
- What happens when `GetInferenceByPipelineId` or `GetInferenceById` cannot find a matching configuration? Each returns an empty optional result so the entry point returns `404 Not Found`.
- What happens to existing documentation for `ManageInferenceUseCase` when it is replaced by the four new use cases? Its stale doc must be removed and replaced by docs/links for `CreateInferenceUseCase`, `GetInferenceByPipelineIdUseCase`, `GetInferenceByIdUseCase`, `GetAllInferencesUseCase`, and `GetClosingObjectsUseCase` to maintain governance parity.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: `InferenceUseCase` and `ManageInferenceUseCase` MUST be decomposed into four single-entry-point inbound ports and use cases: `CreateInference` / `CreateInferenceUseCase`, `GetInferenceByPipelineId` / `GetInferenceByPipelineIdUseCase`, `GetInferenceById` / `GetInferenceByIdUseCase`, and `GetAllInferences` / `GetAllInferencesUseCase`, each exposing a single `execute(...)` method.
- **FR-002**: `SaveClosingObjects` / `SaveClosingObjectsUseCase` MUST expose only `execute(SaveClosingObjectsCommand)`, and `GetClosingObjects` / `GetClosingObjectsUseCase` MUST be extracted with `execute(String pipelineId)`.
- **FR-003**: Legacy `InferenceUseCase` and `ManageInferenceUseCase` MUST be removed once all callers and tests are migrated.
- **FR-004**: The service entry point (`InferenceController`) MUST inject and invoke the new dedicated inbound ports while preserving all existing HTTP routes, status codes, headers, and response payloads.
- **FR-005**: Unit tests MUST be updated/split to cover every new single-responsibility use case.
- **FR-006**: Architectural checks, documentation governance parity (`.agents/use_cases/*`, `README.md`, `architecture.md`), and unit tests MUST pass after refactoring.

### Key Entities

- **Inference Configuration Operations**: Single-responsibility operations for creating/updating (`CreateInference`) and querying (`GetInferenceByPipelineId`, `GetInferenceById`, `GetAllInferences`) pipeline inference configurations.
- **Closing Objects Operations**: Single-responsibility operations for saving/triggering (`SaveClosingObjects`) and retrieving (`GetClosingObjects`) pipeline closing objects.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of decomposed inference and closing-object inbound ports expose exactly 1 `execute(...)` method.
- **SC-002**: 0 references to legacy `InferenceUseCase` or `ManageInferenceUseCase` remain in main or test sources.
- **SC-003**: 100% of architectural boundary checks, documentation governance checks, and unit tests pass without regression.
- **SC-004**: 100% backward compatibility in external REST endpoints and response schemas.

## Assumptions

- `FindRoles`, `GetBiologicalObjects`, `UpdateBiologicalObjects`, and `ResetBiologicalObjectsRoles` already follow the single `execute(...)` pattern and require no changes.
- Existing `DocumentationGovernanceTest` enforces 1:1 parity between concrete `*UseCase.java` classes and `.agents/use_cases/*.md` + `README.md` + `architecture.md`, so documentation must be updated alongside the code split.
