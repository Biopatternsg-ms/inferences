# Feature Specification: Update Inference Service Integration for `knowledge-base-service` Rename

**Feature Branch**: `010-knowledge-base-service-rename`

**Created**: 2026-12-30

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/rename-pubmed-to-knowledge-base-service (REQ-INF-RENAME-01: Update inferences integration for knowledge-base-service rename, coordinated with REQ-KBS-RENAME-01)"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Seamless Knowledge Base Data Retrieval After Service Rename (Priority: P1)

As a platform operator running pathway inference workflows across the BioPatternsG ecosystem, I need the inference service to communicate with the renamed `knowledge-base-service` at its new service address and resource paths so that pipeline inference continues to retrieve knowledge base configurations, aligned biological results, restricted events, and biological object catalogs without interruption after the coordinated ecosystem cutover.

**Why this priority**: This is the core functional requirement. Without updating the upstream service address, configuration key, and resource paths, every pipeline inference execution will fail to reach the renamed knowledge base service once deployed.

**Independent Test**: Can be fully tested by configuring the inference service against a target `knowledge-base-service` endpoint (either default or overridden via environment configuration) and executing the four knowledge base retrieval operations (configuration, aligned results, restricted events, and biological objects), verifying all requests reach `/knowledge-base/...` paths and preserve existing timeout limits.

**Acceptance Scenarios**:

1. **Given** the inference service is running with default environment configuration, **When** a pipeline inference requests knowledge base data, **Then** the service directs requests to `http://knowledge-base-service:8080` under the `/knowledge-base/` path prefix.
2. **Given** an operator supplies a custom `KNOWLEDGE_BASE_SERVICE_URL` environment setting, **When** a pipeline inference requests knowledge base data, **Then** the service routes requests to the configured custom address instead of the default host.
3. **Given** a pipeline requires knowledge base inputs, **When** the inference service fetches knowledge base configuration, aligned results, restricted knowledge base events, and biological objects for a pipeline, **Then** each request uses the corresponding `/knowledge-base/` resource path (`kb-config`, `aligned-results`, `kb-events/.../by-restriction`, and `biological-objects`).
4. **Given** the upstream `knowledge-base-service` is slow or unresponsive, **When** the inference service attempts to connect or read a response, **Then** the existing connection timeout (5 seconds) and read timeout (30 seconds) protections remain enforced.

---

### User Story 2 - Consistent Terminology Across Integration Boundaries, Logs, and Documentation (Priority: P2)

As a maintainer or operations engineer monitoring and evolving the inference service, I need all internal integration contracts, operational log messages, automated verification suites, and service documentation to refer exclusively to `knowledge-base-service` instead of the retired `pubmed-integration` service name so that troubleshooting, onboarding, and architecture governance remain clear and consistent.

**Why this priority**: Residual references to the retired service name in logs, configuration keys, internal contracts, or documentation create operational confusion during incident response and cause drift between documented architecture and deployed behavior.

**Independent Test**: Can be fully tested by scanning all production artifacts, automated tests, operational logs, and architecture/use-case documentation for legacy service identifiers (`pubmed-integration`, `PUBMED_INTEGRATION_URL`, and retired client/repository names), confirming zero legacy service references remain while automated architectural and documentation checks pass.

**Acceptance Scenarios**:

1. **Given** an operator inspects operational logs during normal execution or upstream errors, **When** the inference service logs activity related to fetching knowledge base data, **Then** all log messages identify the upstream dependency as `knowledge-base-service` rather than `pubmed-integration`.
2. **Given** a maintainer reviews the service's architecture and use-case documentation, **When** checking upstream service dependencies and integration flows, **Then** all service references reflect `knowledge-base-service` and its `/knowledge-base/` paths.
3. **Given** the automated verification and architectural compliance checks are executed, **When** validating naming conventions, integration behavior, and documentation governance, **Then** all checks pass without any failures or references to the retired service name.

---

### User Story 3 - Preservation of Scientific Publication References and Inference Outcomes (Priority: P3)

As a bioinformatics researcher consuming inferred pathways, I need scientific publication references (PubMed publication identifiers) and all inference results to remain completely unchanged after the upstream service rename so that downstream analyses, stored records, and evidence traceability are unaffected.

**Why this priority**: While the upstream microservice is being renamed from `pubmed-integration` to `knowledge-base-service`, "PubMed" remains a valid scientific domain concept for publication identifiers (`pubmedIds`). Accidentally renaming publication metadata or altering inference logic would break downstream consumers and existing data.

**Independent Test**: Can be fully tested by running a pipeline inference with knowledge base data containing publication identifiers and verifying that stored and returned pathways, event-to-publication mappings, and persisted records retain the exact `pubmedIds` fields and structure as before the rename.

**Acceptance Scenarios**:

1. **Given** knowledge base events containing PubMed publication references, **When** the inference service processes and persists inferred pathways, **Then** all scientific publication identifier fields (`pubmedIds` and event-to-publication mappings) remain intact and unchanged.
2. **Given** existing persisted inference records and pathway graphs, **When** the updated inference service reads or writes records, **Then** the stored data structures and inference behavior remain completely compatible with pre-rename behavior.

---

### Edge Cases

- What happens when `KNOWLEDGE_BASE_SERVICE_URL` is not set in the runtime environment? The service MUST fall back cleanly to the default address `http://knowledge-base-service:8080`.
- What happens when an environment still defines only the deprecated `PUBMED_INTEGRATION_URL` variable? Because this is a coordinated cutover, the retired variable is no longer read; operators MUST configure `KNOWLEDGE_BASE_SERVICE_URL` (otherwise the default `http://knowledge-base-service:8080` is used).
- What happens when the upstream `knowledge-base-service` returns an error or times out on one of the four endpoints? The inference service MUST preserve existing error-handling behavior, log the failure referencing `knowledge-base-service` with sanitized identifiers, and enforce configured timeouts.
- What happens if an automated search-and-replace is applied carelessly? Scientific domain identifiers such as `pubmedIds` and event-to-publication mappings MUST NOT be renamed, as they identify PubMed literature articles rather than the retired microservice.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The inference service MUST configure its upstream knowledge base connection using the `knowledge-base-service-api` configuration namespace and read the base service address from `KNOWLEDGE_BASE_SERVICE_URL`, defaulting to `http://knowledge-base-service:8080`.
- **FR-002**: The inference service MUST preserve the existing upstream connection timeout of 5 seconds and read timeout of 30 seconds under the new `knowledge-base-service-api` configuration.
- **FR-003**: The inference service MUST retrieve knowledge base configuration from `/knowledge-base/kb-config/{pipelineId}` instead of `/pubmed/kb-config/{pipelineId}`.
- **FR-004**: The inference service MUST retrieve aligned biological results from `/knowledge-base/aligned-results/{pipelineId}` instead of `/pubmed/aligned-results/{pipelineId}`.
- **FR-005**: The inference service MUST retrieve restricted knowledge base events from `/knowledge-base/kb-events/{pipelineId}/by-restriction` instead of `/pubmed/kb-events/{pipelineId}/by-restriction`.
- **FR-006**: The inference service MUST retrieve biological objects from `/knowledge-base/biological-objects/{pipelineId}` instead of `/pubmed/biological-objects/{pipelineId}`.
- **FR-007**: All internal integration boundaries, adapters, and operational log messages that previously referenced `pubmed-integration` MUST be renamed to reference `knowledge-base-service` while maintaining existing architectural layer boundaries and naming conventions.
- **FR-008**: All active service architecture and use-case documentation referencing `pubmed-integration` MUST be updated to reflect `knowledge-base-service` and its `/knowledge-base/` endpoints.
- **FR-009**: No references to the retired service identifiers (`pubmed-integration`, `PUBMED_INTEGRATION_URL`, `pubmed-integration-api`, or retired client/repository names) MUST remain in active production components or automated verification suites.
- **FR-010**: Scientific publication references (`pubmedIds` and event-to-publication mappings), logical inference rules, and local data persistence schemas MUST remain completely unchanged.

### Key Entities

- **Knowledge Base Service Integration**: Represents the external upstream service boundary (`knowledge-base-service`) providing pipeline-scoped biological knowledge data over four operations: configuration retrieval, aligned results retrieval, restricted events retrieval, and biological object catalog retrieval.
- **Pipeline Knowledge Base Context**: Represents the pipeline-scoped data retrieved from `knowledge-base-service` (configuration settings, aligned objects, restricted events, and biological objects) used as input to pathway inference.
- **Scientific Publication Reference (`pubmedIds`)**: Domain attribute identifying external PubMed scientific articles supporting biological events; distinct from the upstream service name and explicitly preserved unchanged.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of upstream knowledge base requests issued by the inference service (all 4 retrieval operations) target the `knowledge-base-service` host and `/knowledge-base/` resource paths.
- **SC-002**: 0 references to the retired microservice name or configuration identifiers (`pubmed-integration`, `PUBMED_INTEGRATION_URL`, `pubmed-integration-api`) remain in active service components, automated test suites, or current architecture documentation.
- **SC-003**: 100% of automated functional, architectural compliance, and documentation governance verification checks pass with zero failures or errors after the rename.
- **SC-004**: 100% of scientific publication reference fields (`pubmedIds`) and inferred pathway outputs remain identical in structure and content compared to pre-rename execution.

## Assumptions

- **Coordinated Ecosystem Cutover**: This change (`REQ-INF-RENAME-01`) will be deployed simultaneously with `REQ-KBS-RENAME-01` in `knowledge-base-service` and corresponding environment variable updates across deployment manifests; dual-endpoint fallback or backwards compatibility with `/pubmed/...` is not required.
- **Unchanged Payload Contracts**: The request and response payload structures for all four knowledge base operations remain identical after the path rename from `/pubmed/...` to `/knowledge-base/...`.
- **Unchanged Persistence & Inference Engine**: Local data storage schemas and pathway inference algorithms are out of scope and will not be modified.
- **Historical Spec Archives**: Previously completed historical specification folders (prior feature specs) are treated as historical records and do not need retroactive rewriting; active service documentation (architecture and use-case docs) is in scope.
