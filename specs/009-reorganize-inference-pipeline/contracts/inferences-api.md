# API & Integration Contracts: `inferences` (ADR-001)

**Feature**: `009-reorganize-inference-pipeline`  
**Base Path**: `/inferences`

---

## 1. Endpoints Modificados

### 1.1 Guardar / Actualizar Configuración de Inferencia
- **Método y ruta**: `POST /inferences`
- **Headers**: `x-user-id: <uuid>`
- **Request Body (`InferenceRequestDTO`)**:
```json
{
  "pipelineId": "67a1f2b3c4d5e6f7a8b9c0d1",
  "summarizeKb": true,
  "maxDepth": 10,
  "startFirstRoles": ["LIGAND", "RECEPTOR"],
  "startSecondRoles": ["PROTEIN"],
  "intermediateFirstRoles": ["PROTEIN"],
  "intermediateSecondRoles": ["PROTEIN"],
  "endFirstRoles": ["RECEPTOR", "TRANSCRIPTION_FACTOR"],
  "endSecondRoles": ["PROTEIN"],
  "closingObjects": ["CYP7A1"]
}
```
- **Validaciones**:
  - `pipelineId`: requerido (`@NotBlank`).
  - `maxDepth`: opcional; si se omite/es `null` → default `10`; si se envía `< 1` o `> 20` → `400 Bad Request`.
  - `restrictionLevel`: eliminado del DTO.
  - Defaults: `summarizeKb = true`, `maxDepth = 10`, `startFirstRoles = ["LIGAND"]`, demás roles `["PROTEIN"]`.
- **Response `201 Created` (`InferenceResponseDTO`)**:
```json
{
  "id": "67c3d4e5f6a7b8c9d0e1f2a3",
  "pipelineId": "67a1f2b3c4d5e6f7a8b9c0d1",
  "summarizeKb": true,
  "maxDepth": 10,
  "closingObjects": ["CYP7A1"],
  "startFirstRoles": ["LIGAND", "RECEPTOR"],
  "startSecondRoles": ["PROTEIN"],
  "intermediateFirstRoles": ["PROTEIN"],
  "intermediateSecondRoles": ["PROTEIN"],
  "endFirstRoles": ["RECEPTOR", "TRANSCRIPTION_FACTOR"],
  "endSecondRoles": ["PROTEIN"]
}
```
- **Efecto secundario obligatorio**: invocar `PATCH /config-and-control/pipelines/update-step`:
```json
{
  "id": "67a1f2b3c4d5e6f7a8b9c0d1",
  "step": "CONFIGURE_INFERENCES",
  "status": "COMPLETED",
  "metrics": {
    "Summarize KB": "true",
    "Max Depth": "10",
    "Start First Roles": "LIGAND, RECEPTOR",
    "Start Second Roles": "PROTEIN",
    "Intermediate First Roles": "PROTEIN",
    "Intermediate Second Roles": "PROTEIN",
    "End First Roles": "RECEPTOR, TRANSCRIPTION_FACTOR",
    "End Second Roles": "PROTEIN"
  }
}
```
  - No incluye `"Restriction Level"` y no dispara `FIND_ROLES`.

### 1.2 Consultar Configuración de Inferencia por Pipeline
- **Método y ruta**: `GET /inferences/pipeline/{pipelineId}`
- **Response `200 OK`**: `InferenceResponseDTO` (sin `restrictionLevel` ni `roles`).
- **Response `404 Not Found`**: cuando no existe configuración para el `pipelineId`.
- *(Aplica el mismo esquema limpio `InferenceResponseDTO` para `GET /inferences/{id}` y `GET /inferences`.)*

---

## 2. Endpoints Preservados (Sin cambios de contrato)

| Método y ruta | Notas de comportamiento actualizado |
|---|---|
| `GET /inferences/closing-objects/{pipelineId}` | Devuelve `List<String>` de objetos de cierre guardados, filtrados para incluir solo los presentes en `kb_objects` con al menos un rol activo (`confirmedRoles`, respaldo `meshRoles`). |
| `PUT /inferences/closing-objects/{pipelineId}` | Sin cambios de contrato. |
| `POST /inferences/pathways/run` | Consume objetos de `kb_objects` usando `confirmedRoles` (respaldo `meshRoles`) y eventos del pipeline sin `restrictionLevel` (filtrando solo si `restrictedObjects` viene explícito). |
| `DELETE /inferences/pathways/{pipelineId}` | Elimina pathways, grupos y grafos sin modificar KB ni roles. |
| `GET /inferences/pathways/{pipelineId}` | Enriquece roles de objetos leyendo `kb_objects` (`confirmedRoles` → `meshRoles`). |
| `GET /inferences/pathways/{pipelineId}/grouped` | Enriquece roles de objetos leyendo `kb_objects` (`confirmedRoles` → `meshRoles`). |
| `PUT /inferences/pathways/{pipelineId}/grouped/{groupId}/favorite` | Sin cambios de contrato. |
| `GET /inferences/pathway-graphs/{pipelineId}` | Enriquece roles de nodos leyendo `kb_objects` (`confirmedRoles` → `meshRoles`). |
| `GET /inferences/ping` | Sin cambios de contrato. |
| `GET /inferences/pathways/from-files` | Sin cambios de contrato. |

---

## 3. Endpoints Eliminados (Migrados a `pubmed-integration`)

| Endpoint retirado | Nuevo propietario |
|---|---|
| `POST /inferences/find-roles` | `POST /pubmed/find-roles` |
| `GET /inferences/biological-objects/{pipelineId}` | `GET /pubmed/biological-objects/{pipelineId}` |
| `PUT /inferences/biological-objects/{pipelineId}` | `PUT /pubmed/biological-objects/{pipelineId}` |
| `POST /inferences/biological-objects/{pipelineId}/reset` | `POST /pubmed/biological-objects/{pipelineId}/reset` |

---

## 4. Contratos Outbound

### 4.1 `pubmed-integration` (Solo lectura)
- `GET /pubmed/kb-events/{pipelineId}` → `List<KbEventDTO>`
- `GET /pubmed/kb-objects/{pipelineId}/all` → `List<KbObjectDTO>` con campos `name`, `synonyms`, `biotypes`, `meshRoles`, `confirmedRoles`.
- **Métodos retirados del cliente**: `getKbEventsByTerm`, `getKbEventsByRestriction`, `updateKbObjectRoles`, `resetKbObjectRoles`, `getAlignedResults`.

### 4.2 `ontologies` (Eliminado)
- Se retiran `OntologiesHttpClient`, `OntologiesRepositoryAdapter`, `OntologiesRepository` y toda propiedad `ontologies-api/*` en `application.properties`.
