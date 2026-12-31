# Implementation Plan: Update Inference Service Integration for `knowledge-base-service` Rename

**Branch**: `010-knowledge-base-service-rename` | **Date**: 2026-12-30 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/010-knowledge-base-service-rename/spec.md` (derived from `REQ-INF-RENAME-01`, coordinated with `REQ-KBS-RENAME-01`).

## Summary

Update the `inferences` microservice to integrate with the renamed upstream **`knowledge-base-service`** (formerly `pubmed-integration`). This coordinated cross-service rename updates the MicroProfile REST Client configuration key (`pubmed-integration-api` → `knowledge-base-service-api`), environment variable (`PUBMED_INTEGRATION_URL` → `KNOWLEDGE_BASE_SERVICE_URL`, default `http://knowledge-base-service:8080`), all four REST endpoint paths (`/pubmed/...` → `/knowledge-base/...`), the outbound HTTP client (`PubmedIntegrationHttpClient` → `KnowledgeBaseServiceHttpClient`), the outbound domain port (`PubmedIntegrationRepository` → `KnowledgeBaseServiceRepository`), its adapter (`PubmedIntegrationRepositoryAdapter` → `KnowledgeBaseServiceRepositoryAdapter`), references/logs in `KnowledgeBaseRepositoryAdapter`, unit/controller tests, and active service documentation (`.agents/architecture.md`, `docs/PLAN_TAREAS_FASE2_PRODUCCION.md`), while preserving all scientific publication identifiers (`pubmedIds`), Prolog inference logic, and MongoDB schemas unchanged.

## Technical Context

**Language/Version**: Java 21 (OpenJDK 21; Maven build with Lombok 1.18.34)
**Primary Dependencies**: Quarkus 3.24.2, MicroProfile REST Client (`@RegisterRestClient`, `@RestClient`), Jakarta REST (`@Path`, `@GET`, `@POST`), Quarkus Panache MongoDB, SLF4J/Lombok (`@Slf4j`)
**Storage**: MongoDB (existing collections `inferences`, `pathways`, `grouped_pathways`, `pathway_graphs`, local fallback `kb_events`/`kb_objects` — schemas unchanged)
**Testing**: JUnit 5, Mockito, Quarkus Test / REST Assured (`InferenceControllerTest`), ArchUnit (`ArchitectureLayerTest`), Documentation Governance (`DocumentationGovernanceTest`)
**Target Platform**: Linux container (Docker / Kubernetes) within the BioPatternsG microservices network
**Project Type**: Backend web service (Quarkus microservice, Hexagonal Architecture)
**Performance Goals**: Preserve existing latency characteristics and upstream call count (no additional HTTP round-trips introduced)
**Constraints**: Preserve explicit MicroProfile REST Client timeouts (`connect-timeout=5000`, `read-timeout=30000`); prevent CWE-117 log injection via `LogSanitizer.sanitize(...)`; zero legacy `pubmed-integration` service references in `src/main`, `src/test`, and active docs; preserve `pubmedIds` domain/DTO attributes unchanged
**Scale/Scope**: Focused cross-cutting rename affecting 9 files in `services/inferences` (4 production Java files, 1 properties file, 2 test files, 2 documentation files)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Constitution Principle | Pre-Research Gate | Post-Design Gate | Notes |
|------------------------|-------------------|------------------|-------|
| **I. Hexagonal Architecture & Strict Layer Isolation** | PASS | PASS | `KnowledgeBaseServiceRepository` stays in `domain.port.out.repositories` (pure Java, framework-free); `KnowledgeBaseServiceRepositoryAdapter` stays in `infrastructure.adapters.out` implementing the port; `KnowledgeBaseServiceHttpClient` stays in `infrastructure.clients`. |
| **II. Clean Java 21 & Static Pure Mappers** | PASS | PASS | Constructor injection (`private final`), Java `record` DTOs/models unchanged, <=3 parameters per method, static helper methods (`toKbEvent`, `toKbObject`) preserved. |
| **III. Security & Safe Observability** | PASS | PASS | All updated log statements continue sanitizing `pipelineId`, `restrictionLevel`, and exception messages via `LogSanitizer.sanitize(...)`. Connect (5 s) and read (30 s) timeouts explicitly preserved on `knowledge-base-service-api`. |
| **IV. Isolated & Bounded Concurrency** | PASS | PASS | No changes to `ManagedExecutor`, `swipl` subprocess isolation, or concurrency semaphores. |
| **V. Automated Verification Gates** | PASS | PASS | Plan mandates `mvn clean compile`, `mvn test` (including `ArchitectureLayerTest` and `DocumentationGovernanceTest`), and zero-legacy reference scan. |
| **Naming Conventions & Documentation Sync** | PASS | PASS | `*Adapter` suffix preserved (`KnowledgeBaseServiceRepositoryAdapter`), `*HttpClient` suffix preserved (`KnowledgeBaseServiceHttpClient`), `.agents/architecture.md` updated in sync. |

**Gate Result**: ALL GATES PASSED — no violations to justify.

## Project Structure

### Documentation (this feature)

```text
specs/010-knowledge-base-service-rename/
├── plan.md                                  # This file (/speckit-plan command output)
├── research.md                              # Phase 0 output (/speckit-plan command)
├── data-model.md                            # Phase 1 output (/speckit-plan command)
├── quickstart.md                            # Phase 1 output (/speckit-plan command)
├── contracts/
│   └── knowledge-base-service-api.md        # Phase 1 output (/speckit-plan command)
├── checklists/
│   └── requirements.md                      # Spec quality checklist (/speckit-specify output)
└── tasks.md                                 # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root: `services/inferences/`)

```text
src/
├── main/
│   ├── java/com/biopatternsg/
│   │   ├── domain/
│   │   │   └── port/out/repositories/
│   │   │       └── KnowledgeBaseServiceRepository.java          # Renamed from PubmedIntegrationRepository.java
│   │   └── infrastructure/
│   │       ├── clients/
│   │       │   └── KnowledgeBaseServiceHttpClient.java          # Renamed from PubmedIntegrationHttpClient.java
│   │       ├── adapters/out/
│   │       │   ├── KnowledgeBaseServiceRepositoryAdapter.java   # Renamed from PubmedIntegrationRepositoryAdapter.java
│   │       │   └── KnowledgeBaseRepositoryAdapter.java          # Updated field & logs to knowledge-base-service
│   │       └── dtos/
│   │           ├── KbConfigDTO.java                             # Unchanged
│   │           ├── AlignedResultDTO.java                        # Unchanged
│   │           ├── KbEventsByRestrictionRequestDTO.java         # Unchanged
│   │           ├── KbEventDTO.java                              # Unchanged (pubmedIds preserved)
│   │           └── KbObjectDTO.java                             # Unchanged
│   └── resources/
│       └── application.properties                               # Updated configKey, URL env var, timeouts
└── test/
    └── java/com/biopatternsg/
        └── infrastructure/
            └── adapters/
                ├── out/
                │   └── KnowledgeBaseServiceRepositoryAdapterTest.java  # Renamed from PubmedIntegrationRepositoryAdapterTest.java
                └── in/restcontrollers/
                    └── InferenceControllerTest.java                    # Updated @InjectMock field & import

.agents/
└── architecture.md                                              # Updated service name, configKey, port/adapter/client names

docs/
└── PLAN_TAREAS_FASE2_PRODUCCION.md                              # Updated references from pubmed-integration to knowledge-base-service
```

**Structure Decision**: Single Quarkus microservice following BioPatternsG Hexagonal Architecture (`domain` / `application` / `infrastructure`). All changes are strictly in-place renames and updates within the existing package hierarchy; no new modules, packages, or architectural layers are introduced.

## Complexity Tracking

> No Constitution Check violations exist. Table intentionally left empty.
