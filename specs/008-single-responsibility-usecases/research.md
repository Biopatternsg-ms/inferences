# Research: Single-Responsibility Inference and Closing-Objects Use Cases

**Feature**: `008-single-responsibility-usecases` | **Date**: 2026-11-29

## Findings & Design Decisions

### 1. Splitting `InferenceUseCase` / `ManageInferenceUseCase`
- **Decision**: Replace `InferenceUseCase` and `ManageInferenceUseCase` with four dedicated inbound ports (`CreateInference`, `GetInferenceByPipelineId`, `GetInferenceById`, `GetAllInferences`) and concrete implementations (`CreateInferenceUseCase`, `GetInferenceByPipelineIdUseCase`, `GetInferenceByIdUseCase`, `GetAllInferencesUseCase`), each exposing `execute(...)`.
- **Rationale**: Eliminates the 4-method mixed read/write port, keeps `CreateInferenceUseCase` focused solely on inference persistence + `CONFIGURE_INFERENCES` notification, and keeps read queries decoupled from `ConfigAndControlRepository`.
- **Alternatives Considered**: Delegating from `InferenceUseCase` to internal helpers. Rejected because `.agents/architecture-rules.md` §2.1 requires 1 Use Case = 1 business interaction with `execute(...)`.

### 2. Splitting `SaveClosingObjects` / `SaveClosingObjectsUseCase`
- **Decision**: Remove `getClosingObjects(String pipelineId)` from `SaveClosingObjects` / `SaveClosingObjectsUseCase` and extract `GetClosingObjects` / `GetClosingObjectsUseCase` (`List<String> execute(String pipelineId)`).
- **Rationale**: Separates closing-object retrieval (read-only `InferenceRepository` query) from the write/orchestration command (`SaveClosingObjectsUseCase`).
- **Alternatives Considered**: Keeping `getClosingObjects` on `SaveClosingObjects`. Rejected as it violates single-entry-point responsibility.

### 3. Maintaining Documentation Governance Parity (`REQ-07`)
- **Decision**: Remove `.agents/use_cases/ManageInferenceUseCase.md`, add `.agents/use_cases/{CreateInferenceUseCase,GetInferenceByPipelineIdUseCase,GetInferenceByIdUseCase,GetAllInferencesUseCase,GetClosingObjectsUseCase}.md`, update `SaveClosingObjectsUseCase.md`, update `.agents/use_cases/README.md`, and update Section 5 of `.agents/architecture.md`.
- **Rationale**: `DocumentationGovernanceTest` enforces 1:1 parity in CI; updating docs in the same feature prevents CI failure.
