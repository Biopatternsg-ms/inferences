# Contracts: `InferenceController` Internal & External Contracts

**Feature**: `005-controller-cleanup-lambdas` | **Date**: 2026-11-29

## External REST Contract (Preserved Unchanged)

All JAX-RS routes, HTTP methods, query/path/header parameters, status codes, headers, and DTO schemas in `InferenceController` remain 100% backward-compatible:
- `POST /api/inferences/find-roles` -> `202 Accepted` with `{"message": "Find roles process initiated", "pipelineId": ...}`; async task catches and logs any `Throwable` with `LogSanitizer.sanitize(pipelineId)`.
- `POST /api/inferences/pathways/run` -> `200 OK` (`PathwayInferenceResponseDTO`), `400 Bad Request` (missing `pipelineId`), `404 Not Found` (`IllegalArgumentException`), `500 Internal Server Error` (`Throwable`).
- `GET /api/inferences/pathways/{pipelineId}/grouped` -> `200 OK` (`GroupedPathwaysResponseDTO`) or `404 Not Found` when `pageModel == null || pageModel.isEmpty()`.
- `GET /api/inferences/biological-objects/{pipelineId}` -> `200 OK` (`List<BiologicalObjectDTO>`) mapped via `BiologicalObjectMapper::modelToResponse`.
- `PUT /api/inferences/biological-objects/{pipelineId}` -> `202 Accepted`; async task dispatched via `runAsyncSafely`.
- `POST /api/inferences/closing-objects/{pipelineId}` -> `202 Accepted`; async task dispatched via `runAsyncSafely`.

## Removed Internal Overload

- Removed unannotated `public Response getGroupedPathways(String pipelineId, String startObject, String endObject, String containsObject, int page, int size)` from `InferenceController`.

## Internal Helper Contracts (`InferenceController`)

- `private void runAsyncSafely(String operation, String pipelineId, Runnable task)`
- `private void executeSafely(String operation, String pipelineId, Runnable task)`
- `private void logUnhandledAsyncError(String operation, String pipelineId, Throwable ex)`
- `private String resolveEffectiveUser(PathwayInferenceRequestDTO request, String headerUser)`
- `private Response buildInferenceErrorResponse(Response.Status status, String pipelineId, String message)`
