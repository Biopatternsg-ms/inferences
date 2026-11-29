# FindRolesUseCase

## 1. Business Problem and Purpose

`FindRolesUseCase` evaluates biological roles (e.g., `PROTEIN`, `TRANSCRIPTION_FACTOR`, `LIGAND`) for pipeline entities using MeSH ontology lookups (`ontologies` service) according to the pipeline's configured `restrictionLevel` (`VERY_RESTRICTED`, `RESTRICTED`, `UNRESTRICTED` / `NO_RESTRICTED`, or deferred levels). It persists the discovered `roles` map in `Inference` and updates the `FIND_ROLES` step in `config-and-control`.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.FindRoles`
  - `execute(String pipelineId, List<String> alignedObjects, String userId)` → `void`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
  - `com.biopatternsg.domain.port.out.repositories.PubmedIntegrationRepository`
  - `com.biopatternsg.domain.port.out.repositories.OntologiesRepository`
  - `com.biopatternsg.domain.port.out.repositories.ConfigAndControlRepository`
- **Application Services**: None

## 3. Execution Flow

1. Load `Inference` by `pipelineId` via `InferenceRepository.findByPipelineId(pipelineId)`.
2. If not found, update `FIND_ROLES` to `FAILED` in `ConfigAndControlRepository` and return.
3. For `VERY_RESTRICTED` or `RESTRICTED` when `alignedObjects` is empty/null, fetch aligned objects from `PubmedIntegrationRepository.getAlignedObjects(pipelineId)`.
4. Branch by `restrictionLevel`:
   - `VERY_RESTRICTED`: evaluate only distinct aligned symbols via `OntologiesRepository.searchMeshId` and `checkAllTypes`.
   - `RESTRICTED`: expand aligned objects with co-occurring entities from `PubmedIntegrationRepository.getEventsByTerm` and evaluate all distinct symbols.
   - `UNRESTRICTED` / `NO_RESTRICTED`: fetch all events via `PubmedIntegrationRepository.getEventsByPipeline(pipelineId)` and evaluate all unique subjects/objects.
   - Other levels: defer evaluation and report `COMPLETED` with deferral status.
5. Save updated `roles` on `Inference` and notify `ConfigAndControlRepository.updateStep(PipelineStepUpdate("FIND_ROLES", "COMPLETED", ...))`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as FindRolesUseCase
    participant InfRepo as InferenceRepository
    participant Pubmed as PubmedIntegrationRepository
    participant Onto as OntologiesRepository
    participant Config as ConfigAndControlRepository

    Controller->>UC: execute(pipelineId, alignedObjects, userId)
    UC->>InfRepo: findByPipelineId(pipelineId)
    InfRepo-->>UC: Inference
    UC->>Pubmed: getAlignedObjects / getEventsByTerm / getEventsByPipeline
    UC->>Onto: searchMeshId(synonyms) & checkAllTypes(meshId)
    UC->>InfRepo: save(inference with roles)
    UC->>Config: updateStep(PipelineStepUpdate("FIND_ROLES", "COMPLETED"))
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Missing Inference**: Marks `FIND_ROLES` as `FAILED` with an error metric and returns cleanly.
- **Unexpected Runtime Errors**: Catches `Throwable`, logs sanitized error context, and attempts to mark `FIND_ROLES` as `FAILED` in `config-and-control`.
- **Caching**: Uses a local per-execution MeSH type cache (`localMeshCache`) to avoid redundant `checkAllTypes` HTTP calls for shared MeSH IDs.
