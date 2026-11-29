# DeletePathwaysUseCase

## 1. Business Problem and Purpose

`DeletePathwaysUseCase` removes all persisted raw pathways, grouped pathways, and consolidated pathway graphs associated with a given `pipelineId`, supporting pipeline cleanup and re-inference resets.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.DeletePathways`
  - `deletePathways(String pipelineId)` → `long`
- **Outbound Port**:
  - `com.biopatternsg.domain.port.out.repositories.PathwayRepository`
- **Application Services**: None

## 3. Execution Flow

1. Return `0L` if `pipelineId` is null or blank.
2. Verify `PathwayRepository` is configured (`IllegalStateException` if null).
3. Delegate to `PathwayRepository.deleteByPipelineId(pipelineId)` and return the deleted pathway count.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as DeletePathwaysUseCase
    participant PwRepo as PathwayRepository

    Controller->>UC: deletePathways(pipelineId)
    UC->>PwRepo: deleteByPipelineId(pipelineId)
    PwRepo-->>UC: long deletedCount
    UC-->>Controller: long deletedCount
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Null/Blank `pipelineId`**: Returns `0L` safely without touching MongoDB.
- **Idempotency**: Deleting an already-empty pipeline returns `0L` without error.
