# ManageInferenceUseCase

## 1. Business Problem and Purpose

`ManageInferenceUseCase` manages the lifecycle of pathway inference configurations per pipeline. It creates or updates the inference configuration (`restrictionLevel`, `summarizeKb`, `maxDepth`, and role filters for start, intermediate, and end entities), persists it in MongoDB, notifies the `config-and-control` service that `CONFIGURE_INFERENCES` is `COMPLETED`, and exposes read queries by inference ID, pipeline ID, or full listing.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.InferenceUseCase`
  - `createOrUpdateInference(Inference inference, String userId)` → `Inference`
  - `getInferenceById(String id)` → `Optional<Inference>`
  - `getInferenceByPipelineId(String pipelineId)` → `Optional<Inference>`
  - `getAllInferences()` → `List<Inference>`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
  - `com.biopatternsg.domain.port.out.repositories.ConfigAndControlRepository`
- **Application Services**: None

## 3. Execution Flow

1. On `createOrUpdateInference`, normalize `summarizeKb` (default `true`), `maxDepth` (default `5`), and all six role filter lists (default empty lists).
2. Persist the `Inference` aggregate via `InferenceRepository.save(inference)`.
3. Build step metrics (`Restriction Level`, `Summarize KB`, `Max Depth`, and the six role lists) and call `ConfigAndControlRepository.updateStep(new PipelineStepUpdate(pipelineId, "CONFIGURE_INFERENCES", "COMPLETED", userId, metrics))`.
4. Return the saved `Inference`.
5. Query methods delegate directly to `InferenceRepository.findById`, `findByPipelineId`, and `findAll`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as ManageInferenceUseCase
    participant InfRepo as InferenceRepository
    participant ConfigRepo as ConfigAndControlRepository

    Controller->>UC: createOrUpdateInference(inference, userId)
    UC->>InfRepo: save(inference)
    InfRepo-->>UC: saved Inference
    UC->>ConfigRepo: updateStep(PipelineStepUpdate("CONFIGURE_INFERENCES", "COMPLETED"))
    UC-->>Controller: saved Inference
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Idempotency**: Saving an inference configuration for an existing `pipelineId` updates the existing record and re-emits `CONFIGURE_INFERENCES` `COMPLETED` metrics.
- **Defaults**: Missing `summarizeKb` defaults to `true`; missing or non-positive `maxDepth` defaults to `5`; null role lists default to empty lists.
- **Sanitization**: Logged `pipelineId`, `restrictionLevel`, and role lists are sanitized with `LogSanitizer.sanitize(...)`.
