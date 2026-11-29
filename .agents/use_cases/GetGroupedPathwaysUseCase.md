# GetGroupedPathwaysUseCase

## 1. Business Problem and Purpose

`GetGroupedPathwaysUseCase` retrieves paginated, filtered grouped biological pathways (`GroupedPathwaysPage`) for a pipeline, including available filter facets (`availableLengths`, `availableStartObjects`, `availableEndObjects`), total group and raw counts, and role-enriched group objects.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.GetGroupedPathways`
  - `getGroupedPathways(GroupedPathwaysQuery query)` → `GroupedPathwaysPage`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.PathwayRepository`
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
- **Application Services / Helpers**:
  - `com.biopatternsg.application.services.PathwayRoleEnricher`

## 3. Execution Flow

1. If `query` or `query.pipelineId()` is null/blank, return an empty `GroupedPathwaysPage` with zero counts and empty facet lists.
2. Query `PathwayRepository` for `countGroupedByPipelineId(query)`, `findGroupedByPipelineId(query)`, distinct lengths, start objects, end objects, and `countByPipelineId(pipelineId)`.
3. Enrich each grouped pathway's object roles via `PathwayRoleEnricher.enrichGroupedPathwayObjectsRoles(...)`.
4. Assemble and return the populated `GroupedPathwaysPage`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as GetGroupedPathwaysUseCase
    participant PwRepo as PathwayRepository
    participant InfRepo as InferenceRepository

    Controller->>UC: getGroupedPathways(GroupedPathwaysQuery)
    UC->>PwRepo: countGroupedByPipelineId & findGroupedByPipelineId & facet queries
    UC->>InfRepo: findByPipelineId(pipelineId)
    UC-->>Controller: GroupedPathwaysPage
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Null/Blank `pipelineId`**: Returns an empty `GroupedPathwaysPage` (`isEmpty() == true`) cleanly.
- **Negative `page`**: Clamped to `0` (`Math.max(query.page(), 0)`).
- **Unconfigured Repository**: Throws `IllegalStateException` if `PathwayRepository` is null.
