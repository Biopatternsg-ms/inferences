# Feature Specification: Controller Cleanup, Async Error Fix, and Lambda Simplification

**Feature Branch**: `005-controller-cleanup-lambdas`

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/05-controller-cleanup-and-lambdas"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Reliable Asynchronous Role Discovery Error Handling (Priority: P1)

When a researcher or automated pipeline triggers biological role discovery, the operation runs asynchronously in the background. Previously, the role-discovery execution sat outside its intended error-handling boundary, allowing failures during role discovery to escape uncaught instead of being captured and recorded consistently. Fixing this boundary guarantees that any failure during asynchronous role discovery is caught and logged safely with sanitized pipeline context.

**Why this priority**: An unguarded asynchronous task can fail silently without structured error diagnostics, making production troubleshooting and pipeline failure tracking unreliable.

**Independent Test**: Trigger role discovery for a pipeline whose underlying execution throws an unexpected error and verify that the error is intercepted inside the asynchronous boundary and logged without propagating an unhandled task failure.

**Acceptance Scenarios**:

1. **Given** a valid pipeline identifier and role-discovery request, **When** role discovery executes asynchronously and fails with an unexpected error, **Then** the error is caught within the asynchronous task boundary and logged safely without exposing raw unsanitized input.
2. **Given** a valid pipeline identifier and role-discovery request, **When** role discovery completes normally, **Then** the operation finishes and logs completion with the sanitized pipeline identifier.

---

### User Story 2 - Thin Entry-Point Responsibilities and Delegated Domain/Mapping Logic (Priority: P1)

The service's external request entry point must strictly coordinate incoming requests, delegate business evaluations to the domain layer, delegate response conversion to pure mappers, and format standardized responses. Currently, the entry point evaluates domain emptiness inline, manually constructs biological object response payloads inside collection transformations, and duplicates fallback user resolution and error-response construction across multiple catch blocks. Moving emptiness evaluation to the grouped-pathways domain model, delegating biological object conversion to a pure mapper, and extracting concise helpers for user resolution and error responses keeps the entry point clean, predictable, and easy to maintain.

**Why this priority**: Keeping business rules and payload construction out of the transport entry point prevents drift between layers and eliminates duplicated error-handling logic.

**Independent Test**: Query grouped pathways for empty and populated results, fetch biological objects, and trigger inference validation/runtime error paths; verify identical external behavior with domain emptiness and object mapping handled outside the entry point.

**Acceptance Scenarios**:

1. **Given** a grouped-pathways query that returns a page with zero raw pathways, zero groups, and no available lengths, **When** the entry point checks whether results exist, **Then** the domain model reports itself as empty and the entry point returns a not-found response.
2. **Given** a list of biological objects returned for a pipeline, **When** the entry point prepares the response payload, **Then** each biological object is converted through a pure, null-safe mapper rather than inline object construction.
3. **Given** an inference request with a missing or blank user field, **When** the entry point resolves the effective user, **Then** it falls back uniformly to the header user or `"anonymous"` via a single reusable helper.
4. **Given** validation or unexpected execution failures during pathway inference, **When** the entry point builds an error response, **Then** a single standardized error-response helper produces the appropriate status and sanitized message.

---

### User Story 3 - Concise Asynchronous Dispatch Without Multi-Line Lambdas (Priority: P2)

Asynchronous background dispatches (role discovery, biological object updates, role resets) and completion callbacks currently embed multi-line blocks inside inline lambdas. Extracting reusable private helpers for safe asynchronous execution and completion logging removes all multi-line lambdas while preserving uniform structured observability and sanitized logging across all background operations.

**Why this priority**: Eliminating multi-line inline blocks improves readability, prevents subtle scoping bugs like the misplaced error-handling block in Story 1, and enforces consistent observability across every async endpoint.

**Independent Test**: Inspect all asynchronous dispatch and collection transformation call sites in the entry point to confirm zero multi-line lambdas remain, and run controller tests to verify all async endpoints still return accepted responses and execute their background tasks.

**Acceptance Scenarios**:

1. **Given** any asynchronous operation triggered from the entry point, **When** dispatched to the background executor, **Then** it delegates through a shared safe-execution helper with uniform error catching and sanitized logging instead of an inline multi-line lambda.
2. **Given** completion of asynchronous biological object updates or role resets, **When** the completion callback logs success or failure, **Then** it delegates to a dedicated completion-handling helper without multi-line lambda blocks.

---

### User Story 4 - Removal of Redundant Legacy Query Overload (Priority: P3)

A redundant 6-parameter overload for querying grouped pathways exists without external endpoint exposure solely for legacy callers. Removing this unused overload after ensuring tests target the canonical query operation eliminates dead code and simplifies the entry-point surface.

**Why this priority**: Removing unexposed legacy overloads reduces confusion and keeps the entry-point contract aligned with actual external endpoints.

**Independent Test**: Remove the redundant overload, verify all main and test sources compile cleanly, and verify all controller tests pass against the canonical grouped-pathways operation.

**Acceptance Scenarios**:

1. **Given** the entry-point contract for grouped pathways, **When** the legacy unannotated overload is removed, **Then** only the canonical grouped-pathways endpoint remains and all tests pass without regression.

---

### Edge Cases

- What happens when an asynchronous role-discovery or biological-object update task throws a fatal error or runtime exception? It must be caught inside the safe async runner helper and logged safely with sanitized pipeline context.
- What happens when the grouped-pathways page returned by the use case is `null` or has empty collections and zero counts? Both `null` and `pageModel.isEmpty()` must be treated as no data found.
- What happens when both the request body user and the header user are `null` or blank? Effective user resolution must safely default to `"anonymous"`.
- What happens when the biological objects list returned for a pipeline is empty? Mapping must produce an empty list cleanly without null-pointer errors.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Asynchronous role-discovery execution MUST occur inside its error-handling boundary so all exceptions thrown during execution are caught and logged safely.
- **FR-002**: All asynchronous background dispatches and completion callbacks in the entry point MUST delegate to concise, single-purpose helper methods so zero multi-line lambdas remain.
- **FR-003**: The grouped-pathways domain model MUST expose a cohesive emptiness check (`isEmpty()`) used by the entry point instead of inline field-by-field emptiness evaluation.
- **FR-004**: Biological object response conversion MUST be delegated to a stateless, null-safe pure mapper rather than constructed inline inside a stream lambda.
- **FR-005**: Effective user resolution and standardized inference error-response construction MUST be extracted into reusable private helpers in the entry point.
- **FR-006**: The unannotated legacy 6-parameter grouped-pathways overload MUST be removed after verifying all callers and tests use the canonical query operation.
- **FR-007**: All existing log-injection sanitization (`LogSanitizer`) and HTTP status/response contracts MUST remain intact.

### Key Entities

- **Grouped Pathways Page**: Domain pagination result representing grouped biological pathways, raw totals, group totals, and available filter lengths, responsible for reporting whether it contains any data.
- **Biological Object Response**: External representation of a biological entity with its symbol and assigned roles, produced by a pure mapper from the domain object.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of asynchronous background tasks triggered from the entry point execute inside a uniform error-handling boundary (0 unguarded async invocations).
- **SC-002**: 0 multi-line lambdas, 0 inline response-object builders, and 0 inline domain emptiness calculations remain in the entry point.
- **SC-003**: 100% of architectural boundary checks and entry-point unit tests pass without regression after cleanup.
- **SC-004**: External HTTP endpoint contracts, status codes, headers, and response structures remain 100% backward-compatible for all consumers.

## Assumptions

- Existing external REST endpoint paths, query parameters, headers, and JSON response schemas remain unchanged.
- Existing `LogSanitizer` utility and pure mapper conventions established in earlier features (`001` and `002`) are reused for any new mapper or logging calls.
- Removing the unannotated 6-parameter grouped-pathways overload has no impact on external HTTP clients because it has no REST route binding.
