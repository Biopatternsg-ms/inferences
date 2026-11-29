# GetClosingObjectsUseCase

## 1. Business Problem and Purpose

`GetClosingObjectsUseCase` retrieves the previously saved target closing objects configured for a pipeline, keeping closing-object read queries decoupled from `SaveClosingObjectsUseCase`.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetClosingObjects`
  - `execute(String pipelineId)` → `List<String>`
- **Outbound Port**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
- **Application Services**: None

## 3. Execution Flow

1. Return `Collections.emptyList()` if `pipelineId` is null or blank.
2. Query `InferenceRepository.findByPipelineId(pipelineId)`.
3. Map `Inference::getClosingObjects` and return `Collections.emptyList()` if absent.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GetClosingObjectsUseCase
    participant InfRepo as InferenceRepository

    Controller->>UC: execute(pipelineId)
    UC->>InfRepo: findByPipelineId(pipelineId)
    InfRepo-->>UC: Optional<Inference>
    UC-->>Controller: List<String> closingObjects
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Null/Blank `pipelineId` or Missing `Inference`**: Returns an empty list safely without querying or throwing.
- **Read-Only**: Pure query with no side effects.
