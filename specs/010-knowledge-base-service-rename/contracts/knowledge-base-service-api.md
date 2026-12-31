# Outbound Interface Contract: `knowledge-base-service` API

**Feature**: `010-knowledge-base-service-rename` | **Date**: 2026-12-30
**Client**: `KnowledgeBaseServiceHttpClient` (`@RegisterRestClient(configKey = "knowledge-base-service-api")`)

## Connection & Configuration Contract

| Property | Value | Description |
|----------|-------|-------------|
| `knowledge-base-service-api/mp-rest/url` | `${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}` | Base URL of upstream `knowledge-base-service` |
| `quarkus.rest-client.knowledge-base-service-api.connect-timeout` | `5000` | Connection timeout in milliseconds (5 s) |
| `quarkus.rest-client.knowledge-base-service-api.read-timeout` | `30000` | Read timeout in milliseconds (30 s) |

**Media Types**: `Produces: application/json`, `Consumes: application/json`.

---

## Endpoints

### 1. Get Knowledge Base Configuration
- **Method & Path**: `GET /knowledge-base/kb-config/{pipelineId}` *(previously `/pubmed/kb-config/{pipelineId}`)*
- **Path Parameters**: `pipelineId` (`String`, required)
- **Response (`200 OK`)**: `KbConfigDTO` (`{ "id": "...", "pipelineId": "...", "restrictionLevel": "..." }`)
- **Error Handling**: `404` logged at `DEBUG` referencing `knowledge-base-service`, returns empty event list; other HTTP/runtime errors logged at `WARN` with sanitized inputs, returns empty list.

### 2. Get Aligned Results
- **Method & Path**: `GET /knowledge-base/aligned-results/{pipelineId}` *(previously `/pubmed/aligned-results/{pipelineId}`)*
- **Path Parameters**: `pipelineId` (`String`, required)
- **Invocation Condition**: Called only when `restrictionLevel` is neither null/blank nor `UNRESTRICTED` / `NO_RESTRICTED`.
- **Response (`200 OK`)**: `AlignedResultDTO` (`{ "pipelineId": "...", "aligned": ["..."] }`)

### 3. Get Restricted Knowledge Base Events
- **Method & Path**: `POST /knowledge-base/kb-events/{pipelineId}/by-restriction` *(previously `/pubmed/kb-events/{pipelineId}/by-restriction`)*
- **Path Parameters**: `pipelineId` (`String`, required)
- **Request Body**: `KbEventsByRestrictionRequestDTO` (`{ "restrictionLevel": "...", "alignedObjects": ["..."] }`)
- **Response (`200 OK`)**: `List<KbEventDTO>` (includes unchanged `pubmedIds` field)

### 4. Get Biological Objects
- **Method & Path**: `GET /knowledge-base/biological-objects/{pipelineId}` *(previously `/pubmed/biological-objects/{pipelineId}`)*
- **Path Parameters**: `pipelineId` (`String`, required)
- **Response (`200 OK`)**: `List<KbObjectDTO>` (`name`, `synonyms`, `biotypes`, `meshRoles`, `confirmedRoles`)
- **Error Handling**: `404` logged at `DEBUG` referencing `knowledge-base-service`, returns empty list; other errors logged at `WARN` with sanitized inputs, returns empty list.
