# Data Model: `knowledge-base-service` Integration Rename

**Feature**: `010-knowledge-base-service-rename` | **Date**: 2026-12-30

> **Schema Stability Guarantee (`FR-010`)**: This feature introduces **zero schema changes** to domain models, infrastructure DTOs, or MongoDB collections. All entities below are documented for contract clarity and verification that `pubmedIds` and payload structures remain unchanged.

## Domain Models (Unchanged)

### `KbEvent` (`domain.model.KbEvent`)
Represents a biological interaction event retrieved from `knowledge-base-service`.

| Field | Type | Description | Validation / Notes |
|-------|------|-------------|--------------------|
| `id` | `String` | Event identifier | Nullable for synthetic/legacy events |
| `pipelineId` | `String` | Owning pipeline identifier | Scoped per pipeline |
| `first` | `String` | Source biological object name | Non-blank in valid events |
| `relation` | `String` | Interaction type (e.g., `association`, `positive_correlation`, `bind`) | Used by Prolog/assembler |
| `second` | `String` | Target biological object name | Non-blank in valid events |
| `pubmedIds` | `List<String>` | Supporting NCBI PubMed article IDs | **MUST remain unchanged** (scientific provenance) |

### `KbObject` (`domain.model.KbObject`)
Represents a curated biological object retrieved from `knowledge-base-service`.

| Field | Type | Description | Validation / Notes |
|-------|------|-------------|--------------------|
| `pipelineId` | `String` | Owning pipeline identifier | Passed from request context |
| `name` | `String` | Canonical biological object name | Non-null |
| `synonyms` | `List<String>` | Known aliases | Defaults to empty list if null |
| `biotypes` | `List<String>` | Biological classifications | Defaults to empty list if null |
| `meshRoles` | `List<String>` | MeSH-inferred roles | Defaults to empty list if null |
| `confirmedRoles` | `List<String>` | User-confirmed roles | Defaults to empty list if null |

## Infrastructure DTOs (Unchanged)

| DTO (`infrastructure.dtos`) | Direction | Fields |
|-----------------------------|-----------|--------|
| `KbConfigDTO` | Response | `id`, `pipelineId`, `restrictionLevel` |
| `AlignedResultDTO` | Response | `pipelineId`, `aligned` (`List<String>`) |
| `KbEventsByRestrictionRequestDTO` | Request | `restrictionLevel`, `alignedObjects` (`List<String>`) |
| `KbEventDTO` | Response | `id`, `pipelineId`, `first`, `relation`, `second`, `pubmedIds` |
| `KbObjectDTO` | Response | `name`, `synonyms`, `biotypes`, `meshRoles`, `confirmedRoles` |

## Outbound Port Boundary (Renamed)

| Previous Symbol | New Symbol | Package | Operations |
|-----------------|------------|---------|------------|
| `PubmedIntegrationRepository` | `KnowledgeBaseServiceRepository` | `com.biopatternsg.domain.port.out.repositories` | `getEventsByPipeline(String pipelineId)`, `getAllKbObjects(String pipelineId)` |
| `PubmedIntegrationRepositoryAdapter` | `KnowledgeBaseServiceRepositoryAdapter` | `com.biopatternsg.infrastructure.adapters.out` | Implements `KnowledgeBaseServiceRepository` via `KnowledgeBaseServiceHttpClient` |
| `PubmedIntegrationHttpClient` | `KnowledgeBaseServiceHttpClient` | `com.biopatternsg.infrastructure.clients` | MicroProfile REST Client (`configKey = "knowledge-base-service-api"`) |
