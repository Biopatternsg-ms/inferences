# Data Model: Reorganización del Pipeline de Inferencias

**Feature**: `009-reorganize-inference-pipeline`  
**Date**: 2026-12-13  
**Spec**: [spec.md](./spec.md)

## 1. Domain Entities

### 1.1 `Inference` (Modificado)
Representa la configuración de inferencia de pathways para un pipeline. Se eliminan `restrictionLevel` y `roles`.

| Campo | Tipo | Obligatorio | Default | Reglas de validación |
|---|---|---|---|---|
| `id` | `String` | No (generado) | — | Identificador único |
| `pipelineId` | `String` | Sí | — | No nulo ni vacío (`@NotBlank`) |
| `summarizeKb` | `Boolean` | No | `true` | Booleano |
| `maxDepth` | `Integer` | No | `10` | Si está presente: rango `1..20`; fuera de rango → error de validación (`400`) |
| `startFirstRoles` | `List<String>` | No | `["LIGAND"]` | Lista de roles; si es nula o vacía se aplica default |
| `startSecondRoles` | `List<String>` | No | `["PROTEIN"]` | Lista de roles; si es nula o vacía se aplica default |
| `intermediateFirstRoles` | `List<String>` | No | `["PROTEIN"]` | Lista de roles; si es nula o vacía se aplica default |
| `intermediateSecondRoles` | `List<String>` | No | `["PROTEIN"]` | Lista de roles; si es nula o vacía se aplica default |
| `endFirstRoles` | `List<String>` | No | `["PROTEIN"]` | Lista de roles; si es nula o vacía se aplica default |
| `endSecondRoles` | `List<String>` | No | `["PROTEIN"]` | Lista de roles; si es nula o vacía se aplica default |
| `closingObjects` | `List<String>` | No | `null` / `[]` | Lista opcional de nombres de objetos biológicos de cierre |

**Campos eliminados**: `restrictionLevel`, `roles`.

### 1.2 `KbObject` (Modificado — Solo lectura)
Representa un objeto biológico de la Base de Conocimiento curada en `pubmed-integration` / `kb_objects`.

| Campo | Tipo | Descripción |
|---|---|---|
| `pipelineId` | `String` | Identificador del pipeline propietario |
| `name` | `String` | Nombre canónico del objeto biológico |
| `synonyms` | `List<String>` | Sinónimos conocidos |
| `biotypes` | `List<String>` | Biotipos biológicos |
| `meshRoles` | `List<String>` | Roles automáticos derivados de ontologías (MeSH) |
| `confirmedRoles` | `List<String>` | Roles biológicos confirmados por el usuario (fuente de verdad) |

**Regla de resolución de roles activos (`resolveActiveRoles()`)**:
1. Si `confirmedRoles` no es nulo ni vacío → devolver `confirmedRoles`.
2. En caso contrario, si `meshRoles` no es nulo ni vacío → devolver `meshRoles`.
3. En caso contrario → devolver lista vacía (`List.of()`).

## 2. MongoDB Collections

### 2.1 `inferences` (`InferenceCollection`)
```json
{
  "_id": "ObjectId",
  "pipelineId": "string",
  "summarizeKb": true,
  "maxDepth": 10,
  "startFirstRoles": ["LIGAND"],
  "startSecondRoles": ["PROTEIN"],
  "intermediateFirstRoles": ["PROTEIN"],
  "intermediateSecondRoles": ["PROTEIN"],
  "endFirstRoles": ["PROTEIN"],
  "endSecondRoles": ["PROTEIN"],
  "closingObjects": ["CYP7A1", "SHP", "FXR"]
}
```
- Se eliminan `restrictionLevel` y `roles` de `InferenceCollection` y de la lógica de actualización en `InferenceRepositoryAdapter`.

### 2.2 `kb_objects` (`KbObjectCollection` — Solo lectura)
```json
{
  "_id": "ObjectId",
  "pipelineId": "string",
  "name": "string",
  "synonyms": ["string"],
  "biotypes": ["string"],
  "meshRoles": ["ENZYME"],
  "confirmedRoles": ["PROTEIN", "ENZYME"]
}
```
- El servicio `inferences` nunca inserta, actualiza ni elimina documentos en `kb_objects`.

### 2.3 Colecciones de Pathways (Sin cambios de esquema)
- `pathways` (`PathwayCollection`)
- `grouped_pathways` (`GroupedPathwayCollection`)
- `pathway_graphs` (`PathwayGraphCollection`)
- `DELETE /inferences/pathways/{pipelineId}` limpia únicamente estas colecciones sin tocar `kb_objects`, `kb_events` ni `inferences`.

## 3. Entidades y DTOs Eliminados

- Dominio: `BiologicalObject`, `RoleEvaluationSummary`.
- DTOs: `BiologicalObjectDTO`, `FindRolesRequestDTO`, `UpdateBiologicalObjectsRequestDTO`, `CheckAllMeshTypesRequest`, `CheckAllMeshTypesResponse`, `SearchMeshIdRequest`, `MeshIdResponse`, `AlignedResultResponseDTO`, `KbEventsByRestrictionRequestDTO`.
- Mappers: `BiologicalObjectMapper`.
