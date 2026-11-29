# Feature Specification: Static Pure Mappers

**Feature Branch**: `002-static-pure-mappers`

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/02-static-pure-mappers"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Convert Data Mappers to Stateless Pure Utilities (Priority: P1)

Maintainers and service developers need all data-transformation components between API payloads, domain models, and persistence records to operate as stateless, deterministic, non-instantiable utilities with standardized naming and null-safe behavior. Eliminating runtime instance state and dependency injection from mappers ensures predictable transformations with zero lifecycle overhead.

**Why this priority**: Removing runtime instantiation and standardizing pure, null-safe mapping methods is the core architectural requirement (`REQ-02`) and directly unblocks simplifying all callers.

**Independent Test**: Can be fully tested by invoking every mapper transformation directly without a runtime container or dependency injection, passing valid, partial, and `null` inputs, and verifying identical deterministic outputs.

**Acceptance Scenarios**:

1. **Given** a `null` single object (request, domain model, or persistence record) is passed to any mapper conversion, **When** the conversion is invoked, **Then** it safely returns `null` without throwing a null-reference error.
2. **Given** a `null` or empty collection is passed to any list conversion, **When** the conversion is invoked, **Then** it safely returns an empty list without mutating inputs or throwing an error.
3. **Given** valid inference or pathway data, **When** converted across request, domain, persistence, and response representations, **Then** every field is preserved accurately and deterministically.

---

### User Story 2 - Split Oversized Pathway Mapping into Cohesive Single-Focus Mappers (Priority: P2)

Maintainers need the oversized pathway mapping component (currently mixing raw pathways, grouped pathways, pathway graphs, and execution results in one large module) decomposed into focused, single-responsibility mappers with shallow, single-expression transformations. Smaller, cohesive mappers reduce cognitive load, eliminate multi-line inline transformations, and make each domain concept independently maintainable.

**Why this priority**: Separating mixed responsibilities and removing multi-line inline logic makes the mapping layer maintainable and compliant with clean-code governance.

**Independent Test**: Can be fully tested by verifying each cohesive mapper independently against its own domain concept (raw pathways, grouped pathways, pathway graphs) and confirming zero multi-line inline transformation blocks remain.

**Acceptance Scenarios**:

1. **Given** raw biological pathways, grouped pathways, and pathway graphs, **When** each is transformed between persistence, domain, and API response forms, **Then** each transformation is handled by a dedicated mapper focused on that single domain concept.
2. **Given** collection or nested-element transformations inside any mapper, **When** reviewed or executed, **Then** no multi-line inline transformation blocks exist; nested logic is delegated to dedicated pure helper functions.

---

### User Story 3 - Decouple Controllers and Persistence Adapters from Mapper Instances (Priority: P3)

Service components that orchestrate HTTP requests or persistence operations should invoke pure mapping transformations directly without holding injected mapper dependencies. Removing unnecessary mapper fields simplifies component constructors, reduces test setup boilerplate, and enforces strict statelessness.

**Why this priority**: Updating callers completes the transition from managed instances to pure static utilities and keeps all existing endpoints and repository operations working seamlessly.

**Independent Test**: Can be fully tested by instantiating and testing controllers and persistence adapters without supplying mapper dependencies, and verifying all API and persistence behaviors remain unchanged.

**Acceptance Scenarios**:

1. **Given** an inbound controller or outbound persistence adapter, **When** it converts incoming requests, persistence records, or outgoing responses, **Then** it invokes the pure mapping operations directly without an injected mapper instance.
2. **Given** existing API endpoints and repository queries, **When** exercised after decoupling, **Then** all responses and persisted records match prior behavior with zero regressions.

---

### Edge Cases

- What happens when a mapper receives a `null` input object? Single-object conversions return `null`; list conversions return an empty immutable list.
- What happens when a nested collection or optional sub-object inside a domain model or persistence record is `null`? The mapper handles it safely using empty defaults or `null` without throwing errors.
- What happens if a caller attempts to instantiate a mapper utility? Instantiation is prevented at compile time and/or runtime.
- What happens when existing callers or tests reference legacy mapper instance methods? All callers and tests are updated to use the standardized pure mapping entry points so no broken references remain.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST make all data mappers non-instantiable, stateless utility components with zero runtime container or dependency-injection lifecycle annotations.
- **FR-002**: System MUST expose all mapping conversions as deterministic, null-safe pure operations that return `null` for `null` single-object inputs and empty lists for `null` collection inputs.
- **FR-003**: System MUST standardize mapping operation names across all mappers to clearly distinguish direction and cardinality (`requestToModel`, `collectionToModel` / `collectionToModelList`, `modelToCollection` / `modelToCollectionList`, `modelToResponse` / `modelToResponseList`).
- **FR-004**: System MUST eliminate all multi-line inline transformation blocks inside mappers by extracting dedicated, single-purpose private helper functions.
- **FR-005**: System MUST decompose the oversized pathway mapper into cohesive, single-responsibility mappers covering distinct domain concepts (raw pathways/execution results, grouped pathways, and pathway graphs).
- **FR-006**: System MUST remove injected mapper dependencies from all inbound controllers and outbound persistence adapters, invoking pure mapping operations directly.
- **FR-007**: System MUST preserve 100% behavioral equivalence of all data transformations and maintain full compliance with existing architectural and automated test gates.

### Key Entities

- **Pure Data Mapper**: A stateless, non-instantiable transformation component that deterministically converts between API DTOs, domain models, and persistence records without side effects or external dependencies.
- **Cohesive Mapping Domains**: Distinct transformation scopes separating inference configuration, raw biological pathways, grouped pathways, and consolidated pathway graphs.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of mapper components are stateless, non-instantiable utilities with 0 dependency-injection lifecycle annotations.
- **SC-002**: 100% of mapper methods are null-safe pure operations following standardized naming conventions, with 0 multi-line inline transformation blocks.
- **SC-003**: 0 inbound controllers or outbound persistence adapters hold injected mapper fields.
- **SC-004**: 100% of mapper, controller, repository adapter, and architectural compliance tests pass with zero behavioral regressions.

## Assumptions

- Standardized method names (`requestToModel`, `collectionToModel`, `modelToCollection`, `modelToResponse`, and `*List` variants) apply across both `InferenceMapper` and the split pathway mappers; existing callers and tests will be updated accordingly.
- Splitting `PathwayMapper` into `PathwayMapper`, `GroupedPathwayMapper`, and `PathwayGraphMapper` (all in the mapper package) cleanly separates raw pathways/execution results, grouped pathways, and pathway graphs.
- Returning `null` for `null` single inputs and `List.of()` for `null` list inputs preserves safe null-handling without changing valid payload outputs.
