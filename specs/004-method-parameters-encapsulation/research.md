# Research: Method Parameters Encapsulation

**Feature**: `004-method-parameters-encapsulation`  
**Date**: 2026-11-29  
**Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/004-method-parameters-encapsulation/spec.md)

## Research Decisions

### 1. Domain Command, Query, and Step-Update Records (`com.biopatternsg.domain.model`)

- **Decision**: Introduce immutable Java `record` types in `com.biopatternsg.domain.model`:
  - `SaveClosingObjectsCommand(String pipelineId, List<String> closingObjects, Boolean summarizeKb, Integer maxDepth, String userId)`
  - `PipelineInferenceCommand(String pipelineId, String user, List<String> restrictedObjects, List<String> closingObjects, boolean summarizeKb, Integer maxDepth)`
  - `PathwayFilterQuery(String pipelineId, String startObject, String endObject, String containsObject, int page, int size)`
  - `GroupedPathwaysQuery(String pipelineId, String startObject, String endObject, String containsObject, Integer length, String search, Boolean favorite, int page, int size)`
  - `PipelineStepUpdate(String pipelineId, String stepName, String status, String userId, Map<String, String> metrics)`
  - `PrologDynamicExecutionRequest(DynamicInferenceInput input, String objectsPrologContent, String kbPrologContent, boolean hasClosingFilter, int timeoutSeconds)`
  - `PathwayGroupingRequest(String pipelineId, String user, List<BiologicalPathway> pathways, Map<String, String> roleOverrides, Map<String, List<String>> eventPubmedMap)`
  - `PathwayGraphBuildRequest(String pipelineId, String user, List<BiologicalPathway> pathways, Map<String, String> primaryRoleMap, long executionTimeMs)`
- **Rationale**:
  - Covers every public port/use-case/service signature exceeding 3 parameters (`SaveClosingObjects`, `RunPipelineInference`, `GetPathways`, `GetGroupedPathways`, `ConfigAndControlRepository`, `PathwayRepository`, `PrologExecutionPort`, `PathwayGroupingService`, `PathwayGraphConsolidationService`).
  - Uses immutable Java `record`s per Constitution Principle II.

### 2. Internal Context Records for Private Helpers

- **Decision**: Use `private record` types inside `RunPipelineInferenceUseCase`, `PathwayGroupingServiceImpl`, `PrologExecutionAdapter`, and `SwiPrologCliExecutorAdapter` for internal DFS traversal, grouping, runner script generation, and CLI query/exploration helpers (`DfsTraversalContext`, `ShortPatternContext`, `GroupingContext`, `PrologRunnerPaths`, `LegacyDfsContext`, `PrologQueryRequest`, `PathwayExplorationContext`).
- **Rationale**:
  - Keeps internal helper state cohesive without polluting `domain.model` with implementation-specific DFS or CLI structures.
- **Alternatives considered**:
  - Keeping >3 parameters on private methods (rejected: `REQ-04` explicitly lists private DFS/adapter helpers such as `intermediosDFSOptimized`, `buildGroupedQuery`, `explorePathway`, `executeQuery`, `runProcess`).

### 3. `PrologInferencePort` Alignment

- **Decision**: Encapsulate `findEndEvents` and `findMiddleEvents` in `PrologInferencePort` / `SwiPrologCliExecutorAdapter` using `PrologQueryRequest(String pathwaysObjectsPath, String kBasePath, String rulesPath, String targetObject)` (or `PrologQueryRequest` for `executeQuery`/`runProcess` as well), so both the port and adapter have `<= 3` parameters on every method.
- **Rationale**:
  - `PrologInferencePort.findEndEvents` and `findMiddleEvents` currently have 4 parameters.
