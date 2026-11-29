# Data Model: Method Parameters Encapsulation

**Feature**: `004-method-parameters-encapsulation`  
**Date**: 2026-11-29

All newly introduced parameter objects are immutable Java `record` types in `com.biopatternsg.domain.model`:

| Record | Fields | Normalization / Null-Safety |
|--------|--------|-----------------------------|
| `SaveClosingObjectsCommand` | `pipelineId`, `closingObjects`, `summarizeKb`, `maxDepth`, `userId` | `closingObjects` defaults to `List.of()` when null |
| `PipelineInferenceCommand` | `pipelineId`, `user`, `restrictedObjects`, `closingObjects`, `summarizeKb`, `maxDepth` | `restrictedObjects` & `closingObjects` default to `List.of()` |
| `PathwayFilterQuery` | `pipelineId`, `startObject`, `endObject`, `containsObject`, `page`, `size` | Preserves nullable filter strings |
| `GroupedPathwaysQuery` | `pipelineId`, `startObject`, `endObject`, `containsObject`, `length`, `search`, `favorite`, `page`, `size` | Preserves nullable filters |
| `PipelineStepUpdate` | `pipelineId`, `stepName`, `status`, `userId`, `metrics` | `metrics` defaults to `Map.of()` when null |
| `PrologDynamicExecutionRequest` | `input`, `objectsPrologContent`, `kbPrologContent`, `hasClosingFilter`, `timeoutSeconds` | Direct immutable carrier |
| `PathwayGroupingRequest` | `pipelineId`, `user`, `pathways`, `roleOverrides`, `eventPubmedMap` | Null lists/maps default to empty |
| `PathwayGraphBuildRequest` | `pipelineId`, `user`, `pathways`, `primaryRoleMap`, `executionTimeMs` | Null list/map default to empty |
| `PrologQueryRequest` | `pathwaysObjectsPath`, `kBasePath`, `rulesPath`, `targetObject` | Direct immutable carrier |
