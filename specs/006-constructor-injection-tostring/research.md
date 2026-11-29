# Research: Immutable Constructor Injection and Explicit String Representations

**Feature**: `006-constructor-injection-tostring` | **Date**: 2026-11-29

## Findings & Design Decisions

### 1. Outbound Adapter Constructor Injection Audit
- **Decision**: Verify all 8 adapters in `infrastructure.adapters.out` (`ConfigAndControlRepositoryAdapter`, `OntologiesRepositoryAdapter`, `PubmedIntegrationRepositoryAdapter`, `SwiPrologCliExecutorAdapter`, `PrologExecutionAdapter`, `PathwayRepositoryAdapter`, `InferenceRepositoryAdapter`, `KnowledgeBaseRepositoryAdapter`), confirm zero field-injected dependencies, and ensure `@Inject` is present on `SwiPrologCliExecutorAdapter`'s CDI constructor.
- **Rationale**: Code inspection showed `ConfigAndControlRepositoryAdapter`, `OntologiesRepositoryAdapter`, `PubmedIntegrationRepositoryAdapter`, and `PrologExecutionAdapter` already migrated to `private final` constructor injection in earlier refactors, and `InferPathwaysUseCase` was removed in feature `003`. Adding explicit `@Inject` on `SwiPrologCliExecutorAdapter` aligns it uniformly with the other adapters.
- **Alternatives Considered**: Leaving `SwiPrologCliExecutorAdapter` without `@Inject`. Adding `@Inject` makes CDI constructor intent explicit while keeping direct `new SwiPrologCliExecutorAdapter(...)` in unit tests unchanged.

### 2. Explicit `toString()` via Lombok `@ToString`
- **Decision**: Add Lombok `@ToString` to `domain.model.Inference` and the 8 non-record DTO classes (`FindRolesRequestDTO`, `InferenceRequestDTO`, `InferenceResponseDTO`, `PathwayGraphEdgeDTO`, `PathwayGraphNodeDTO`, `PathwayGraphResponseDTO`, `PathwayInferenceRequestDTO`, `PathwayInferenceResponseDTO`).
- **Rationale**: Preserves existing `@Getter`/`@Setter`/`@Builder`/`@NoArgsConstructor`/`@AllArgsConstructor` annotations, Jackson JSON serialization, and MongoDB/Panache compatibility without breaking any callers.
- **Alternatives Considered**: Converting all 8 DTOs to Java `record`s. Rejected as higher-churn because existing callers and tests use Lombok builders and getters (`getPipelineId()`, `builder()`, etc.) on several of these DTOs.

### 3. Sensitive Field Audit
- **Decision**: Verified none of the 9 target classes contain passwords, tokens, API keys, or secrets; no `@ToString.Exclude` needed at this time.
- **Rationale**: All fields represent biological identifiers, pathway graph metrics, or pipeline configuration parameters.
