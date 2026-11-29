# Contracts: Single-Responsibility Inbound Ports & REST Mapping

**Feature**: `008-single-responsibility-usecases` | **Date**: 2026-11-29

## Controller-to-Port Mapping (`InferenceController`)

| REST Endpoint | Inbound Port | Method |
|---|---|---|
| `POST /api/inferences` | `CreateInference` | `createInference.execute(inference, userId)` |
| `GET /api/inferences` | `GetAllInferences` | `getAllInferences.execute()` |
| `GET /api/inferences/pipeline/{pipelineId}` | `GetInferenceByPipelineId` | `getInferenceByPipelineId.execute(pipelineId)` |
| `GET /api/inferences/{id}` | `GetInferenceById` | `getInferenceById.execute(id)` |
| `GET /api/inferences/closing-objects/{pipelineId}` | `GetClosingObjects` | `getClosingObjects.execute(pipelineId)` |
| `POST /api/inferences/closing-objects/{pipelineId}` | `SaveClosingObjects` | `saveClosingObjects.execute(SaveClosingObjectsCommand)` |

## Removed Ports & Implementations

- `com.biopatternsg.domain.port.in.InferenceUseCase` (removed)
- `com.biopatternsg.application.usecase.ManageInferenceUseCase` (removed)
