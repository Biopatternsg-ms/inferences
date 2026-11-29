# Feature Specification: Immutable Constructor Injection and Explicit String Representations

**Feature Branch**: `006-constructor-injection-tostring`

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/06-constructor-injection-and-explicit-tostring"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Immutable Dependency Wiring in Outbound Adapters (Priority: P1)

As a maintainer and operator of the inference service, all outbound integration adapters must receive their required configuration properties and external service clients at construction time as immutable dependencies rather than mutable field injections. This guarantees that adapters cannot be instantiated in a partially initialized state, simplifies isolated unit testing without reflection-based field injection, and eliminates unused injected fields.

**Why this priority**: Mutable field injection hides required dependencies, complicates unit testing, and allows partially initialized adapter instances.

**Independent Test**: Instantiate each refactored outbound adapter directly through its constructor with test doubles and verify that all operations execute identically without framework field-injection reflection.

**Acceptance Scenarios**:

1. **Given** an outbound integration adapter requiring external client or configuration dependencies, **When** the adapter is constructed, **Then** all dependencies are supplied via a single explicit constructor and stored as immutable fields.
2. **Given** any refactored outbound adapter, **When** inspected for unused or mutable injected fields, **Then** zero field-injected dependencies and zero unused injected fields remain.

---

### User Story 2 - Explicit String Representations on Domain Models and Payloads (Priority: P1)

As a developer or support engineer reviewing diagnostic logs and debugging traces, every domain model and external request/response payload must provide a meaningful, explicit string representation instead of falling back to an opaque default object identity string. Any sensitive fields introduced in the future must be excluded from string output.

**Why this priority**: Default identity strings (`ClassName@hash`) obscure diagnostic logs and trigger static-analysis quality findings across domain models and payloads.

**Independent Test**: Invoke `toString()` on `Inference` and each listed request/response payload and verify that the output includes meaningful field values rather than a default object identity hash.

**Acceptance Scenarios**:

1. **Given** an `Inference` domain model or any listed request/response payload instance, **When** its string representation is requested, **Then** a structured, human-readable string containing its non-sensitive state is returned.
2. **Given** all models and payloads in the domain and external payload packages, **When** audited for explicit string representations, **Then** every non-trivial model and payload defines an explicit `toString()` implementation while preserving existing serialization behavior.

---

### Edge Cases

- What happens when an outbound adapter has multiple configuration properties or external clients? All required dependencies must be passed cleanly through its constructor without breaking runtime dependency resolution.
- What happens when a domain model or payload contains `null` fields and its string representation is logged or inspected? The explicit `toString()` must handle `null` field values safely without throwing exceptions.
- What happens when external clients serialize or deserialize request/response payloads? Adding explicit `toString()` support must not alter JSON field names, types, or serialization compatibility.
- What happens if an adapter or use case listed in the original problem statement was already refactored or removed in an earlier feature? Remaining classes are verified and brought into full compliance without reintroducing removed legacy components.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: All outbound adapters under `infrastructure.adapters.out` MUST use immutable constructor-based dependency injection with zero mutable field injection.
- **FR-002**: Any unused injected fields discovered during adapter refactoring MUST be removed.
- **FR-003**: `Inference` in the domain model and all 8 listed request/response payloads MUST provide explicit, null-safe `toString()` implementations.
- **FR-004**: Explicit `toString()` implementations MUST preserve full backward compatibility for serialization, deserialization, and equality/hash behavior.
- **FR-005**: Any sensitive fields present or added in models/payloads MUST be excluded from `toString()` output.
- **FR-006**: Existing unit tests and architectural boundary checks MUST pass after refactoring.

### Key Entities

- **Outbound Integration Adapters**: Components connecting the service to configuration/control, ontologies, PubMed integration, and external Prolog execution.
- **Inference Domain Model & Request/Response Payloads**: Core domain configuration entity (`Inference`) and external request/response data structures (`FindRolesRequestDTO`, `InferenceRequestDTO`, `InferenceResponseDTO`, `PathwayGraphEdgeDTO`, `PathwayGraphNodeDTO`, `PathwayGraphResponseDTO`, `PathwayInferenceRequestDTO`, `PathwayInferenceResponseDTO`).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 0 outbound adapters use mutable field injection (100% constructor-injected immutable dependencies).
- **SC-002**: 100% of domain models and request/response payloads define an explicit `toString()` representation (0 fallback `Object.toString()` usages in those packages).
- **SC-003**: 100% of existing unit tests (excluding environment-blocked external Prolog binary tests) and architectural layer checks pass without regression.
- **SC-004**: 100% backward compatibility in external JSON payload serialization/deserialization.

## Assumptions

- `InferPathwaysUseCase` referenced in the source SDD problem statement was already decomposed and removed in feature `003-decompose-infer-pathways-usecase`; its replacement use cases already use constructor injection and will be verified rather than recreated.
- No sensitive credentials or secret tokens currently reside in `Inference` or the 8 listed DTOs; standard exclusion annotations remain the mechanism for any future sensitive attributes.
- Adding `@ToString` to existing DTO classes preserves existing Jackson/JSON serialization and deserialization behavior.
