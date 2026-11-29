# UpdateBiologicalObjectsUseCase

## 1. Business Problem and Purpose

`UpdateBiologicalObjectsUseCase` persists user-curated biological object role assignments to both `kb_objects` (in `pubmed-integration`) and the `Inference` document, and updates the `UPDATE_BIOLOGICAL_OBJECTS` step in `config-and-control`.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.UpdateBiologicalObjects`
  - `execute(String pipelineId, Map<String, List<String>> roles, String userId)` → `void`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.PubmedIntegrationRepository`
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
  - `com.biopatternsg.domain.port.out.repositories.ConfigAndControlRepository`
- **Application Services**: None

## 3. Execution Flow

1. Validate `pipelineId` is non-null/non-blank and `roles` is non-null (throws `IllegalArgumentException` otherwise).
2. Update `kb_objects` roles via `PubmedIntegrationRepository.updateKbObjectRoles(pipelineId, roles)`.
3. If an `Inference` document exists for `pipelineId`, update its `roles` map and save via `InferenceRepository.save(inference)`.
4. Compute metrics (`totalBiologicalObjects`, `objectsWithRoles`, `totalRolesAssigned`) and notify `ConfigAndControlRepository.updateStep(PipelineStepUpdate("UPDATE_BIOLOGICAL_OBJECTS", "COMPLETED", ...))`.
5. On `Throwable`, attempt to mark `UPDATE_BIOLOGICAL_OBJECTS` as `FAILED` in `config-and-control`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as UpdateBiologicalObjectsUseCase
    participant Pubmed as PubmedIntegrationRepository
    participant InfRepo as InferenceRepository
    participant Config as ConfigAndControlRepository

    Controller->>UC: execute(pipelineId, roles, userId)
    UC->>Pubmed: updateKbObjectRoles(pipelineId, roles)
    UC->>InfRepo: findByPipelineId(pipelineId)
    UC->>InfRepo: save(inference)
    UC->>Config: updateStep(PipelineStepUpdate("UPDATE_BIOLOGICAL_OBJECTS", "COMPLETED"))
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Invalid Input**: Null/blank `pipelineId` or null `roles` throws `IllegalArgumentException` before contacting outbound ports.
- **Failure Reporting**: Any runtime error attempts a `FAILED` step update while guarding against secondary `config-and-control` errors.
