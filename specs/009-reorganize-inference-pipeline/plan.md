# Implementation Plan: Reorganización del Pipeline de Inferencias y Desacoplamiento de la Base de Conocimiento

**Branch**: `009-reorganize-inference-pipeline` | **Date**: 2026-12-13 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/009-reorganize-inference-pipeline/spec.md`

## Summary

Desacoplar el microservicio `inferences` de la curación de la Base de Conocimiento y del servicio `ontologies` (ADR-001), enfocándolo exclusivamente en la configuración de parámetros de inferencia y el razonamiento/consulta de pathways. Técnicamente se eliminan `restrictionLevel` y `roles` del modelo `Inference` (y sus DTOs/colección/mappers), se retiran los 4 casos de uso y endpoints de gestión de roles migrados a `pubmed-integration` junto con toda la integración a `ontologies`, se incorpora lectura de `meshRoles` y `confirmedRoles` en `KbObject` (con resolución `confirmedRoles` → `meshRoles`), y se actualizan `CreateInferenceUseCase`, `RunPipelineInferenceUseCase`, `GetClosingObjectsUseCase` y `PathwayRoleEnricher` (y las consultas de pathways/grafos) para consumir `kb_objects` y `kb_events` en modo solo-lectura sin filtrado por `restrictionLevel`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus 3.x (RESTEasy Reactive / Jakarta REST, Bean Validation, MicroProfile REST Client, SmallRye OpenAPI), Lombok, SLF4J  
**Storage**: MongoDB vía Quarkus Panache (`inferences`, `pathways`, `grouped_pathways`, `pathway_graphs`; lectura fallback de `kb_objects` y `kb_events`)  
**Testing**: JUnit 5, Mockito, ArchUnit (`ArchitectureLayerTest`), gobernanza documental (`DocumentationGovernanceTest`), Maven Surefire (`mvn test`)  
**Target Platform**: Linux server / contenedor JVM  
**Project Type**: Microservicio backend (web-service, Arquitectura Hexagonal)  
**Performance Goals**: Mantener límites acotados de ejecución Prolog (`inference.max-pathways`, `inference.execution-timeout-seconds`, `prolog.concurrency.limit=4`) sin degradación por lecturas redundantes de KB  
**Constraints**: Arquitectura Hexagonal estricta (ArchUnit), máximo 3 parámetros por método en UseCases/Services/Adapters, mappers estáticos puros, sanitización de logs (CWE-117), paridad documental 1:1 en `.agents/use_cases/*.md`, cero dependencias con `ontologies`  
**Scale/Scope**: Servicio `inferences` completo (~12 casos de uso vigentes tras retirar 4, 1 controlador REST, 2 clientes REST outbound: `config-and-control` y `pubmed-integration`)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio / Gate | Evaluación Pre-Diseño | Evaluación Post-Diseño | Notas |
|---|---|---|---|
| **I. Hexagonal Architecture & Strict Layer Isolation** | PASS | PASS | `KbObject.resolveActiveRoles()` reside en `domain` puro; `KnowledgeBaseRepository` (puerto outbound) abstrae la lectura de `kb_objects` y `kb_events`; se eliminan puertos/adaptadores de `ontologies` y 4 puertos inbound migrados. |
| **II. Clean Java 21 & Static Pure Mappers** | PASS | PASS | `KbObject` y `KbObjectDTO` siguen siendo `record`; `InferenceMapper` y `PathwayMapper` siguen siendo mappers estáticos puros; todos los métodos modificados respetan <= 3 parámetros; `BiologicalObjectMapper` se elimina por ser código muerto. |
| **III. Security & Safe Observability** | PASS | PASS | Todos los logs nuevos/modificados sanitizan entradas vía `LogSanitizer.sanitize(...)`; se mantienen timeouts explícitos en clientes REST restantes (`config-and-control`, `pubmed-integration`) y se elimina la configuración de `ontologies-api`. |
| **IV. Isolated & Bounded Concurrency** | PASS | PASS | `RunPipelineInferenceUseCase` y `SwiPrologCliExecutorAdapter` conservan semáforos, timeouts y limpieza de temporales; se retira la ejecución asíncrona obsoleta de `findRoles` en `InferenceController`. |
| **V. Automated Verification Gates & Doc Sync** | PASS | PASS | Se planifica actualizar pruebas unitarias, eliminar `.agents/use_cases/*.md` de los 4 casos de uso retirados, sincronizar `.agents/use_cases/README.md` y `.agents/architecture.md`, y ejecutar `mvn clean compile` + `mvn test` (ArchUnit + `DocumentationGovernanceTest`). |

**Gate Result**: PASS (0 violaciones).

## Project Structure

### Documentation (this feature)

```text
specs/009-reorganize-inference-pipeline/
├── plan.md              # Este archivo (/speckit-plan)
├── research.md          # Decisiones técnicas Phase 0
├── data-model.md        # Esquemas de dominio, MongoDB y DTOs Phase 1
├── quickstart.md        # Guía de validación y pruebas Phase 1
├── contracts/
│   └── inferences-api.md # Contratos REST inbound y outbound Phase 1
└── tasks.md             # Generado por /speckit-tasks (siguiente fase)
```

### Source Code (repository root)

```text
src/main/java/com/biopatternsg/
├── domain/
│   ├── model/
│   │   ├── Inference.java                                  [MODIFY: quitar restrictionLevel y roles]
│   │   ├── KbObject.java                                   [MODIFY: agregar meshRoles, confirmedRoles, resolveActiveRoles()]
│   │   ├── BiologicalObject.java                           [DELETE]
│   │   └── RoleEvaluationSummary.java                      [DELETE]
│   └── port/
│       ├── in/
│       │   ├── FindRoles.java                              [DELETE]
│       │   ├── GetBiologicalObjects.java                   [DELETE]
│       │   ├── UpdateBiologicalObjects.java                [DELETE]
│       │   └── ResetBiologicalObjectsRoles.java            [DELETE]
│       └── out/repositories/
│           ├── KnowledgeBaseRepository.java                [MODIFY: agregar findObjectsByPipelineId, quitar findEventsByPipelineIdAndRestriction]
│           ├── PubmedIntegrationRepository.java            [MODIFY: solo lectura getEventsByPipeline y getAllKbObjects]
│           └── OntologiesRepository.java                   [DELETE]
├── application/
│   ├── services/
│   │   └── PathwayRoleEnricher.java                        [MODIFY: resolver roles desde KnowledgeBaseRepository usando resolveActiveRoles()]
│   └── usecase/
│       ├── CreateInferenceUseCase.java                     [MODIFY: quitar restrictionLevel, validar maxDepth 1..20, 8 métricas]
│       ├── GetClosingObjectsUseCase.java                   [MODIFY: filtrar closingObjects contra kb_objects con roles activos]
│       ├── RunPipelineInferenceUseCase.java                [MODIFY: leer kb_objects con resolveActiveRoles() y eventos sin restrictionLevel]
│       ├── GetPathwaysUseCase.java                         [MODIFY: enriquecer roles vía KnowledgeBaseRepository]
│       ├── GetGroupedPathwaysUseCase.java                  [MODIFY: enriquecer roles vía KnowledgeBaseRepository]
│       ├── GetPathwayGraphUseCase.java                     [MODIFY: enriquecer roles vía KnowledgeBaseRepository]
│       ├── FindRolesUseCase.java                           [DELETE]
│       ├── GetBiologicalObjectsUseCase.java                [DELETE]
│       ├── UpdateBiologicalObjectsUseCase.java             [DELETE]
│       └── ResetBiologicalObjectsRolesUseCase.java         [DELETE]
└── infrastructure/
    ├── adapters/
    │   ├── in/restcontrollers/
    │   │   └── InferenceController.java                    [MODIFY: retirar 4 endpoints migrados e inyecciones asociadas]
    │   └── out/
    │       ├── InferenceRepositoryAdapter.java             [MODIFY: quitar restrictionLevel y roles]
    │       ├── KnowledgeBaseRepositoryAdapter.java         [MODIFY: implementar findObjectsByPipelineId, quitar findEventsByPipelineIdAndRestriction]
    │       ├── PubmedIntegrationRepositoryAdapter.java     [MODIFY: mapear meshRoles/confirmedRoles, quitar métodos de escritura/obsoletos]
    │       └── OntologiesRepositoryAdapter.java            [DELETE]
    ├── clients/
    │   ├── PubmedIntegrationHttpClient.java                [MODIFY: solo lectura kb-events y kb-objects]
    │   └── OntologiesHttpClient.java                       [DELETE]
    ├── dtos/
    │   ├── InferenceRequestDTO.java                        [MODIFY: quitar restrictionLevel, agregar @Min(1) @Max(20) a maxDepth]
    │   ├── InferenceResponseDTO.java                       [MODIFY: quitar restrictionLevel y roles]
    │   ├── KbObjectDTO.java                                [MODIFY: agregar meshRoles y confirmedRoles]
    │   ├── BiologicalObjectDTO.java                        [DELETE]
    │   ├── FindRolesRequestDTO.java                        [DELETE]
    │   ├── UpdateBiologicalObjectsRequestDTO.java          [DELETE]
    │   ├── CheckAllMeshTypesRequest.java                   [DELETE]
    │   ├── CheckAllMeshTypesResponse.java                  [DELETE]
    │   ├── SearchMeshIdRequest.java                        [DELETE]
    │   ├── MeshIdResponse.java                             [DELETE]
    │   ├── AlignedResultResponseDTO.java                   [DELETE]
    │   └── KbEventsByRestrictionRequestDTO.java            [DELETE]
    ├── mapper/
    │   ├── InferenceMapper.java                            [MODIFY: quitar restrictionLevel y roles]
    │   ├── PathwayMapper.java                              [MODIFY: mapear meshRoles y confirmedRoles en kbObjectCollectionToModel]
    │   └── BiologicalObjectMapper.java                     [DELETE]
    └── mongo/
        ├── InferenceCollection.java                        [MODIFY: quitar restrictionLevel y roles]
        └── KbObjectCollection.java                         [MODIFY: reemplazar roles por meshRoles y confirmedRoles]

src/main/resources/
└── application.properties                                  [MODIFY: eliminar propiedades ontologies-api/*]

.agents/
├── architecture.md                                         [MODIFY: sincronizar endpoints, puertos y dependencias sin ontologies]
└── use_cases/
    ├── README.md                                           [MODIFY: actualizar índice de casos de uso]
    ├── CreateInferenceUseCase.md                           [MODIFY: reflejar esquema sin restrictionLevel y validación maxDepth]
    ├── GetClosingObjectsUseCase.md                         [MODIFY: reflejar filtrado por kb_objects y roles activos]
    ├── RunPipelineInferenceUseCase.md                      [MODIFY: reflejar consumo de confirmedRoles/meshRoles sin restrictionLevel]
    ├── FindRolesUseCase.md                                 [DELETE]
    ├── GetBiologicalObjectsUseCase.md                      [DELETE]
    ├── UpdateBiologicalObjectsUseCase.md                   [DELETE]
    └── ResetBiologicalObjectsRolesUseCase.md               [DELETE]

src/test/java/
└── [Actualizar pruebas unitarias afectadas y eliminar pruebas de casos de uso/mappers retirados]
```

**Structure Decision**: Se mantiene la estructura hexagonal monolítica del microservicio `inferences` bajo `src/main/java/com/biopatternsg/{domain,application,infrastructure}`, aplicando únicamente limpieza de responsabilidades y alineación con ADR-001 sin introducir módulos ni capas adicionales.

## Complexity Tracking

No aplica — todas las compuertas de la Constitución se cumplen sin violaciones ni excepciones.
