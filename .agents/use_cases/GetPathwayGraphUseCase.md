# GetPathwayGraphUseCase

## 1. Business Problem and Purpose

`GetPathwayGraphUseCase` retrieves the consolidated biological pathway graph (`PathwayGraph`) for a pipeline and enriches its graph node roles using the pipeline's latest `Inference` configuration.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetPathwayGraph`
  - `getPathwayGraph(String pipelineId)` → `Optional<PathwayGraph>`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.PathwayRepository`
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
- **Application Services / Helpers**:
  - `com.biopatternsg.application.services.PathwayRoleEnricher`

## 3. Execution Flow

1. Return `Optional.empty()` if `pipelineId` is null or blank.
2. Query `PathwayRepository.findGraphByPipelineId(pipelineId)`.
3. If present, enrich graph node roles via `PathwayRoleEnricher.enrichGraphNodesRoles(graph, roleMap)`.
4. Return `Optional<PathwayGraph>`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GetPathwayGraphUseCase
    participant PwRepo as PathwayRepository
    participant InfRepo as InferenceRepository

    Controller->>UC: getPathwayGraph(pipelineId)
    UC->>PwRepo: findGraphByPipelineId(pipelineId)
    opt Graph present
        UC->>InfRepo: findByPipelineId(pipelineId)
    end
    UC-->>Controller: Optional<PathwayGraph>
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Null/Blank `pipelineId` or Missing Graph**: Returns `Optional.empty()` cleanly so the controller returns `404 Not Found`.
- **Unconfigured Repository**: Throws `IllegalStateException` if `PathwayRepository` is null.
