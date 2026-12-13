# Tasks: Reorganización del Pipeline de Inferencias y Desacoplamiento de la Base de Conocimiento

**Input**: Design documents from `/specs/009-reorganize-inference-pipeline/`  
**Prerequisites**: [plan.md](./plan.md), [spec.md](./spec.md), [research.md](./research.md), [data-model.md](./data-model.md), [contracts/inferences-api.md](./contracts/inferences-api.md), [quickstart.md](./quickstart.md)

**Tests**: Se incluyen tareas de actualización y limpieza de pruebas unitarias para cumplir con el Principio V de la Constitución (`mvn test`, `ArchitectureLayerTest`, `DocumentationGovernanceTest`).

**Organization**: Las tareas están agrupadas por historia de usuario (US1, US2, US3) para permitir implementación y validación incremental e independiente.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Puede ejecutarse en paralelo (archivos distintos, sin dependencias sobre tareas incompletas)
- **[Story]**: Historia de usuario a la que pertenece la tarea (`[US1]`, `[US2]`, `[US3]`)
- Todas las tareas incluyen rutas exactas de archivos en el repositorio

---

## Phase 1: Setup (Shared Preparation)

**Purpose**: Verificar línea base antes de iniciar la reorganización

- [X] T001 Verificar línea base de compilación y pruebas ejecutando `mvn test` en la raíz del repositorio `/home/yacson/Proyectos/biopatternsg-ms/services/inferences`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Actualizar el modelo de lectura de `kb_objects` (`meshRoles` y `confirmedRoles`) y consolidar el acceso solo-lectura a la Base de Conocimiento antes de modificar los casos de uso

**⚠️ CRITICAL**: Completar esta fase antes de iniciar las historias de usuario

- [X] T002 [P] Actualizar el record `KbObject` en `src/main/java/com/biopatternsg/domain/model/KbObject.java` reemplazando `roles` por `meshRoles` y `confirmedRoles` (`List<String>`) y agregando el método puro `resolveActiveRoles()` (devuelve `confirmedRoles` si no es nulo ni vacío; si no, `meshRoles`; si no, `List.of()`)
- [X] T003 [P] Actualizar `KbObjectCollection` en `src/main/java/com/biopatternsg/infrastructure/mongo/KbObjectCollection.java` y `KbObjectDTO` en `src/main/java/com/biopatternsg/infrastructure/dtos/KbObjectDTO.java` reemplazando `roles` por `meshRoles` y `confirmedRoles`
- [X] T004 [P] Actualizar el mapeo `kbObjectCollectionToModel` en `src/main/java/com/biopatternsg/infrastructure/mapper/PathwayMapper.java` para mapear `meshRoles` y `confirmedRoles` de forma null-safe
- [X] T005 Limpiar a modo solo-lectura `PubmedIntegrationHttpClient` (`src/main/java/com/biopatternsg/infrastructure/clients/PubmedIntegrationHttpClient.java`), `PubmedIntegrationRepository` (`src/main/java/com/biopatternsg/domain/port/out/repositories/PubmedIntegrationRepository.java`) y `PubmedIntegrationRepositoryAdapter` (`src/main/java/com/biopatternsg/infrastructure/adapters/out/PubmedIntegrationRepositoryAdapter.java`): conservar `getEventsByPipeline` y `getAllKbObjects` (mapeando `meshRoles` y `confirmedRoles`), y eliminar `getEventsByTerm`, `getEventsByRestriction`, `updateKbObjectRoles`, `resetKbObjectRoles` y `getAlignedObjects`
- [X] T006 Actualizar `KnowledgeBaseRepository` (`src/main/java/com/biopatternsg/domain/port/out/repositories/KnowledgeBaseRepository.java`) y `KnowledgeBaseRepositoryAdapter` (`src/main/java/com/biopatternsg/infrastructure/adapters/out/KnowledgeBaseRepositoryAdapter.java`) para agregar `findObjectsByPipelineId(String pipelineId)` (fuente primaria `pubmed-integration`, fallback `KbObjectCollection`) y eliminar `findEventsByPipelineIdAndRestriction`

**Checkpoint**: Modelo `KbObject` (`confirmedRoles` → `meshRoles`) y puertos de lectura de KB listos.

---

## Phase 3: User Story 1 - Configurar y consultar parámetros exclusivos de inferencia (Priority: P1) 🎯 MVP

**Goal**: Desacoplar `Inference` de `restrictionLevel` y `roles`, aplicar defaults y validación estricta `maxDepth` (`1..20`), y reportar `CONFIGURE_INFERENCES` → `COMPLETED` con 8 métricas exclusivamente de inferencia.

**Independent Test**: Invocar `CreateInferenceUseCase` y consultas de inferencia sin `restrictionLevel` ni `roles`; verificar defaults (`summarizeKb=true`, `maxDepth=10`, `startFirstRoles=["LIGAND"]`, demás `["PROTEIN"]`), rechazo de `maxDepth < 1` o `> 20`, y notificación de 8 métricas sin `Restriction Level`.

### Implementation for User Story 1

- [X] T007 [P] [US1] Eliminar los campos `restrictionLevel` y `roles` (y sus getters/setters) del modelo de dominio `Inference` en `src/main/java/com/biopatternsg/domain/model/Inference.java`
- [X] T008 [P] [US1] Eliminar `restrictionLevel` y agregar `@Min(1)` y `@Max(20)` en `maxDepth` dentro de `src/main/java/com/biopatternsg/infrastructure/dtos/InferenceRequestDTO.java`, y eliminar `restrictionLevel` y `roles` de `src/main/java/com/biopatternsg/infrastructure/dtos/InferenceResponseDTO.java`
- [X] T009 [P] [US1] Eliminar `restrictionLevel` y `roles` de `src/main/java/com/biopatternsg/infrastructure/mongo/InferenceCollection.java`, `src/main/java/com/biopatternsg/infrastructure/mapper/InferenceMapper.java` y `src/main/java/com/biopatternsg/infrastructure/adapters/out/InferenceRepositoryAdapter.java`
- [X] T010 [US1] Actualizar `CreateInferenceUseCase` en `src/main/java/com/biopatternsg/application/usecase/CreateInferenceUseCase.java`: eliminar `restrictionLevel` de logs y métricas (enviar exactamente las 8 métricas de inferencia para `CONFIGURE_INFERENCES` → `COMPLETED`), aplicar default `maxDepth = 10` solo cuando es `null`, y lanzar `IllegalArgumentException` si `maxDepth < 1 || maxDepth > 20`
- [X] T011 [US1] Actualizar las pruebas unitarias de US1 en `src/test/java/com/biopatternsg/application/usecase/CreateInferenceUseCaseTest.java`, `src/test/java/com/biopatternsg/application/usecase/InferenceQueryUseCasesTest.java` y `src/test/java/com/biopatternsg/infrastructure/mapper/InferenceMapperTest.java` validando esquema limpio, defaults, rechazo de `maxDepth` fuera de `1..20` y exactamente 8 métricas

**Checkpoint**: User Story 1 completa y verificable independientemente (MVP).

---

## Phase 4: User Story 2 - Ejecutar razonamiento de pathways y selección de objetos de cierre usando roles confirmados (Priority: P1)

**Goal**: Consumir `kb_objects` en modo solo-lectura usando `confirmedRoles` (con fallback a `meshRoles`) en inferencia de pathways, filtrado de objetos de cierre y enriquecimiento de consultas de pathways/grupos/grafos, y leer eventos sin `restrictionLevel`.

**Independent Test**: Ejecutar `RunPipelineInferenceUseCase`, `GetClosingObjectsUseCase`, `GetPathwaysUseCase`, `GetGroupedPathwaysUseCase`, `GetPathwayGraphUseCase` y `DeletePathwaysUseCase` con mocks de `KnowledgeBaseRepository`, verificando precedencia `confirmedRoles` → `meshRoles`, consumo de eventos sin `restrictionLevel` y limpieza de pathways sin tocar KB.

### Implementation for User Story 2

- [X] T012 [P] [US2] Actualizar `PathwayRoleEnricher` en `src/main/java/com/biopatternsg/application/services/PathwayRoleEnricher.java` para resolver el mapa de roles en modo solo-lectura desde `KnowledgeBaseRepository.findObjectsByPipelineId(pipelineId)` usando `KbObject.resolveActiveRoles()`
- [X] T013 [P] [US2] Actualizar `GetClosingObjectsUseCase` en `src/main/java/com/biopatternsg/application/usecase/GetClosingObjectsUseCase.java` inyectando `KnowledgeBaseRepository` para filtrar los `closingObjects` guardados conservando únicamente los presentes en `kb_objects` con al menos un rol activo válido (`!obj.resolveActiveRoles().isEmpty()`)
- [X] T014 [US2] Actualizar `RunPipelineInferenceUseCase` en `src/main/java/com/biopatternsg/application/usecase/RunPipelineInferenceUseCase.java` para obtener objetos desde `KnowledgeBaseRepository.findObjectsByPipelineId(pipelineId)` usando `resolveActiveRoles()`, obtener eventos vía `KnowledgeBaseRepository.findEventsByPipelineId(pipelineId)` sin `restrictionLevel` (filtrando por `command.restrictedObjects()` solo cuando venga explícito) y eliminar toda referencia a `inference.getRoles()` y `inference.getRestrictionLevel()`
- [X] T015 [P] [US2] Actualizar `GetPathwaysUseCase` (`src/main/java/com/biopatternsg/application/usecase/GetPathwaysUseCase.java`), `GetGroupedPathwaysUseCase` (`src/main/java/com/biopatternsg/application/usecase/GetGroupedPathwaysUseCase.java`) y `GetPathwayGraphUseCase` (`src/main/java/com/biopatternsg/application/usecase/GetPathwayGraphUseCase.java`) para inyectar `KnowledgeBaseRepository` en el enriquecimiento de roles vía `PathwayRoleEnricher`
- [X] T016 [US2] Actualizar pruebas unitarias de US2 en `src/test/java/com/biopatternsg/application/usecase/GetClosingObjectsUseCaseTest.java`, `src/test/java/com/biopatternsg/application/usecase/InferPathwaysUseCaseDynamicTest.java`, `src/test/java/com/biopatternsg/application/usecase/PathwayQueryAndManagementUseCasesTest.java`, `src/test/java/com/biopatternsg/infrastructure/adapters/out/PubmedIntegrationRepositoryAdapterTest.java` y `src/test/java/com/biopatternsg/infrastructure/mapper/PathwayMapperTest.java`

**Checkpoint**: User Stories 1 y 2 completas y verificables independientemente.

---

## Phase 5: User Story 3 - Retirar capacidades de curación de base de conocimiento y dependencia con ontologías (Priority: P2)

**Goal**: Eliminar los 4 casos de uso y endpoints migrados a `pubmed-integration`, toda integración/configuración con `ontologies` y los modelos/DTOs/mappers/pruebas obsoletos, manteniendo intactos los 8 endpoints vigentes.

**Independent Test**: Comprobar 0 referencias a `ontologies`, `find-roles` y `biological-objects` en `src/main/`, y verificar mediante `InferenceControllerTest` que los endpoints vigentes siguen operando sin regresiones.

### Implementation for User Story 3

- [X] T017 [P] [US3] Eliminar los 4 puertos inbound y casos de uso migrados: `src/main/java/com/biopatternsg/domain/port/in/{FindRoles,GetBiologicalObjects,UpdateBiologicalObjects,ResetBiologicalObjectsRoles}.java` y `src/main/java/com/biopatternsg/application/usecase/{FindRolesUseCase,GetBiologicalObjectsUseCase,UpdateBiologicalObjectsUseCase,ResetBiologicalObjectsRolesUseCase}.java`
- [X] T018 [P] [US3] Eliminar la integración con ontologías (`src/main/java/com/biopatternsg/domain/port/out/repositories/OntologiesRepository.java`, `src/main/java/com/biopatternsg/infrastructure/adapters/out/OntologiesRepositoryAdapter.java`, `src/main/java/com/biopatternsg/infrastructure/clients/OntologiesHttpClient.java`) y retirar las propiedades `ontologies-api/*` de `src/main/resources/application.properties`
- [X] T019 [P] [US3] Eliminar modelos, DTOs y mappers exclusivos de los flujos retirados: `src/main/java/com/biopatternsg/domain/model/{BiologicalObject,RoleEvaluationSummary}.java`, `src/main/java/com/biopatternsg/infrastructure/mapper/BiologicalObjectMapper.java` y `src/main/java/com/biopatternsg/infrastructure/dtos/{BiologicalObjectDTO,FindRolesRequestDTO,UpdateBiologicalObjectsRequestDTO,CheckAllMeshTypesRequest,CheckAllMeshTypesResponse,SearchMeshIdRequest,MeshIdResponse,AlignedResultResponseDTO,KbEventsByRestrictionRequestDTO}.java`
- [X] T020 [US3] Retirar los 4 endpoints migrados (`POST /find-roles`, `GET /biological-objects/{pipelineId}`, `PUT /biological-objects/{pipelineId}`, `POST /biological-objects/{pipelineId}/reset`) y sus dependencias inyectadas en `src/main/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceController.java`
- [X] T021 [US3] Eliminar pruebas obsoletas (`src/test/java/com/biopatternsg/application/usecase/{FindRolesUseCaseTest,GetBiologicalObjectsUseCaseTest,UpdateBiologicalObjectsUseCaseTest,ResetBiologicalObjectsRolesUseCaseTest}.java`, `src/test/java/com/biopatternsg/infrastructure/mapper/BiologicalObjectMapperTest.java`) y actualizar `src/test/java/com/biopatternsg/infrastructure/adapters/in/restcontrollers/InferenceControllerTest.java` y `src/test/java/com/biopatternsg/domain/model/ExplicitToStringTest.java`

**Checkpoint**: Servicio `inferences` completamente desacoplado de `ontologies` y de los 4 endpoints migrados.

---

## Phase 6: Polish, Documentation Governance & Verification Gates

**Purpose**: Sincronizar documentación gobernada por `DocumentationGovernanceTest` y ejecutar todas las compuertas de verificación automatizada

- [X] T022 [P] Eliminar `.agents/use_cases/{FindRolesUseCase,GetBiologicalObjectsUseCase,UpdateBiologicalObjectsUseCase,ResetBiologicalObjectsRolesUseCase}.md` y actualizar `.agents/use_cases/README.md`, `.agents/use_cases/CreateInferenceUseCase.md`, `.agents/use_cases/GetClosingObjectsUseCase.md`, `.agents/use_cases/RunPipelineInferenceUseCase.md` y `.agents/architecture.md`
- [X] T023 Ejecutar validaciones de `specs/009-reorganize-inference-pipeline/quickstart.md`: chequeos estáticos de desacoplamiento (`grep` de `ontologies`, `restrictionLevel`, `find-roles`, `biological-objects` en `src/main/`), `mvn clean compile` y `mvn test` (verificando `ArchitectureLayerTest`, `DocumentationGovernanceTest` y todas las pruebas unitarias)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sin dependencias — inicio inmediato (`T001`).
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEA** US2 y el compilado limpio de los puertos de KB (`T002`–`T006`).
- **User Story 1 (Phase 3 — P1)**: Puede ejecutarse tras Phase 2 (`T007`–`T011`).
- **User Story 2 (Phase 4 — P1)**: Depende de Phase 2 (`T002`–`T006`) y de que `Inference.roles` / `restrictionLevel` estén retirados o coordinados con US1 (`T012`–`T016`).
- **User Story 3 (Phase 5 — P2)**: Se recomienda ejecutar junto con o inmediatamente después de US1/US2 para asegurar compilación limpia al eliminar `Inference.restrictionLevel` y `Inference.roles` (que hoy referencian los 4 casos de uso retirados) (`T017`–`T021`).
- **Polish & Governance (Phase 6)**: Depende de US1, US2 y US3 (`T022`–`T023`).

### Parallel Opportunities

- **Phase 2**: `T002`, `T003`, `T004` en paralelo; luego `T005` y `T006`.
- **Phase 3 (US1)**: `T007`, `T008`, `T009` en paralelo; luego `T010` y `T011`.
- **Phase 4 (US2)**: `T012`, `T013`, `T015` en paralelo; `T014` en paralelo o secuencia; luego `T016`.
- **Phase 5 (US3)**: `T017`, `T018`, `T019` en paralelo; luego `T020` y `T021`.

---

## Parallel Example: User Story 1

```bash
# Ejecutar en paralelo la limpieza de modelo, DTOs y persistencia/mapper:
Task: "T007 [P] [US1] Eliminar restrictionLevel y roles de Inference.java"
Task: "T008 [P] [US1] Actualizar InferenceRequestDTO (@Min(1) @Max(20)) e InferenceResponseDTO"
Task: "T009 [P] [US1] Actualizar InferenceCollection, InferenceMapper e InferenceRepositoryAdapter"
```

---

## Implementation Strategy

### Recommended Execution Order (Atomic Clean Compile)
Dado que los 4 casos de uso retirados (`FindRolesUseCase`, `GetBiologicalObjectsUseCase`, `UpdateBiologicalObjectsUseCase`, `ResetBiologicalObjectsRolesUseCase`) referencian actualmente `Inference.getRestrictionLevel()`, `Inference.getRoles()` y los métodos de escritura de `PubmedIntegrationRepository`, se recomienda:
1. Completar **Phase 1 (Setup)** y **Phase 2 (Foundational)** (`T001`–`T006`).
2. Ejecutar **Phase 5 (`T017`–`T020`)** en conjunto con **Phase 3 (US1)** y **Phase 4 (US2)** para mantener el proyecto compilable en cada hito.
3. Actualizar y ejecutar las pruebas unitarias (`T011`, `T016`, `T021`), sincronizar documentación (`T022`) y pasar todas las compuertas (`T023`).

### MVP Scope
- **MVP**: Phase 1 + Phase 2 + Phase 3 (US1) + retiro mínimo de referencias rotas en `T017`–`T020`, logrando configuración limpia de inferencias sin `restrictionLevel` ni `FIND_ROLES`.
