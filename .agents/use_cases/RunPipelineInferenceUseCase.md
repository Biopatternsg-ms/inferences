# RunPipelineInferenceUseCase

## 1. Business Problem and Purpose

`RunPipelineInferenceUseCase` orchestrates production biological pathway inference for a pipeline. It loads configured biological roles and knowledge-base events, prepares Prolog facts, delegates Prolog fact extraction to `PrologExecutionPort`, executes bounded DFS pathway traversal in Java, delegates pathway grouping and graph consolidation to application services, and persists raw pathways, grouped pathways, and the consolidated graph in MongoDB.

## 2. Input and Output Contracts

- **Inbound Port**: `com.biopatternsg.domain.port.in.RunPipelineInference`
  - `runPipelineInference(PipelineInferenceCommand command)` → `DynamicExecutionResult`
- **Outbound Ports**:
  - `com.biopatternsg.domain.port.out.PrologExecutionPort`
  - `com.biopatternsg.domain.port.out.repositories.PathwayRepository`
  - `com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository`
  - `com.biopatternsg.domain.port.out.repositories.InferenceRepository`
- **Application Services**:
  - `com.biopatternsg.application.services.PathwayGroupingService`
  - `com.biopatternsg.application.services.PathwayGraphConsolidationService`

## 3. Execution Flow

1. Validate `command` and `command.pipelineId()` (`IllegalArgumentException` if null/blank).
2. Load `Inference` configuration, load curated biological objects via `KnowledgeBaseRepository.findObjectsByPipelineId(pipelineId)` (resolving active roles from `confirmedRoles` with fallback to `meshRoles`), and fetch KB events via `KnowledgeBaseRepository.findEventsByPipelineId(pipelineId)` (filtering by `command.restrictedObjects()` only when explicitly provided).
3. Optionally summarize the KB (`summarizeKb`) and build Prolog object/KB content.
4. Call `PrologExecutionPort.executeDynamicProlog(PrologDynamicExecutionRequest)` to extract `inicio`, `final`, `intermedio`, `evento_especial`, `final_especial`, and `ft` sets.
5. Run bounded DFS traversal (`buildUniquePathways`) respecting `maxDepth`, `maxPathwaysLimit`, and execution timeout deadline.
6. Build `BiologicalPathway` domain objects, delegate grouping to `PathwayGroupingService.buildGroupedPathways`, and consolidate the graph via `PathwayGraphConsolidationService.buildConsolidatedGraph`.
7. Replace previous pipeline pathways/groups/graph via `PathwayRepository.deleteByPipelineId` + batch saves and return `DynamicExecutionResult`.

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    participant Caller as Controller / SaveClosingObjects
    participant UC as RunPipelineInferenceUseCase
    participant InfRepo as InferenceRepository
    participant KBRepo as KnowledgeBaseRepository
    participant Prolog as PrologExecutionPort
    participant GroupSvc as PathwayGroupingService
    participant GraphSvc as PathwayGraphConsolidationService
    participant PwRepo as PathwayRepository

    Caller->>UC: runPipelineInference(PipelineInferenceCommand)
    UC->>InfRepo: findByPipelineId(pipelineId)
    UC->>KBRepo: findObjectsByPipelineId(pipelineId)
    UC->>KBRepo: findEventsByPipelineId(pipelineId)
    UC->>Prolog: executeDynamicProlog(PrologDynamicExecutionRequest)
    UC->>GroupSvc: buildGroupedPathways(PathwayGroupingRequest)
    UC->>GraphSvc: buildConsolidatedGraph(PathwayGraphBuildRequest)
    UC->>PwRepo: deleteByPipelineId & save batches & save graph
    UC-->>Caller: DynamicExecutionResult
```

## 5. Edge Cases, Idempotency & Validation Failures

- **Missing Roles or KB Events**: Throws `IllegalArgumentException` when no roles exist in `Inference` or no events exist in the KB.
- **Bounded Traversal**: Stops cleanly when `maxPathwaysLimit` or `deadlineMs` is reached, logging progress without hanging.
- **Idempotency**: Deletes prior `pathways`, `grouped_pathways`, and `pathway_graphs` for `pipelineId` before saving new results.
