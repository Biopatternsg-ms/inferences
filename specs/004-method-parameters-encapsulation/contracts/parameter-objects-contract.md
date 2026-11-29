# Contract: Encapsulated Port & Service Signatures

**Feature**: `004-method-parameters-encapsulation`

Every method across `domain.port.*`, `application.usecase.*`, `application.services.*`, and `infrastructure.adapters.out.*` MUST accept at most 3 parameters:

## 1. Inbound Ports (`com.biopatternsg.domain.port.in`)

- `SaveClosingObjects.execute(SaveClosingObjectsCommand command)`
- `RunPipelineInference.runPipelineInference(PipelineInferenceCommand command)`
- `GetPathways.getPathways(PathwayFilterQuery query)`
- `GetGroupedPathways.getGroupedPathways(GroupedPathwaysQuery query)`

## 2. Application Services (`com.biopatternsg.application.services`)

- `PathwayGroupingService.buildGroupedPathways(PathwayGroupingRequest request)`
- `PathwayGraphConsolidationService.buildConsolidatedGraph(PathwayGraphBuildRequest request)`

## 3. Outbound Ports (`com.biopatternsg.domain.port.out`)

- `ConfigAndControlRepository.updateStep(PipelineStepUpdate update)`
- `PathwayRepository.findByPipelineId(PathwayFilterQuery query)`
- `PathwayRepository.findGroupedByPipelineId(GroupedPathwaysQuery query)`
- `PathwayRepository.countGroupedByPipelineId(GroupedPathwaysQuery query)`
- `PrologExecutionPort.executeDynamicProlog(PrologDynamicExecutionRequest request)`
- `PrologInferencePort.findEndEvents(PrologQueryRequest request)`
- `PrologInferencePort.findMiddleEvents(PrologQueryRequest request)`
