# Feature Specification: English Use Case Documentation and Governance Parity

**Feature Branch**: `007-usecase-docs-governance`

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/07-use-case-documentation-and-governance"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Complete English Use Case Documentation (Priority: P1)

As an engineer or architect onboarding to the inference service, every concrete application use case must have a dedicated English technical document explaining its business purpose, input/output contracts, step-by-step execution flow, sequence diagram, and edge-case/failure handling. Currently, the use-case documentation folder is empty, leaving no authoritative per-use-case behavioral reference.

**Why this priority**: Accurate use-case documentation prevents misunderstandings of pipeline orchestration, role discovery, pathway inference, and query flows.

**Independent Test**: Inspect every concrete use case in the application use-case package and confirm a matching English markdown document exists with all required sections and a valid sequence diagram.

**Acceptance Scenarios**:

1. **Given** the current set of concrete application use cases, **When** documentation is generated, **Then** each use case has a dedicated English document covering purpose, contracts, execution flow, sequence diagram, and edge cases/validation failures.
2. **Given** any use case document, **When** reviewed against the actual use case behavior, **Then** its documented contracts, error handling, and flow steps accurately reflect the current implementation.

---

### User Story 2 - Central Index and Architecture Cross-References (Priority: P1)

As a maintainer navigating the repository documentation, a central use-case index and the main architecture guide must link directly to every use-case document so all behaviors are discoverable from a single entry point and stay synchronized with the architecture overview.

**Why this priority**: Individual documents without an updated index and architecture cross-reference are hard to discover and prone to drift.

**Independent Test**: Open the use-case index and the architecture guide's use-case section and verify every documented use case has a valid relative link.

**Acceptance Scenarios**:

1. **Given** the set of generated use-case documents, **When** the central use-case index is created, **Then** it lists and links to 100% of the use-case documents in English.
2. **Given** the architecture guide, **When** its use-case documentation section is updated, **Then** it links to every use-case document cleanly.

---

### User Story 3 - Automated Documentation Governance Verification (Priority: P2)

As a team maintaining architectural discipline in CI, an automated governance check must continuously verify parity between implemented use cases and their documentation: ensuring every use case is documented, every document is referenced in both the use-case index and the architecture guide, and no orphaned documentation files remain for removed use cases.

**Why this priority**: Automated governance prevents documentation rot whenever future use cases are added, renamed, or removed.

**Independent Test**: Run the documentation governance test suite and confirm it passes on the synchronized codebase and fails if a use case lacks documentation, lacks an index/architecture reference, or has an orphaned document.

**Acceptance Scenarios**:

1. **Given** 100% parity between concrete use cases, use-case documents, the use-case index, and the architecture guide, **When** the automated governance check executes, **Then** all governance checks pass.
2. **Given** a missing use-case document, an unreferenced document, or an orphaned document without a matching use case, **When** the governance check executes, **Then** it fails with a clear diagnostic message identifying the discrepancy.

---

### Edge Cases

- What happens when a legacy use case was removed in an earlier refactoring (such as `InferPathwaysUseCase` replaced by decomposed use cases in feature `003`)? No orphaned documentation may exist for removed use cases; only current concrete `*UseCase` implementations are documented.
- What happens when a use case delegates to application services or multiple outbound ports? Both its inbound/outbound ports and any collaborating application services must be accurately reflected in its contracts and sequence diagram.
- What happens when the automated governance check runs from different working directories (e.g., repository root vs. module root)? Path resolution must reliably locate the `.agents/` documentation directory.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Every concrete `*UseCase` implementation in the application use-case package MUST have a corresponding English markdown document under `.agents/use_cases/<UseCaseName>.md`.
- **FR-002**: Each use-case document MUST include: business problem and purpose, input/output contracts (inbound port, outbound ports, application services), step-by-step execution flow, a sequence diagram, and edge cases/validation failure scenarios.
- **FR-003**: `.agents/use_cases/README.md` MUST exist in English and index/link every use-case document.
- **FR-004**: Section 5 of `.agents/architecture.md` MUST be updated with links to every `.agents/use_cases/<UseCaseName>.md`.
- **FR-005**: An automated governance test MUST verify in CI that: (a) every concrete `*UseCase` has a matching `.agents/use_cases/<UseCaseName>.md`, (b) every documented use case is referenced in both `.agents/use_cases/README.md` and `.agents/architecture.md`, and (c) zero orphaned `.agents/use_cases/*.md` files exist without a corresponding `*UseCase`.
- **FR-006**: Existing architectural layer tests and the new documentation governance test MUST pass together.

### Key Entities

- **Use Case Documentation**: English behavioral specification per concrete application use case, including contracts, flow, sequence diagram, and failure scenarios.
- **Documentation Governance Check**: Automated verification rule enforcing bidirectional parity between code (`*UseCase`) and documentation (`.agents/use_cases/*.md`, `README.md`, `architecture.md`).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of concrete application use cases have a matching English document (0 undocumented use cases).
- **SC-002**: 0 orphaned use-case documents exist without a matching use case.
- **SC-003**: 100% of use-case documents are linked from both the use-case index and the architecture guide.
- **SC-004**: 100% of architectural and documentation governance checks pass in automated verification.

## Assumptions

- Concrete use cases are the `*UseCase` classes currently residing in `src/main/java/com/biopatternsg/application/usecase/` after feature `003` decomposition.
- All documentation under `.agents/use_cases/` and `.agents/architecture.md` is authored in English.
