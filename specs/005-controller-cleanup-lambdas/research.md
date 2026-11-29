# Research: Controller Cleanup, Async Error Fix, and Lambda Simplification

**Feature**: `005-controller-cleanup-lambdas` | **Date**: 2026-11-29

## Findings & Design Decisions

### 1. Async Dispatch & Error Boundary (`findRoles`, `updateBiologicalObjects`, `saveClosingObjects`)
- **Decision**: Extract a single private helper `runAsyncSafely(String operation, String pipelineId, Runnable task)` in `InferenceController` that calls `CompletableFuture.runAsync(() -> executeSafely(operation, pipelineId, task), executor).whenComplete((res, ex) -> logUnhandledAsyncError(operation, pipelineId, ex))` (with concise single-expression lambdas delegating to private helpers).
- **Rationale**: Fixes the bug in `findRoles` where `findRoles.execute(...)` sat outside an empty `try {} catch (Throwable t) {}` block, eliminates 6 multi-line lambdas (`runAsync` + `whenComplete` across all 3 async endpoints), and guarantees uniform `LogSanitizer.sanitize(...)` error logging.
- **Alternatives Considered**: Keeping separate `try/catch` blocks inside each endpoint. Rejected because it duplicates boilerplate and reintroduces multi-line lambdas.

### 2. `BiologicalObject` -> `BiologicalObjectDTO` Mapping
- **Decision**: Create `com.biopatternsg.infrastructure.mapper.BiologicalObjectMapper` as a `public final` utility class with private constructor and `public static BiologicalObjectDTO modelToResponse(BiologicalObject domain)` (returning `null` on `null` input), and use `domainList.stream().map(BiologicalObjectMapper::modelToResponse).toList()` in `InferenceController.getBiologicalObjects`.
- **Rationale**: Matches the existing mapper package convention (`InferenceMapper`, `PathwayMapper`, `GroupedPathwayMapper`, `PathwayGraphMapper`), enforces Constitution Principle II (pure static null-safe mappers), and removes the inline multi-line DTO constructor lambda.
- **Alternatives Considered**: Adding the method to `InferenceMapper`. Rejected to keep each domain aggregate mapped by its own focused mapper class.

### 3. Domain Emptiness Evaluation on `GroupedPathwaysPage`
- **Decision**: Add `public boolean isEmpty()` on `GroupedPathwaysPage` checking `totalRawPathways == 0 && totalGroups == 0 && (availableLengths == null || availableLengths.isEmpty()) && (groups == null || groups.isEmpty())`, and replace the inline `hasNoDataAtAll` block in `InferenceController.getGroupedPathways` with `if (pageModel == null || pageModel.isEmpty())`.
- **Rationale**: Encapsulates domain emptiness semantics within the domain model and keeps the controller thin.
- **Alternatives Considered**: Keeping `hasNoDataAtAll` as a private helper in the controller. Rejected because emptiness of a domain page is a domain invariant, not a REST concern.

### 4. Inference Error Response & Effective User Helpers
- **Decision**: Extract `resolveEffectiveUser(PathwayInferenceRequestDTO request, String headerUser)` and `buildInferenceErrorResponse(Response.Status status, String pipelineId, String message)` in `InferenceController`.
- **Rationale**: Eliminates duplicated `PathwayInferenceResponseDTO.builder()...` error-building blocks across validation, `IllegalArgumentException` (404), and `Throwable` (500) branches while preserving exact HTTP statuses and response bodies.
- **Alternatives Considered**: Leaving the inline builders in `runPathwayInference`. Rejected as noisy and repetitive.

### 5. Legacy 6-Parameter `getGroupedPathways` Overload
- **Decision**: Remove the unannotated 6-parameter `getGroupedPathways(String, String, String, String, int, int)` overload from `InferenceController`.
- **Rationale**: It has no JAX-RS annotations and zero callers in main or test code.
- **Alternatives Considered**: Deprecating it. Rejected because no external or test caller depends on it.
