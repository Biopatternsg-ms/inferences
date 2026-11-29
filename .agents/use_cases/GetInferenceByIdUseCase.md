# GetInferenceByIdUseCase

## 1. Business Problem and Purpose

`GetInferenceByIdUseCase` retrieves a persisted `Inference` configuration by its MongoDB document identifier.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetInferenceById`
  - `execute(String id)` → `Optional<Inference>`
- **Outbound Port**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
- **Application Services**: None

## 3. Execution Flow

1. Log sanitized `id`.
2. Query `InferenceRepository.findById(id)` and return `Optional<Inference>`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GetInferenceByIdUseCase
    participant InfRepo as InferenceRepository

    Controller->>UC: execute(id)
    UC->>InfRepo: findById(id)
    InfRepo-->>UC: Optional<Inference>
    UC-->>Controller: Optional<Inference>
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Not Found / Invalid ID**: Returns `Optional.empty()` so the REST controller responds with `404 Not Found`.
- **Read-Only**: Pure query with no side effects.
