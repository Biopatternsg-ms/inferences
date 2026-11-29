# Feature Specification: Decompose InferPathwaysUseCase

**Feature Branch**: `003-decompose-infer-pathways-usecase`

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/03-decompose-infer-pathways-usecase"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Separate Pathway Operations into Single-Responsibility Capabilities (Priority: P1)

Service maintainers and downstream consumers need the monolithic pathway inference module (currently bundling 11 unrelated operations in a 2,064-line component) split into focused, single-responsibility business capabilities: pipeline inference orchestration, file-based pathway generation, paginated raw pathway querying, grouped pathway querying, favorite toggling, consolidated graph retrieval, and pathway cleanup. Breaking these apart makes each business operation independently understandable, testable, and safe to evolve without side effects on unrelated flows.

**Why this priority**: Decomposing the oversized God Class into cohesive single-responsibility capabilities is the core architectural goal (`REQ-03`) and removes the primary bottleneck to maintainability and testing.

**Independent Test**: Can be fully tested by exercising each single-responsibility capability (inference execution, file generation, raw pathway queries, grouped pathway queries, favorite updates, graph retrieval, and deletion) independently through its own entry point and verifying identical outcomes to the legacy monolith.

**Acceptance Scenarios**:

1. **Given** a request to query raw pathways, grouped pathways, toggle a favorite, retrieve a pathway graph, or delete pipeline pathways, **When** the corresponding operation is invoked, **Then** it is handled by a dedicated, single-responsibility use case that does not depend on inference execution or file-generation logic.
2. **Given** a request to run pipeline pathway inference or generate pathways from files, **When** invoked, **Then** each execution flow is handled by its own dedicated use case without coupling to query or favorite-management operations.

---

### User Story 2 - Isolate Reusable Grouping & Graph Algorithms and Remove Infrastructure Leaks (Priority: P2)

Architects and developers need reusable pathway-grouping and graph-consolidation algorithms extracted into dedicated application services behind clear interfaces, while all direct file I/O, JSON serialization, and external process execution are moved out of the application layer into infrastructure adapters. Keeping business orchestration free of low-level I/O and serialization details ensures strict hexagonal layer isolation and simplifies unit testing with pure domain inputs.

**Why this priority**: Removing JSON parsing, filesystem I/O, and subprocess stream reading from the application layer resolves architectural boundary violations and prevents infrastructure coupling from spreading.

**Independent Test**: Can be fully tested by verifying that the application layer contains zero imports of JSON serialization libraries or direct filesystem/process I/O, and by testing the grouping and graph-consolidation services with in-memory domain objects.

**Acceptance Scenarios**:

1. **Given** inferred pathways and role/PubMed metadata, **When** grouped pathways or consolidated pathway graphs are constructed, **Then** reusable application services perform the grouping and graph consolidation deterministically behind service interfaces.
2. **Given** logical inference execution or file-based generation requiring filesystem workspace management, process execution, or JSON parsing, **When** executed, **Then** all filesystem, process, and JSON operations occur exclusively in infrastructure adapters behind outbound domain ports.

---

### User Story 3 - Preserve 100% API and Behavioral Compatibility Across Callers (Priority: P3)

API consumers, upstream pipeline orchestrators, and existing callers must experience zero breaking changes when the monolithic pathway component is decomposed. All existing endpoints, request payloads, response structures, pagination metadata, and status transitions must continue working identically.

**Why this priority**: Preserving backward compatibility guarantees safe, zero-downtime adoption for all existing clients and test suites.

**Independent Test**: Can be fully tested by running all existing API endpoint and pipeline-closing integration/unit tests against the decomposed capabilities and confirming identical HTTP statuses, payloads, and persisted data.

**Acceptance Scenarios**:

1. **Given** any existing REST endpoint for pathway inference, file generation, raw/grouped pathway retrieval, favorite updates, graph retrieval, or deletion, **When** called with existing request formats, **Then** the response status, headers, and payload structure match prior behavior 100%.
2. **Given** an upstream caller triggering pipeline inference after saving closing objects, **When** inference runs, **Then** it delegates seamlessly to the dedicated pipeline inference capability and returns the expected execution result.

---

### Edge Cases

- What happens when a query requests grouped pathways, raw pathways, or a graph for a pipeline with no stored data? Each dedicated query use case returns empty collections, zero counts, or an empty optional without throwing errors.
- What happens when a legacy caller or test invokes a method with `null` or blank `pipelineId`? Each decomposed use case validates inputs consistently and returns safe empty defaults or throws the expected validation error.
- What happens if temporary files or directories are created during external logical inference execution? The infrastructure adapter guarantees cleanup of temporary workspace artifacts even when execution fails or times out.
- What happens when `grouped_pathways` or `pathway_graphs` are queried before or after pathway deletion? Deletion removes raw pathways, grouped pathways, and consolidated graphs atomically for the target `pipelineId` and returns the deleted count.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST decompose the monolithic pathway inference component into seven single-responsibility inbound ports and corresponding use cases: pipeline inference orchestration, file-based pathway generation, raw pathway retrieval/counting, grouped pathway retrieval, grouped pathway favorite toggling, consolidated graph retrieval, and pathway deletion.
- **FR-002**: System MUST extract reusable pathway-grouping and consolidated graph-building algorithms into dedicated application service interfaces and implementations.
- **FR-003**: System MUST remove all direct JSON serialization, filesystem I/O, and external subprocess stream handling from the application layer, encapsulating those operations in infrastructure adapters behind outbound domain ports.
- **FR-004**: System MUST update all inbound controllers and dependent use cases to invoke the new single-responsibility inbound ports while preserving 100% backward compatibility across all existing API endpoints and response contracts.
- **FR-005**: System MUST maintain all existing security sanitization, concurrency bounds, temporary-resource cleanup, and hexagonal architectural layer isolation rules.
- **FR-006**: System MUST pass all architectural compliance checks and unit tests covering the decomposed use cases, application services, and adapters.

### Key Entities

- **Single-Responsibility Pathway Use Case**: A focused application component owning exactly one pathway business capability (e.g., running pipeline inference, querying grouped pathways, updating favorite state, or deleting pipeline pathways).
- **Pathway Grouping & Graph Consolidation Services**: Reusable application-layer services that transform raw inferred pathways into grouped pathway summaries and consolidated node/edge graphs.
- **Dynamic Inference Execution Port**: An outbound domain boundary encapsulating external logical inference execution, workspace preparation, JSON result parsing, and cleanup inside the infrastructure layer.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of the 11 operations previously bundled in `InferPathwaysUseCase` are separated into 7 single-responsibility use cases, with 0 God Classes exceeding a single cohesive business responsibility.
- **SC-002**: 0 classes in the application layer import JSON serialization libraries (`com.fasterxml.jackson.*`) or perform direct filesystem/subprocess I/O (`java.nio.file.*`, `ProcessBuilder`).
- **SC-003**: 100% of existing REST endpoints and upstream use-case callers preserve identical request/response contracts with 0 breaking API changes.
- **SC-004**: 100% of architectural layer checks and unit tests for the decomposed use cases, application services, and adapters pass.

## Assumptions

- Replacing the monolithic `InferPathways` port (or keeping a thin facade only if external callers require it, while migrating `InferenceController` and `SaveClosingObjectsUseCase` to the 7 dedicated inbound ports) satisfies `REQ-03` cleanly without leaving dead code.
- Existing `InferPathwaysUseCaseDynamicTest` and `InferenceControllerTest` will be updated to target the new dedicated inbound ports/use cases (`RunPipelineInference`, `GeneratePathwaysFromFiles`, etc.) while preserving all behavioral assertions.
- Moving Prolog file generation, `swipl` subprocess execution, and JSON output loading (`inicios.json`, `finales.json`, etc.) into an infrastructure adapter behind an outbound port keeps the application layer pure Java orchestration.
