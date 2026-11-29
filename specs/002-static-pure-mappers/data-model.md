# Data Model: Static Pure Mappers

**Feature**: `002-static-pure-mappers`  
**Date**: 2026-11-29

This feature introduces no persistent database schema changes. It restructures the infrastructure mapping layer into four stateless, non-instantiable utility classes under `com.biopatternsg.infrastructure.mapper`:

## 1. `InferenceMapper`
- **Scope**: `InferenceRequestDTO` ↔ `Inference` ↔ `InferenceCollection` ↔ `InferenceResponseDTO`
- **Null-safety**: Returns `null` on `null` input; resolves default roles (`LIGAND` / `PROTEIN`), `summarizeKb` (`TRUE`), and `maxDepth` (`10`) deterministically.

## 2. `PathwayMapper`
- **Scope**:
  - `BiologicalPathway` ↔ `PathwayCollection`
  - `PathwayEvent` ↔ `PathwayEventDocument`
  - `PathwayObject` ↔ `PathwayObjectDocument`
  - `KbEventCollection` → `PathwayEvent`
  - `KbObjectCollection` → `KbObject`
  - `DynamicExecutionResult` → `PathwayInferenceResponseDTO`
  - `formatRoleDisplayType(String)`
- **Null-safety**: Returns `null` on `null` single inputs; returns `List.of()` on `null` list inputs.

## 3. `GroupedPathwayMapper`
- **Scope**:
  - `GroupedPathway` ↔ `GroupedPathwayCollection`
  - `GroupedPathwayObject` ↔ `GroupedPathwayObjectDocument`
  - `GroupedPathwayStep` ↔ `GroupedPathwayStepDocument`
  - `GroupedPathwayStepEvent` ↔ `GroupedPathwayStepEventDocument`
  - `GroupedPathway` → `GroupedPathwayDTO`
  - `GroupedPathwaysPage` → `GroupedPathwaysResponseDTO`
  - Pathway grouping & pagination helpers (`groupPathways`, `toGroupedPathwaysResponseDTO`)
- **Null-safety**: Returns `null` on `null` single inputs; returns `List.of()` on `null` list inputs.

## 4. `PathwayGraphMapper`
- **Scope**:
  - `PathwayGraph` ↔ `PathwayGraphCollection`
  - `GraphEdge` ↔ `GraphEdgeDocument`
  - `PathwayGraph` → `PathwayGraphResponseDTO`
  - `PathwayObject` → `PathwayGraphNodeDTO`
  - `GraphEdge` → `PathwayGraphEdgeDTO`
- **Null-safety**: Returns `null` on `null` single inputs; returns `List.of()` on `null` list inputs.
