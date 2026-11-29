# GetBiologicalObjectsUseCase

## 1. Business Problem and Purpose

`GetBiologicalObjectsUseCase` retrieves the unified list of biological objects for a pipeline by combining MeSH-evaluated roles stored in `Inference` with synonyms and biotypes stored in `kb_objects` (`pubmed-integration`). When roles are missing on an existing inference configuration, it self-heals by invoking `FindRoles` automatically.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetBiologicalObjects`
  - `execute(String pipelineId)` → `List<BiologicalObject>`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
  - `com.biopatternsg.domain.port.out.repositories.PubmedIntegrationRepository`
- **Collaborating Inbound Port**:
  - `com.biopatternsg.domain.port.in.FindRoles` (self-healing trigger when `roles` is empty)

## 3. Execution Flow

1. Return `Collections.emptyList()` if `pipelineId` is null or blank.
2. Load `Inference` via `InferenceRepository.findByPipelineId(pipelineId)`; return empty list if absent.
3. If `inference.getRoles()` is empty and `restrictionLevel` is set, invoke `findRoles.execute(pipelineId, null, "system")` to self-heal and reload `Inference`.
4. Fetch `KbObject` entries from `PubmedIntegrationRepository.getAllKbObjects(pipelineId)` and index them by uppercase symbol and synonym.
5. Merge MeSH roles with `kb_objects` synonyms and biotypes into `List<BiologicalObject>` (falling back to `kb_objects` if `meshRolesMap` remains empty).

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GetBiologicalObjectsUseCase
    participant InfRepo as InferenceRepository
    participant FindRoles as FindRoles
    participant Pubmed as PubmedIntegrationRepository

    Controller->>UC: execute(pipelineId)
    UC->>InfRepo: findByPipelineId(pipelineId)
    alt roles empty and restrictionLevel present
        UC->>FindRoles: execute(pipelineId, null, "system")
        UC->>InfRepo: findByPipelineId(pipelineId)
    end
    UC->>Pubmed: getAllKbObjects(pipelineId)
    UC-->>Controller: List<BiologicalObject>
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Blank `pipelineId` or Missing `Inference`**: Returns an empty list gracefully without throwing.
- **Self-Healing Failure**: If `FindRoles` throws during auto-evaluation, logs a warning with sanitized `pipelineId` and continues with available `kb_objects`.
