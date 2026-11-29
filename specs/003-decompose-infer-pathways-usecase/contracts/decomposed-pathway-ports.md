# Contract: Decomposed Pathway Ports & Application Services

**Feature**: `003-decompose-infer-pathways-usecase`

## 1. Inbound Ports (`com.biopatternsg.domain.port.in`)

- **`RunPipelineInference`**:
  - `DynamicExecutionResult runDynamicInference(DynamicInferenceInput input)`
  - `DynamicExecutionResult runPipelineInference(String pipelineId, String user, List<String> restrictedObjects, List<String> closingObjects, boolean summarizeKb, Integer maxDepth)`
- **`GeneratePathwaysFromFiles`**:
  - `Map<String, Object> generateFromFiles()`
- **`GetPathways`**:
  - `List<BiologicalPathway> getPathways(String pipelineId, String startObject, String endObject, String containsObject, int page, int size)`
  - `long countPathways(String pipelineId)`
- **`GetGroupedPathways`**:
  - `GroupedPathwaysPage getGroupedPathways(String pipelineId, String startObject, String endObject, String containsObject, Integer length, String search, Boolean favorite, int page, int size)`
- **`SetGroupedPathwayFavorite`**:
  - `boolean setGroupedPathwayFavorite(String pipelineId, String groupId, boolean favorite)`
- **`GetPathwayGraph`**:
  - `Optional<PathwayGraph> getPathwayGraph(String pipelineId)`
- **`DeletePathways`**:
  - `long deletePathways(String pipelineId)`

## 2. Application Services (`com.biopatternsg.application.services`)

- **`PathwayGroupingService`**:
  - `List<GroupedPathway> buildGroupedPathways(String pipelineId, String user, List<BiologicalPathway> pathways, Map<String, String> roleOverrides, Map<String, List<String>> eventPubmedMap)`
- **`PathwayGraphConsolidationService`**:
  - `PathwayGraph buildConsolidatedGraph(String pipelineId, String user, List<BiologicalPathway> pathways, Map<String, String> roleOverrides, long executionTimeMs)`

## 3. Outbound Port (`com.biopatternsg.domain.port.out`)

- **`PrologExecutionPort`**:
  - `PrologExtractedEvents executeDynamicProlog(DynamicInferenceInput input, String prologKbContent, int executionTimeoutSeconds)`
  - `Map<String, Object> generatePathwaysFromFiles()`
