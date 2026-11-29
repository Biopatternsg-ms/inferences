# Arquitectura del Servicio `inferences`

> **Documento para Agentes de IA y Desarrolladores**  
> **Servicio:** `inferences` (`artifactId: inferences`, `groupId: com.biopatternsg`)  
> **Ecosistema:** BioPatternsG Microservices  
> **Framework:** Quarkus 3.24.2 (Java 21) | MongoDB Panache | SWI-Prolog (`swipl`)  
> **Estilo de Arquitectura:** Arquitectura Hexagonal (Ports & Adapters) / Clean Architecture

---

## 1. Propósito del Servicio

`inferences` es el microservicio encargado de la **configuración de inferencias, evaluación y edición de roles biológicos vía ontologías MeSH, selección de objetos de cierre (*closing objects*) y ejecución concurrente del motor lógico SWI-Prolog para descubrir, agrupar y consolidar rutas biológicas (*pathways*)** dentro del ecosistema **BioPatternsG**. Sus responsabilidades principales incluyen:

1. **Configuración de Inferencias (`CONFIGURE_INFERENCES`):** Persiste y consulta la configuración de inferencia por `pipelineId` (`restrictionLevel`, `summarizeKb`, `maxDepth`, roles de inicio/intermedios/fin) en MongoDB (`inferences`) y notifica a `config-and-control`.
2. **Identificación de Roles Biológicos (`FIND_ROLES`):** Según el nivel de restricción (`VERY_RESTRICTED`, `RESTRICTED`, `UNRESTRICTED`), determina el universo de símbolos biológicos (apoyándose en `pubmed-integration`), consulta `ontologies` (MeSH ID y `check-all-types`), guarda el mapa `roles` en `inferences` y reporta métricas a `config-and-control`.
3. **Consulta, Edición y Reinicio de Objetos Biológicos (`UPDATE_BIOLOGICAL_OBJECTS`):** Unifica los roles MeSH de `inferences` con los biotipos y sinónimos de `kb_objects` (`GET /inferences/biological-objects/{pipelineId}`), permite al usuario actualizar roles (`PUT`, persistiendo en `kb_objects` e `inferences`) o reiniciarlos a su estado inicial (`DELETE`).
4. **Selección de Objetos de Cierre y Disparo de Inferencia (`SELECT_CLOSING_OBJECTS` / `INFER_PATHWAYS`):** Guarda los `closingObjects` objetivo y dispara de forma asíncrona la ejecución de inferencia en RAM con SWI-Prolog (`POST /inferences/closing-objects/{pipelineId}`).
5. **Motor de Inferencia de Rutas con SWI-Prolog:** Genera hechos dinámicos en memoria (`/dev/shm` / archivos temporales aislados) a partir de `kb_events` y `kb_objects`, ejecuta el binario `swipl` con control de concurrencia (semáforo y timeouts) y persiste las rutas crudas (`pathways`), las rutas agrupadas por secuencia de objetos (`grouped_pathways`, con soporte de filtros, paginación y favoritos) y el grafo consolidado ponderado (`pathway_graphs`).

---

## 2. Diagrama Conceptual de Capas (Arquitectura Hexagonal)

```
+---------------------------------------------------------------------------------------------------+
|                                          INFRASTRUCTURE                                           |
|                                                                                                   |
|   [Inbound Adapters & HTTP Filters]                                                               |
|   - REST Controller: InferenceController (@Path("/inferences"))                                   |
|   - PreMatching Filter: InferencesPathFilter (reescribe /api/inferences -> /inferences)           |
|                                                |                                                  |
|                                                v (invoca a través de Ports IN)                    |
|   +--------------------------------------------+----------------------------------------------+   |
|   |                                            |                                              |   |
|   |         +----------------------------------v----------------------------------+           |   |
|   |         |                             APPLICATION                             |           |   |
|   |         |                                                                     |           |   |
|   |         |   [Use Cases (application.usecase)]                                 |           |   |
|   |         |   - ManageInferenceUseCase, FindRolesUseCase,                       |           |   |
|   |         |     GetBiologicalObjectsUseCase, UpdateBiologicalObjectsUseCase,    |           |   |
|   |         |     ResetBiologicalObjectsRolesUseCase, SaveClosingObjectsUseCase,  |           |   |
|   |         |     InferPathwaysUseCase                                            |           |   |
|   |         |     Implementan los puertos de entrada (domain.port.in)             |           |   |
|   |         |                                      |                              |           |   |
|   |         |                                      v (utiliza)                    |           |   |
|   |         |   +----------------------------------v--------------------------+   |           |   |
|   |         |   |                           DOMAIN                            |   |           |   |
|   |         |   |                                                             |   |           |   |
|   |         |   |   - Models: Inference, BiologicalObject, BiologicalPathway, |   |           |   |
|   |         |   |     PathwayEvent, PathwayObject, PathwayGraph, GraphEdge,   |   |           |   |
|   |         |   |     GroupedPathway, GroupedPathwayStep, GroupedPathwaysPage,|   |           |   |
|   |         |   |     DynamicInferenceInput, DynamicExecutionResult,          |   |           |   |
|   |         |   |     KbEvent, KbObject, RoleEvaluationSummary                |   |           |   |
|   |         |   |   - Ports IN (domain.port.in)                               |   |           |   |
|   |         |   |   - Ports OUT (domain.port.out, domain.port.out.repositories|   |           |   |
|   |         |   +----------------------------------^--------------------------+   |           |   |
|   |         |                                      |                              |           |   |
|   |         +--------------------------------------+------------------------------+           |   |
|   |                                                ^                                          |   |
|   |                                                | (implementan Ports OUT)                  |   |
|   +------------------------------------------------+------------------------------------------+   |
|                                                ^                                                  |
|                                                |                                                  |
|   [Outbound Adapters (Persistence, Internal Services & SWI-Prolog Engine)]                        |
|   - MongoDB Panache (infrastructure.mongo.*): InferenceCollection, PathwayCollection,             |
|     GroupedPathwayCollection, PathwayGraphCollection, KbEventCollection, KbObjectCollection       |
|   - Internal Microservices (REST Clients): OntologiesRepositoryAdapter,                           |
|     PubmedIntegrationRepositoryAdapter, ConfigAndControlRepositoryAdapter                         |
|   - Native Engine: SwiPrologCliExecutorAdapter (subprocesos aislados `swipl`)                     |
+---------------------------------------------------------------------------------------------------+
```

---

## 3. Estructura de Paquetes (`com.biopatternsg.*`)

```text
com.biopatternsg/
├── Main.java                                <-- Punto de entrada Quarkus (@QuarkusMain)
├── domain/                                  <-- Capa de Dominio (pura, sin dependencias de frameworks)
│   ├── model/                               <-- Modelos de dominio (Inference, BiologicalObject, BiologicalPathway, PathwayGraph, GroupedPathway*, Dynamic*, KbEvent, KbObject, RoleEvaluationSummary)
│   └── port/
│       ├── in/                              <-- Puertos de Entrada (7 interfaces de Casos de Uso)
│       └── out/
│           ├── PrologInferencePort.java     <-- Puerto de salida hacia el motor SWI-Prolog
│           └── repositories/                <-- Puertos de persistencia y servicios internos (InferenceRepository, PathwayRepository, KnowledgeBaseRepository, OntologiesRepository, PubmedIntegrationRepository, ConfigAndControlRepository)
│
├── application/                             <-- Capa de Aplicación
│   └── usecase/                             <-- Casos de uso concretos (*UseCase.java)
│
└── infrastructure/                          <-- Capa de Infraestructura (Quarkus, MongoDB, HTTP, SWI-Prolog)
    ├── adapters/
    │   ├── in/restcontrollers/              <-- Controladores REST (InferenceController)
    │   └── out/                             <-- Adaptadores de persistencia, REST y Prolog (*Adapter.java)
    ├── clients/                             <-- Clientes MicroProfile REST (ConfigAndControlHttpClient, OntologiesHttpClient, PubmedIntegrationHttpClient)
    ├── dtos/                                <-- DTOs de entrada/salida y clientes REST
    ├── filters/                             <-- Filtros JAX-RS (InferencesPathFilter)
    ├── mapper/                              <-- Mappers entre capas (InferenceMapper, PathwayMapper)
    └── mongo/                               <-- Colecciones y documentos embebidos MongoDB Panache
```

---

## 4. Reglas Arquitectónicas Estrictas (Enforced by ArchUnit)

Cualquier cambio de código **DEBE** respetar las reglas validadas en `src/test/java/archtest/ArchitectureLayerTest.java`:

| Regla | Descripción |
|---|---|
| **Aislamiento de Dominio (`domainLayerIsolationTest`)** | `com.biopatternsg.domain..` **NO** puede depender de `application..` ni de `infrastructure..`. |
| **Aislamiento de Aplicación (`applicationLayerIsolationTest`)** | `com.biopatternsg.application..` **NO** puede depender de `infrastructure..`. |
| **Encapsulamiento de Aplicación (`layerApplicationTest`)** | `com.biopatternsg.application..` solo puede ser accedida por clases de la misma capa Application. |
| **Acceso a Casos de Uso (`layerApplicationUsesCasesTest`)** | Las implementaciones en `application.usecase..` no pueden ser accedidas directamente por ninguna capa; toda interacción ocurre a través de `domain.port.in`. |
| **Nomenclatura UseCase (`useCasesNamingConventionTest`)** | Toda clase en `application.usecase..` debe terminar en `UseCase`. |
| **Nomenclatura Controller (`controllersNamingConventionTest`)** | Toda clase en `infrastructure.adapters.in.restcontrollers..` debe terminar en `Controller`. |
| **Nomenclatura Adapter (`adaptersNamingConventionTest`)** | Toda clase en `infrastructure.adapters.out..` debe terminar en `Adapter`. |

---

## 5. Casos de Uso Principales

Ubicación: `com.biopatternsg.application.usecase.*`

| Caso de Uso | Puerto In (`domain.port.in`) | Endpoints (`InferenceController`) | Documentación |
|---|---|---|---|
| `CreateInferenceUseCase` | `CreateInference` | `POST /inferences` | [CreateInferenceUseCase.md](use_cases/CreateInferenceUseCase.md) |
| `GetInferenceByPipelineIdUseCase` | `GetInferenceByPipelineId` | `GET /inferences/pipeline/{pipelineId}` | [GetInferenceByPipelineIdUseCase.md](use_cases/GetInferenceByPipelineIdUseCase.md) |
| `GetInferenceByIdUseCase` | `GetInferenceById` | `GET /inferences/{id}` | [GetInferenceByIdUseCase.md](use_cases/GetInferenceByIdUseCase.md) |
| `GetAllInferencesUseCase` | `GetAllInferences` | `GET /inferences` | [GetAllInferencesUseCase.md](use_cases/GetAllInferencesUseCase.md) |
| `FindRolesUseCase` | `FindRoles` | `POST /inferences/find-roles` (asíncrono `202`) | [FindRolesUseCase.md](use_cases/FindRolesUseCase.md) |
| `GetBiologicalObjectsUseCase` | `GetBiologicalObjects` | `GET /inferences/biological-objects/{pipelineId}` | [GetBiologicalObjectsUseCase.md](use_cases/GetBiologicalObjectsUseCase.md) |
| `UpdateBiologicalObjectsUseCase` | `UpdateBiologicalObjects` | `PUT /inferences/biological-objects/{pipelineId}` (asíncrono `202`) | [UpdateBiologicalObjectsUseCase.md](use_cases/UpdateBiologicalObjectsUseCase.md) |
| `ResetBiologicalObjectsRolesUseCase` | `ResetBiologicalObjectsRoles` | `DELETE /inferences/biological-objects/{pipelineId}/roles` | [ResetBiologicalObjectsRolesUseCase.md](use_cases/ResetBiologicalObjectsRolesUseCase.md) |
| `SaveClosingObjectsUseCase` | `SaveClosingObjects` | `POST /inferences/closing-objects/{pipelineId}` (asíncrono `202`) | [SaveClosingObjectsUseCase.md](use_cases/SaveClosingObjectsUseCase.md) |
| `GetClosingObjectsUseCase` | `GetClosingObjects` | `GET /inferences/closing-objects/{pipelineId}` | [GetClosingObjectsUseCase.md](use_cases/GetClosingObjectsUseCase.md) |
| `RunPipelineInferenceUseCase` | `RunPipelineInference` | `POST /inferences/pathways/run` | [RunPipelineInferenceUseCase.md](use_cases/RunPipelineInferenceUseCase.md) |
| `GeneratePathwaysFromFilesUseCase` | `GeneratePathwaysFromFiles` | `GET /inferences/pathways/from-files` | [GeneratePathwaysFromFilesUseCase.md](use_cases/GeneratePathwaysFromFilesUseCase.md) |
| `GetPathwaysUseCase` | `GetPathways` | `GET /inferences/pathways/{pipelineId}` | [GetPathwaysUseCase.md](use_cases/GetPathwaysUseCase.md) |
| `GetGroupedPathwaysUseCase` | `GetGroupedPathways` | `GET /inferences/pathways/{pipelineId}/grouped` | [GetGroupedPathwaysUseCase.md](use_cases/GetGroupedPathwaysUseCase.md) |
| `SetGroupedPathwayFavoriteUseCase` | `SetGroupedPathwayFavorite` | `PUT /inferences/pathways/{pipelineId}/grouped/{groupId}/favorite` | [SetGroupedPathwayFavoriteUseCase.md](use_cases/SetGroupedPathwayFavoriteUseCase.md) |
| `GetPathwayGraphUseCase` | `GetPathwayGraph` | `GET /inferences/pathway-graphs/{pipelineId}` | [GetPathwayGraphUseCase.md](use_cases/GetPathwayGraphUseCase.md) |
| `DeletePathwaysUseCase` | `DeletePathways` | `DELETE /inferences/pathways/{pipelineId}` | [DeletePathwaysUseCase.md](use_cases/DeletePathwaysUseCase.md) |

---

## 6. Persistencia y Motor Lógico

### 6.1. Persistencia (MongoDB Panache)
- **Motor:** MongoDB (base de datos por defecto: `inferences`).
- **Colecciones Principales (`com.biopatternsg.infrastructure.mongo.*`):**
  - `InferenceCollection` (`inferences`): Configuración de inferencia, `restrictionLevel`, `summarizeKb`, `maxDepth`, mapa `roles`, `closingObjects` y roles de inicio/intermedios/fin por `pipelineId`.
  - `PathwayCollection` (`pathways`): Rutas biológicas crudas inferidas por `pipelineId`.
  - `GroupedPathwayCollection` (`grouped_pathways`): Rutas agrupadas por secuencia ordenada idéntica de objetos, con filtros de búsqueda/longitud y flag `favorite`.
  - `PathwayGraphCollection` (`pathway_graphs`): Grafo consolidado (nodos con tipos biológicos y aristas con frecuencias de rutas).
  - `KbEventCollection` (`kb_events`) y `KbObjectCollection` (`kb_objects`): Colecciones de la Base de Conocimiento consumidas para construir los hechos dinámicos de Prolog.

### 6.2. Motor SWI-Prolog (`SwiPrologCliExecutorAdapter`)
- Ejecuta `swipl` (`prolog.binary.path`) en subprocesos aislados por petición para garantizar multi-tenancy sin colisiones de predicados globales.
- Controlado mediante semáforo de concurrencia (`prolog.concurrency.limit` / `inferences.prolog.concurrency`), timeout por ejecución (`prolog.timeout.seconds` / `inferences.execution.timeout.seconds`) y límite máximo de rutas (`inferences.pathways.max-limit`).

---

## 7. Integraciones Internas (MicroProfile REST Clients)

Configuradas en `src/main/resources/application.properties`:
- **`config-and-control` (`config-and-control-api`):** Actualiza el estado y métricas de los pasos del pipeline (`CONFIGURE_INFERENCES`, `FIND_ROLES`, `UPDATE_BIOLOGICAL_OBJECTS`, `SELECT_CLOSING_OBJECTS`, `INFER_PATHWAYS`).
- **`ontologies` (`ontologies-api`):** Resuelve MeSH IDs (`searchMeshId`) y verifica categorías biológicas (`checkAllTypes`) para clasificación de roles.
- **`pubmed-integration` (`pubmed-integration-api`):** Obtiene objetos alineados, eventos KB por pipeline/término y objetos KB (`kb_objects`), así como la actualización y reinicio de roles en `kb_objects`.

---

## 8. Guía de Intervención y Estándares de Código

Para las reglas genéricas y mandatorias del ecosistema BioPatternsG, consulte:
- 👉 [**`.agents/architecture-rules.md`**](architecture-rules.md) — Reglas genéricas de Arquitectura Hexagonal, límites de capas, casos de uso, servicios y adaptadores.
- 👉 [**`.agents/java-rules.md`**](java-rules.md) — Reglas genéricas de Java 21, Clean Code, lambdas, límite de parámetros, sanitización de logs y mappers estáticos.
