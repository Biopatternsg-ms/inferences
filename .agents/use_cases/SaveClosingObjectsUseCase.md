# SaveClosingObjectsUseCase

## 1. Business Problem and Purpose

`SaveClosingObjectsUseCase` persists the user's selected target closing objects (and optional `summarizeKb` / `maxDepth` overrides) for a pipeline, notifies `config-and-control` (`SELECT_CLOSING_OBJECTS` `COMPLETED` and `INFER_PATHWAYS` `IN_PROGRESS`), triggers `RunPipelineInference`, and reports `INFER_PATHWAYS` completion or failure. It also serves `getClosingObjects(pipelineId)`.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.SaveClosingObjects`
  - `execute(SaveClosingObjectsCommand command)` → `DynamicExecutionResult`
  - `getClosingObjects(String pipelineId)` → `List<String>`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
  - `com.biopatternsg.domain.port.out.repositories.ConfigAndControlRepository`
- **Collaborating Inbound Port**:
  - `com.biopatternsg.domain.port.in.RunPipelineInference`

## 3. Execution Flow

1. Validate `command` and `command.pipelineId()` are non-null/non-blank (`IllegalArgumentException` otherwise).
2. Sanitize and deduplicate `closingObjects`, resolve `effectiveSummarize` and `effectiveDepth`, and save on `Inference` if present.
3. Notify `SELECT_CLOSING_OBJECTS` `COMPLETED` and `INFER_PATHWAYS` `IN_PROGRESS`.
4. Invoke `RunPipelineInference.runPipelineInference(PipelineInferenceCommand)`.
5. On success, notify `INFER_PATHWAYS` `COMPLETED` with pathway/graph counts and timing; on `Throwable`, mark `INFER_PATHWAYS` `FAILED` and rethrow.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Controller as InferenceController
    participant UC as SaveClosingObjectsUseCase
    participant InfRepo as InferenceRepository
    participant Config as ConfigAndControlRepository
    participant RunInf as RunPipelineInference

    Controller->>UC: execute(SaveClosingObjectsCommand)
    UC->>InfRepo: findByPipelineId & save(closingObjects)
    UC->>Config: updateStep("SELECT_CLOSING_OBJECTS", "COMPLETED")
    UC->>Config: updateStep("INFER_PATHWAYS", "IN_PROGRESS")
    UC->>RunInf: runPipelineInference(PipelineInferenceCommand)
    alt Success
        UC->>Config: updateStep("INFER_PATHWAYS", "COMPLETED")
    else Failure
        UC->>Config: updateStep("INFER_PATHWAYS", "FAILED")
    end
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Null/Blank Command or `pipelineId`**: Throws `IllegalArgumentException`.
- **Null `getClosingObjects` Input**: Returns `Collections.emptyList()` when `pipelineId` is blank or no `Inference` exists.
- **Fatal Errors**: Catches `Throwable` (including `OutOfMemoryError`) to mark `INFER_PATHWAYS` `FAILED` before rethrowing.
