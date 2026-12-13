# GetClosingObjectsUseCase

## 1. Business Problem and Purpose

`GetClosingObjectsUseCase` retrieves the previously saved target closing objects configured for a pipeline, keeping closing-object read queries decoupled from `SaveClosingObjectsUseCase`.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetClosingObjects`
  - `execute(String pipelineId)` → `List<String>`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
  - `com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository`
- **Application Services**: None

## 3. Execution Flow

1. Return `Collections.emptyList()` if `pipelineId` is null or blank.
2. Query `InferenceRepository.findByPipelineId(pipelineId)` to obtain saved `closingObjects`.
3. Query `KnowledgeBaseRepository.findObjectsByPipelineId(pipelineId)` in read-only mode and filter saved `closingObjects` to keep only those present in `kb_objects` with non-empty active roles (`confirmedRoles`, fallback `meshRoles`).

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
