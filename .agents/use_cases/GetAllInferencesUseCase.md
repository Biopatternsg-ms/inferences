# GetAllInferencesUseCase

## 1. Business Problem and Purpose

`GetAllInferencesUseCase` retrieves all persisted `Inference` configurations stored in MongoDB for administrative inspection and listing.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetAllInferences`
  - `execute()` → `List<Inference>`
- **Outbound Port**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
- **Application Services**: None

## 3. Execution Flow

1. Log listing request.
2. Delegate to `InferenceRepository.findAllInferences()` and return `List<Inference>`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GetAllInferencesUseCase
    participant InfRepo as InferenceRepository

    Controller->>UC: execute()
    UC->>InfRepo: findAllInferences()
    InfRepo-->>UC: List<Inference>
    UC-->>Controller: List<Inference>
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Empty Collection**: Returns an empty list without error.
- **Read-Only**: Pure query with no side effects.
