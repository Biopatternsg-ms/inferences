# GetPathwaysUseCase

## 1. Business Problem and Purpose

`GetPathwaysUseCase` retrieves paginated and filtered raw biological pathways for a pipeline (`startObject`, `endObject`, `containsObject`, `page`, `size`), enriches each pathway object's role using the pipeline's current `Inference` configuration, and provides total raw pathway counts.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetPathways`
  - `getPathways(PathwayFilterQuery query)` → `List<BiologicalPathway>`
  - `countPathways(String pipelineId)` → `long`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.PathwayRepository`
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
- **Application Services / Helpers**:
  - `com.biopatternsg.application.services.PathwayRoleEnricher`

## 3. Execution Flow

1. On `getPathways`, return `List.of()` if `query` or `query.pipelineId()` is null/blank.
2. Fetch matching `BiologicalPathway` records via `PathwayRepository.findByPipelineId(query)`.
3. Resolve the configured role map from `InferenceRepository` and enrich pathway object roles via `PathwayRoleEnricher.enrichPathwayObjectsRoles(...)`.
4. On `countPathways`, return `0L` if `pipelineId` is null/blank; otherwise delegate to `PathwayRepository.countByPipelineId(pipelineId)`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GetPathwaysUseCase
    participant PwRepo as PathwayRepository
    participant InfRepo as InferenceRepository

    Controller->>UC: getPathways(PathwayFilterQuery)
    UC->>PwRepo: findByPipelineId(query)
    PwRepo-->>UC: List<BiologicalPathway>
    UC->>InfRepo: findByPipelineId(pipelineId)
    UC-->>Controller: enriched List<BiologicalPathway>
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Null/Blank `pipelineId`**: Returns an empty list (`getPathways`) or `0L` (`countPathways`) without querying persistence.
- **Unconfigured Repository**: Throws `IllegalStateException` if `PathwayRepository` is null.
