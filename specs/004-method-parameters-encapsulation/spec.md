# Feature Specification: Method Parameters Encapsulation

**Feature Branch**: `004-method-parameters-encapsulation`

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/04-method-parameters-encapsulation"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Encapsulate Multi-Parameter Use Case & Inbound Port Inputs (Priority: P1)

Service maintainers and callers interacting with pathway inference, pathway querying, and closing-object workflows need clean, self-documenting input objects instead of long positional parameter lists (5 to 9+ arguments). Encapsulating multi-field inputs into immutable command and query models eliminates positional argument errors, improves readability, and enforces the maximum 3 parameters governance rule across all inbound ports and use cases.

**Why this priority**: Inbound ports and use cases are the primary business entry points of the service; encapsulating their multi-parameter signatures first establishes clean domain contracts for all callers.

**Independent Test**: Can be fully tested by constructing immutable command/query inputs and invoking each inbound port/use case with `<= 3` parameters, verifying identical validation, execution, and query behavior.

**Acceptance Scenarios**:

1. **Given** a request to save closing objects, run pipeline inference, query raw pathways, or query grouped pathways, **When** the caller constructs the corresponding immutable command or query object and invokes the use case, **Then** the use case accepts at most 3 parameters and produces the exact same behavior as before.
2. **Given** internal multi-step traversal or grouping helpers inside application use cases and services, **When** invoked during inference execution, **Then** shared traversal state and configuration are passed via cohesive context objects so every method accepts at most 3 parameters.

---

### User Story 2 - Encapsulate Multi-Parameter Outbound Ports & Adapters (Priority: P2)

Maintainers working with persistence, pipeline step tracking, and external logical-inference adapters need concise method signatures (`<= 3` parameters) backed by immutable query, step-update, and execution-request objects. Reducing parameter bloat in outbound boundaries prevents fragile call sites and keeps adapter contracts aligned with domain standards.

**Why this priority**: Outbound ports and adapters currently contain methods with up to 10 parameters; encapsulating them ensures end-to-end compliance with the 3-parameter limit across every architectural layer.

**Independent Test**: Can be fully tested by invoking persistence, step-update, and logical-inference adapters with encapsulated query/command/request objects and verifying identical queries, step updates, and inference results.

**Acceptance Scenarios**:

1. **Given** a pipeline step status update, raw pathway filter query, or grouped pathway filter/count query, **When** passed to the outbound repository port and adapter, **Then** the method accepts at most 3 parameters and executes the exact same persistence or API operation.
2. **Given** a logical inference query or traversal step in the external CLI execution adapter, **When** executed, **Then** query inputs and traversal state are encapsulated into immutable request/context objects so no adapter method exceeds 3 parameters.

---

### User Story 3 - Update Callers and Verify Zero Regressions Across Existing Workflows (Priority: P3)

API controllers, upstream use cases, and existing unit tests must be updated seamlessly to construct and pass the new immutable command/query/context objects without altering any external REST endpoints, payloads, or observable business outcomes.

**Why this priority**: Updating all callers and test suites ensures full backward compatibility for API consumers while validating every refactored signature.

**Independent Test**: Can be fully tested by running the full unit and architectural test suite against the updated controllers, use cases, and adapters with zero regressions.

**Acceptance Scenarios**:

1. **Given** any existing REST endpoint or internal caller, **When** invoked with existing HTTP parameters or payloads, **Then** it constructs the encapsulated command/query object and returns the exact same response as before.
2. **Given** existing unit tests for use cases, controllers, and repository adapters, **When** updated to use the encapsulated parameter objects, **Then** all tests pass without relaxed assertions.

---

### Edge Cases

- What happens when optional fields inside an immutable command or query object are `null` (e.g., `startObject`, `endObject`, `containsObject`, `length`, `search`, `favorite`, `closingObjects`, `metrics`)? The encapsulated object preserves `null` or normalizes safe defaults (such as empty collections) without throwing errors.
- What happens when `pipelineId` or `groupId` inside a query/command object is `null` or blank? Use cases and adapters validate the field identically to prior positional parameters and return safe empty results or throw the expected validation exception.
- What happens if a caller passes a `null` command or query object itself? The target method handles `null` safely (returning empty results or throwing an explicit illegal-argument error) rather than failing unpredictably.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST introduce immutable command, query, step-update, and execution-context value objects in the domain model (or package-private context objects for internal traversal/CLI helpers) to encapsulate multi-argument inputs.
- **FR-002**: System MUST ensure that every method in inbound ports, application use cases, application services, outbound ports, and outbound adapters accepts at most 3 parameters.
- **FR-003**: System MUST refactor all multi-parameter methods across closing-object management, pipeline inference, pathway querying, grouped pathway querying/counting, pipeline step updates, and Prolog CLI execution to accept the new encapsulated parameter objects.
- **FR-004**: System MUST update all callers (including inbound REST controllers and cross-use-case calls) and unit tests to use the encapsulated parameter objects while preserving 100% external API and behavioral compatibility.
- **FR-005**: System MUST preserve all existing log-injection sanitization, hexagonal layer isolation, and automated verification gates.

### Key Entities

- **Command / Query Value Objects**: Immutable, self-documenting domain records encapsulating inputs for closing-object confirmation, pipeline inference, raw pathway filtering, grouped pathway filtering, and pipeline step updates.
- **Internal Traversal & Execution Contexts**: Cohesive immutable records encapsulating multi-field state for DFS pathway traversal and external Prolog query/process execution.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 0 methods across inbound ports, application use cases, application services, outbound ports, and outbound adapters accept more than 3 parameters.
- **SC-002**: 100% of newly introduced Command, Query, and Context parameter objects are immutable value records.
- **SC-003**: 100% of external REST API endpoints and persistence operations preserve identical request/response behavior with 0 breaking changes.
- **SC-004**: 100% of unit tests and architectural compliance checks pass after all signatures and callers are refactored.

## Assumptions

- Since `003-decompose-infer-pathways-usecase` already decomposed `InferPathwaysUseCase` into focused use cases (`RunPipelineInferenceUseCase`, `GetPathwaysUseCase`, `GetGroupedPathwaysUseCase`, etc.) and `PrologExecutionAdapter`, the encapsulation scope applies to all remaining >3-parameter methods across `domain.port.*`, `application.usecase.*`, `application.services.*`, and `infrastructure.adapters.out.*` (including `SaveClosingObjects`, `RunPipelineInference`, `GetPathways`, `GetGroupedPathways`, `ConfigAndControlRepository`, `PathwayRepository`, `PrologExecutionPort`/`PrologExecutionAdapter`, `SwiPrologCliExecutorAdapter`, and internal DFS/service helpers).
- Immutable Java `record` types are used for all new Command, Query, StepUpdate, and Context objects, matching the project constitution.
- No REST API URLs, HTTP query parameters, or JSON DTO schemas change; only internal Java port/use-case/adapter signatures are encapsulated.
