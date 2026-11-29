# SetGroupedPathwayFavoriteUseCase

## 1. Business Problem and Purpose

`SetGroupedPathwayFavoriteUseCase` toggles the `favorite` boolean flag for a specific grouped pathway identified by `pipelineId` and `groupId`, allowing researchers to bookmark key biological pathway patterns.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.SetGroupedPathwayFavorite`
  - `setGroupedPathwayFavorite(String pipelineId, String groupId, boolean favorite)` → `boolean`
- **Outbound Port**:
  - `com.biopatternsg.domain.port.out.repositories.PathwayRepository`
- **Application Services**: None

## 3. Execution Flow

1. Return `false` if `pipelineId` or `groupId` is null or blank.
2. Verify `PathwayRepository` is configured (`IllegalStateException` if null).
3. Delegate to `PathwayRepository.updateGroupedPathwayFavorite(pipelineId, groupId, favorite)` and return whether a document was matched/updated.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as SetGroupedPathwayFavoriteUseCase
    participant PwRepo as PathwayRepository

    Controller->>UC: setGroupedPathwayFavorite(pipelineId, groupId, favorite)
    UC->>PwRepo: updateGroupedPathwayFavorite(pipelineId, groupId, favorite)
    PwRepo-->>UC: boolean updated
    UC-->>Controller: boolean updated
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Null/Blank Identifiers**: Returns `false` without querying MongoDB.
- **Idempotency**: Setting the same `favorite` value repeatedly is idempotent.
- **Non-existent Group**: Returns `false` so the controller responds with `404 Not Found`.
