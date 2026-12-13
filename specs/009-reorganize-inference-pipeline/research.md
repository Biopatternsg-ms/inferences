# Phase 0 Research: Reorganización del Pipeline de Inferencias (ADR-001)

**Feature**: `009-reorganize-inference-pipeline`  
**Date**: 2026-12-13  
**Spec**: [spec.md](./spec.md)

## Research Decisions

### 1. Fuente única de verdad para roles biológicos activos (`confirmedRoles` → `meshRoles`)

- **Decision**: Introducir `meshRoles` y `confirmedRoles` en `KbObject` (dominio), `KbObjectCollection` (MongoDB) y `KbObjectDTO` (cliente REST de `pubmed-integration`). Exponer un método puro de dominio `KbObject.resolveActiveRoles()` que devuelve `confirmedRoles` si no es nulo ni vacío, con respaldo en `meshRoles` (o lista vacía si ambos están ausentes/vacíos).
- **Rationale**: Centralizar la regla de precedencia (`confirmedRoles` → `meshRoles`) en el propio modelo de dominio `KbObject` evita duplicación entre `RunPipelineInferenceUseCase`, `GetClosingObjectsUseCase` y `PathwayRoleEnricher`, manteniendo la lógica libre de frameworks (Principio I de la Constitución).
- **Alternatives considered**:
  - *Resolver el fallback en cada adapter o caso de uso*: Rechazado por duplicación de lógica y riesgo de divergencia entre la inferencia y las consultas.
  - *Sobrescribir el campo `roles` al mapear en el adapter*: Rechazado porque oculta los campos explícitos `meshRoles` y `confirmedRoles` definidos en el contrato de `kb_objects`.

### 2. Lectura solo-lectura de `kb_objects` desde `pubmed-integration` con respaldo local

- **Decision**: Mantener el acceso a `kb_objects` a través de un puerto outbound de lectura (`KnowledgeBaseRepository.findObjectsByPipelineId(String pipelineId)` o delegando a `PubmedIntegrationRepository.getAllKbObjects(pipelineId)` con respaldo en `KbObjectCollection` si aplica), eliminando todos los métodos de escritura (`updateKbObjectRoles`, `resetKbObjectRoles`) y los métodos obsoletos (`getEventsByRestriction`, `getAlignedObjects`, `getEventsByTerm`) que solo servían a los casos de uso retirados.
- **Rationale**: El servicio `inferences` debe consumir `kb_objects` estrictamente en modo solo-lectura. Unificar la lectura de eventos y objetos de la KB en `KnowledgeBaseRepository` (que consulta `pubmed-integration` como fuente primaria y `KbObjectCollection` en MongoDB como respaldo) mantiene una sola abstracción outbound limpia para `RunPipelineInferenceUseCase`, `GetClosingObjectsUseCase` y los casos de uso de consulta de pathways.
- **Alternatives considered**:
  - *Inyectar `PubmedIntegrationRepository` directamente en todos los casos de uso de consulta*: Rechazado porque `KnowledgeBaseRepository` ya encapsula el patrón fuente primaria REST + fallback MongoDB para `kb_events`, y extenderlo a `kb_objects` evita duplicar lógica de fallback.
  - *Leer exclusivamente de MongoDB local (`KbObjectCollection`)*: Rechazado porque en despliegue distribuido `pubmed-integration` es el propietario de la KB y `inferences` consulta sus endpoints REST como fuente primaria.

### 3. Obtención de eventos biológicos sin `restrictionLevel`

- **Decision**: En `RunPipelineInferenceUseCase`, reemplazar la llamada a `findEventsByPipelineIdAndRestriction(pipelineId, restrictionLevel, targetObjects)` por `knowledgeBaseRepository.findEventsByPipelineId(pipelineId)`. Cuando `command.restrictedObjects()` contenga elementos explícitos, filtrar en memoria los eventos cuyos objetos participen en dicha lista; de lo contrario, usar todos los eventos curados del pipeline.
- **Rationale**: Conforme a la clarificación de la Sesión 2026-12-13 y ADR-001, el nivel de restricción se aplica aguas arriba durante la curación de la KB en `pubmed-integration`. Eliminar la llamada por restricción desacopla completamente la inferencia del concepto `restrictionLevel`.
- **Alternatives considered**:
  - *Seguir invocando `by-restriction` con `UNRESTRICTED`*: Rechazado por mantener acoplamiento innecesario con un parámetro deprecado.

### 4. Enriquecimiento de roles en consultas de pathways, grupos y grafos

- **Decision**: Actualizar `PathwayRoleEnricher.resolveConfiguredRoleMap(String pipelineId, KnowledgeBaseRepository knowledgeBaseRepository)` para construir el mapa `nombreObjeto -> rolPrimario` a partir de `knowledgeBaseRepository.findObjectsByPipelineId(pipelineId)` usando `KbObject.resolveActiveRoles()`. Actualizar `GetPathwaysUseCase`, `GetGroupedPathwaysUseCase` y `GetPathwayGraphUseCase` para inyectar `KnowledgeBaseRepository` en lugar de `InferenceRepository` (donde ya no se necesite).
- **Rationale**: Al eliminar `Inference.roles`, `PathwayRoleEnricher` no puede leer roles desde la colección `inferences`. Consumir `KnowledgeBaseRepository` en modo solo-lectura garantiza consistencia absoluta con el motor de inferencia.
- **Alternatives considered**:
  - *Omitir enriquecimiento en lecturas*: Rechazado por la decisión de la Sesión 2026-12-13 (Opción A), para garantizar consistencia con roles confirmados actuales.

### 5. Filtrado de objetos de cierre en `GetClosingObjectsUseCase`

- **Decision**: Inyectar `KnowledgeBaseRepository` en `GetClosingObjectsUseCase`. Recuperar `closingObjects` desde `InferenceRepository.findByPipelineId(pipelineId)` y filtrarlos conservando únicamente aquellos presentes en `knowledgeBaseRepository.findObjectsByPipelineId(pipelineId)` que posean al menos un rol activo válido (`!obj.resolveActiveRoles().isEmpty()`). Mantener la firma de retorno `List<String>` y el contrato HTTP `GET /inferences/closing-objects/{pipelineId}`.
- **Rationale**: Alinea `GetClosingObjectsUseCase` con la aclaración de la Sesión 2026-12-13 (Opción A) y evita devolver objetos de cierre obsoletos o sin roles activos tras la curación de la KB.
- **Alternatives considered**:
  - *Devolver la lista guardada sin validar contra `kb_objects`*: Rechazado en clarificación porque podría devolver objetos eliminados o sin roles tras recuras de la KB.

### 6. Validación estricta de `maxDepth` (rango 1–20)

- **Decision**: En `InferenceRequestDTO` aplicar `@Min(1)` y `@Max(20)` (Jakarta Bean Validation) sobre `maxDepth` (permitiendo `null` para aplicar el valor por defecto `10`), y en `CreateInferenceUseCase` validar explícitamente que si `maxDepth != null` y (`maxDepth < 1 || maxDepth > 20`) se lance `IllegalArgumentException` (mapeado a `400 Bad Request`).
- **Rationale**: Garantiza defensa en profundidad tanto en la capa REST (respuesta `400` automática vía `@Valid`) como en invocaciones directas al caso de uso en pruebas unitarias o futuros adaptadores.
- **Alternatives considered**:
  - *Normalización silenciosa (clamping)*: Rechazada en clarificación (Opción A seleccionada).

### 7. Retiro limpio de casos de uso, adaptador de ontologías y gobernanza documental

- **Decision**: Eliminar completamente:
  - Casos de uso y puertos inbound: `FindRoles`/`FindRolesUseCase`, `GetBiologicalObjects`/`GetBiologicalObjectsUseCase`, `UpdateBiologicalObjects`/`UpdateBiologicalObjectsUseCase`, `ResetBiologicalObjectsRoles`/`ResetBiologicalObjectsRolesUseCase`.
  - Modelos/DTOs/Mappers exclusivos de los flujos retirados: `BiologicalObject`, `RoleEvaluationSummary`, `BiologicalObjectDTO`, `BiologicalObjectMapper`, `FindRolesRequestDTO`, `UpdateBiologicalObjectsRequestDTO`, `CheckAllMeshTypesRequest`, `CheckAllMeshTypesResponse`, `SearchMeshIdRequest`, `MeshIdResponse`, `AlignedResultResponseDTO`, `KbEventsByRestrictionRequestDTO`.
  - Dependencia de ontologías: `OntologiesRepository`, `OntologiesRepositoryAdapter`, `OntologiesHttpClient` y propiedades `ontologies-api/*` en `application.properties`.
  - Documentación y pruebas de los elementos eliminados: `.agents/use_cases/{FindRoles,GetBiologicalObjects,UpdateBiologicalObjects,ResetBiologicalObjectsRoles}UseCase.md`, actualizar `.agents/use_cases/README.md`, `.agents/architecture.md`, y actualizar las suites de pruebas correspondientes.
- **Rationale**: Cumple con `DocumentationGovernanceTest` (paridad 1:1 entre `*UseCase` y `.agents/use_cases/*.md`), `ArchitectureLayerTest` (ArchUnit) y el Principio V de la Constitución.
- **Alternatives considered**:
  - *Mantener stubs deprecados*: Rechazado; no existen datos productivos ni requisito de compatibilidad legacy y dejar código muerto viola la limpieza y gobernanza del servicio.
