# CreateInferenceUseCase

## 1. Business Problem and Purpose

`CreateInferenceUseCase` creates or updates the pathway inference configuration for a pipeline, applying default execution settings (`summarizeKb`, `maxDepth`, and role filters), persisting the `Inference` aggregate, and notifying `config-and-control` that `CONFIGURE_INFERENCES` is `COMPLETED`.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.CreateInference`
  - `execute(Inference inference, String userId)` → `Inference`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
  - `com.biopatternsg.domain.port.out.repositories.ConfigAndControlRepository`
- **Application Services**: None

## 3. Execution Flow

1. Normalize `summarizeKb` (default `true`), validate/resolve `maxDepth` (default `10` if null; throws `IllegalArgumentException` if `< 1` or `> 20`), and normalize all six role filter lists (default `LIGAND` for `startFirstRoles`, `PROTEIN` for the remaining five).
2. Save the `Inference` aggregate via `InferenceRepository.save(inference)` (without `restrictionLevel` or `roles`).
3. Emit `CONFIGURE_INFERENCES` `COMPLETED` with 8 inference-only metrics via `ConfigAndControlRepository.updateStep(PipelineStepUpdate)`.
4. Return the persisted `Inference`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as CreateInferenceUseCase
    participant InfRepo as InferenceRepository
    participant ConfigRepo as ConfigAndControlRepository

    Controller->>UC: execute(inference, userId)
    UC->>InfRepo: save(inference)
    InfRepo-->>UC: saved Inference
    UC->>ConfigRepo: updateStep(PipelineStepUpdate("CONFIGURE_INFERENCES", "COMPLETED"))
    UC-->>Controller: saved Inference
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Idempotency**: Re-submitting for an existing `pipelineId` updates the stored configuration and re-emits step completion metrics.
- **Null/Empty Defaults & Validation**: Null `summarizeKb`, null `maxDepth`, and null/empty role lists fall back to standard defaults (`true`, `10`, `LIGAND`/`PROTEIN`). Explicit `maxDepth < 1` or `> 20` is rejected with `IllegalArgumentException`.
- **Sanitization**: Logged pipeline identifiers and role lists pass through `LogSanitizer.sanitize(...)`.
