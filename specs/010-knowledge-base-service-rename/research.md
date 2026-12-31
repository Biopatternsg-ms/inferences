# Research & Technical Decisions: `knowledge-base-service` Rename

**Feature**: `010-knowledge-base-service-rename` | **Date**: 2026-12-30

## Decision 1: Coordinated Cutover Without Dual-Endpoint Fallback

- **Decision**: Replace `pubmed-integration-api`, `PUBMED_INTEGRATION_URL`, and `/pubmed/*` paths directly with `knowledge-base-service-api`, `KNOWLEDGE_BASE_SERVICE_URL`, and `/knowledge-base/*` paths with no legacy fallback.
- **Rationale**: `REQ-INF-RENAME-01` is explicitly a coordinated cross-service rename deployed simultaneously with `REQ-KBS-RENAME-01` (`knowledge-base-service`). Maintaining dual REST clients or fallback URLs would introduce dead configuration, violate the zero-legacy-reference acceptance criterion (`FR-009` / `SC-002`), and complicate operational debugging.
- **Alternatives considered**:
  - Dual-property fallback (`${KNOWLEDGE_BASE_SERVICE_URL:${PUBMED_INTEGRATION_URL:http://knowledge-base-service:8080}}`): Rejected because `PUBMED_INTEGRATION_URL` must not remain in `src/main` per `FR-009`.
  - Feature-flagged client routing: Rejected as unnecessary complexity for a synchronized ecosystem deployment.

## Decision 2: Outbound Port & Adapter Naming (`KnowledgeBaseServiceRepository` / `KnowledgeBaseServiceRepositoryAdapter`)

- **Decision**: Rename:
  - `PubmedIntegrationHttpClient` → `KnowledgeBaseServiceHttpClient` (`infrastructure.clients`)
  - `PubmedIntegrationRepository` → `KnowledgeBaseServiceRepository` (`domain.port.out.repositories`)
  - `PubmedIntegrationRepositoryAdapter` → `KnowledgeBaseServiceRepositoryAdapter` (`infrastructure.adapters.out`)
- **Rationale**: Distinguishes the remote HTTP integration port (`KnowledgeBaseServiceRepository`) cleanly from the composite facade port (`KnowledgeBaseRepository`, implemented by `KnowledgeBaseRepositoryAdapter`, which orchestrates remote `KnowledgeBaseServiceRepository` calls with local MongoDB fallback). Preserves all ArchUnit naming rules (`*Adapter` in `infrastructure.adapters.out`, ports in `domain.port.out.repositories`).
- **Alternatives considered**:
  - Merging `KnowledgeBaseServiceRepositoryAdapter` directly into `KnowledgeBaseRepositoryAdapter`: Rejected because it would collapse the clean separation between remote HTTP error handling/DTO mapping and composite remote+Mongo fallback, and would require restructuring existing unit tests outside the rename scope.

## Decision 3: MicroProfile REST Client Configuration Key & Timeouts

- **Decision**: Update `src/main/resources/application.properties` lines 45–47 to:
  ```properties
  knowledge-base-service-api/mp-rest/url=${KNOWLEDGE_BASE_SERVICE_URL:http://knowledge-base-service:8080}
  quarkus.rest-client.knowledge-base-service-api.connect-timeout=5000
  quarkus.rest-client.knowledge-base-service-api.read-timeout=30000
  ```
  and annotate `KnowledgeBaseServiceHttpClient` with `@RegisterRestClient(configKey = "knowledge-base-service-api")`.
- **Rationale**: Matches Quarkus MicroProfile REST Client conventions used across `services/inferences` (identical pattern to `config-and-control-api`) and preserves the exact 5 s connect / 30 s read timeouts required by `FR-002` and Constitution Principle III.
- **Alternatives considered**:
  - Using `quarkus.rest-client."knowledge-base-service-api".url` instead of `mp-rest/url`: Rejected to stay consistent with `config-and-control-api/mp-rest/url` in the same file and with `REQ-INF-RENAME-01`.

## Decision 4: Strict Preservation of Scientific `pubmedIds` Domain Semantics

- **Decision**: Do not rename `pubmedIds`, `eventPubmedMap`, `findPubmedMapByPipelineId`, or any PubMed bibliographic fields across domain models, DTOs, mappers, or MongoDB documents.
- **Rationale**: "PubMed" in those fields refers to NCBI PubMed literature publication IDs (scientific evidence provenance), not the retired microservice name. Renaming them would break MongoDB backwards compatibility and downstream UI/API consumers.
- **Alternatives considered**: None — explicitly required by `FR-010` and `SC-004`.

## Decision 5: Active Documentation Scope vs. Historical Specs

- **Decision**: Update `.agents/architecture.md` and `docs/PLAN_TAREAS_FASE2_PRODUCCION.md` to reference `knowledge-base-service` (and verify no `.agents/use_cases/*.md` files contain `pubmed-integration`). Leave prior `specs/001-*`..`specs/009-*` directories untouched as historical archives.
- **Rationale**: Keeps live service documentation and `DocumentationGovernanceTest` accurate while preserving historical audit trail of earlier specs.
- **Alternatives considered**: Rewriting historical `specs/` files: Rejected to avoid altering past specification history.
