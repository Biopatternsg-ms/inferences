# ResetBiologicalObjectsRolesUseCase

## 1. Business Problem and Purpose

`ResetBiologicalObjectsRolesUseCase` reverts manual role edits made by users for a pipeline: it clears manual modifications in `kb_objects` (`pubmed-integration`), re-evaluates default MeSH roles via `FindRoles`, and resets the `UPDATE_BIOLOGICAL_OBJECTS` step back to `PENDING` in `config-and-control`.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.ResetBiologicalObjectsRoles`
  - `execute(String pipelineId, String userId)` → `void`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.PubmedIntegrationRepository`
  - `com.biopatternsg.domain.port.out.repositories.ConfigAndControlRepository`
- **Collaborating Inbound Port**:
  - `com.biopatternsg.domain.port.in.FindRoles`

## 3. Execution Flow

1. Validate `pipelineId` is non-null and non-blank (throws `IllegalArgumentException` otherwise).
2. Reset `kb_objects` roles via `PubmedIntegrationRepository.resetKbObjectRoles(pipelineId)`.
3. Resolve `effectiveUserId` (fallback `"system"`) and invoke `FindRoles.execute(pipelineId, null, effectiveUserId)`.
4. Update `UPDATE_BIOLOGICAL_OBJECTS` to `PENDING` via `ConfigAndControlRepository.updateStep(PipelineStepUpdate(...))`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as ResetBiologicalObjectsRolesUseCase
    participant Pubmed as PubmedIntegrationRepository
    participant FindRoles as FindRoles
    participant Config as ConfigAndControlRepository

    Controller->>UC: execute(pipelineId, userId)
    UC->>Pubmed: resetKbObjectRoles(pipelineId)
    UC->>FindRoles: execute(pipelineId, null, effectiveUserId)
    UC->>Config: updateStep(PipelineStepUpdate("UPDATE_BIOLOGICAL_OBJECTS", "PENDING"))
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Validation Failure**: Null or blank `pipelineId` throws `IllegalArgumentException`.
- **Fallback User**: Null or blank `userId` defaults to `"system"`.
- **Idempotency**: Repeated resets cleanly restore default MeSH roles and `PENDING` status.
