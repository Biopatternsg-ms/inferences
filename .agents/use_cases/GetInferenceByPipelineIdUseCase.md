# GetInferenceByPipelineIdUseCase

## 1. Business Problem and Purpose

`GetInferenceByPipelineIdUseCase` retrieves the persisted `Inference` configuration associated with a specific `pipelineId`.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetInferenceByPipelineId`
  - `execute(String pipelineId)` → `Optional<Inference>`
- **Outbound Port**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
- **Application Services**: None

## 3. Execution Flow

1. Log sanitized `pipelineId`.
2. Query `InferenceRepository.findByPipelineId(pipelineId)` and return `Optional<Inference>`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GetInferenceByPipelineIdUseCase
    participant InfRepo as InferenceRepository

    Controller->>UC: execute(pipelineId)
    UC->>InfRepo: findByPipelineId(pipelineId)
    InfRepo-->>UC: Optional<Inference>
    UC-->>Controller: Optional<Inference>
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Not Found**: Returns `Optional.empty()` so the REST controller responds with `404 Not Found`.
- **Read-Only**: Pure query with no side effects.
