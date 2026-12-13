# Quickstart & Validation Guide: Reorganización del Pipeline de Inferencias

**Feature**: `009-reorganize-inference-pipeline`  
**Spec**: [spec.md](./spec.md) | **Data Model**: [data-model.md](./data-model.md) | **Contracts**: [inferences-api.md](./contracts/inferences-api.md)

## Prerequisites

- Java 21 y Maven 3.9+
- SWI-Prolog (`swipl`) instalado (para pruebas de ejecución Prolog si se validan flujos end-to-end)
- No se requiere configuración ni conectividad hacia el servicio `ontologies`

## 1. Automated Verification Gates

Ejecutar desde la raíz del servicio (`/home/yacson/Proyectos/biopatternsg-ms/services/inferences`):

```bash
# 1. Compilación limpia
mvn clean compile

# 2. Suite completa de pruebas (incluye ArchUnit ArchitectureLayerTest y DocumentationGovernanceTest)
mvn test
```

**Resultados esperados**:
- `mvn clean compile` finaliza con `BUILD SUCCESS` sin referencias a `ontologies`, `restrictionLevel`, `Inference.roles` ni a los 4 casos de uso migrados.
- `ArchitectureLayerTest` aprueba todas las reglas de Arquitectura Hexagonal y convenciones de nombres.
- `DocumentationGovernanceTest` verifica paridad 1:1 entre los `*UseCase` vigentes y `.agents/use_cases/*.md`.
- Todas las pruebas unitarias de casos de uso, mappers, controladores y adaptadores pasan al 100%.

## 2. Static Decoupling Checks

Verificar que no queden referencias residuales al servicio `ontologies` ni a los endpoints retirados:

```bash
grep -rn "ontologies" src/main/
grep -rn "restrictionLevel" src/main/
grep -rn "find-roles\|biological-objects" src/main/
```

**Resultado esperado**: 0 coincidencias en `src/main/`.

## 3. End-to-End Functional Scenarios

Con el servicio en ejecución (`mvn quarkus:dev`, sin variable `ONTOLOGIES_URL`):

1. **Configuración de inferencia limpia (`POST /inferences`)**:
   - Enviar el payload definido en [contracts/inferences-api.md §1.1](./contracts/inferences-api.md#11-guardar--actualizar-configuración-de-inferencia) sin `restrictionLevel`.
   - Verificar `201 Created`, defaults aplicados cuando se omiten campos, ausencia de `restrictionLevel`/`roles` en la respuesta y notificación `CONFIGURE_INFERENCES` → `COMPLETED` con exactamente 8 métricas (sin `Restriction Level`).
2. **Validación de `maxDepth` fuera de rango**:
   - Enviar `POST /inferences` con `maxDepth: 0` y con `maxDepth: 21`.
   - Verificar respuesta `400 Bad Request`.
3. **Consulta de configuración (`GET /inferences/pipeline/{pipelineId}`)**:
   - Verificar `200 OK` con esquema limpio y `404 Not Found` para un `pipelineId` inexistente.
4. **Objetos de cierre y razonamiento con `confirmedRoles` → `meshRoles`**:
   - Consultar `GET /inferences/closing-objects/{pipelineId}` y verificar que se devuelven solo objetos guardados presentes en `kb_objects` con roles activos válidos.
   - Ejecutar `POST /inferences/pathways/run` y verificar que se consumen `confirmedRoles` (con fallback a `meshRoles`) y todos los eventos del pipeline sin `restrictionLevel`.
   - Consultar `GET /inferences/pathways/{pipelineId}`, `/grouped` y `/pathway-graphs/{pipelineId}` y verificar roles enriquecidos desde `kb_objects`.
5. **Limpieza segura de pathways (`DELETE /inferences/pathways/{pipelineId}`)**:
   - Verificar que se eliminan pathways, grupos y grafos sin modificar `kb_objects` ni `kb_events`.
6. **Endpoints retirados**:
   - Verificar que `POST /inferences/find-roles`, `GET/PUT /inferences/biological-objects/{pipelineId}` y `POST /inferences/biological-objects/{pipelineId}/reset` responden `404 Not Found`.
