# Data Model: Immutable Constructor Injection and Explicit String Representations

**Feature**: `006-constructor-injection-tostring` | **Date**: 2026-11-29

## Target Models & DTOs Requiring Explicit `toString()`

1. `com.biopatternsg.domain.model.Inference` — add `@ToString`
2. `com.biopatternsg.infrastructure.dtos.FindRolesRequestDTO` — add `@ToString`
3. `com.biopatternsg.infrastructure.dtos.InferenceRequestDTO` — add `@ToString`
4. `com.biopatternsg.infrastructure.dtos.InferenceResponseDTO` — add `@ToString`
5. `com.biopatternsg.infrastructure.dtos.PathwayGraphEdgeDTO` — add `@ToString`
6. `com.biopatternsg.infrastructure.dtos.PathwayGraphNodeDTO` — add `@ToString`
7. `com.biopatternsg.infrastructure.dtos.PathwayGraphResponseDTO` — add `@ToString`
8. `com.biopatternsg.infrastructure.dtos.PathwayInferenceRequestDTO` — add `@ToString`
9. `com.biopatternsg.infrastructure.dtos.PathwayInferenceResponseDTO` — add `@ToString`

All existing fields, builders, getters/setters, constructors, and JSON/MongoDB mappings remain unchanged.
