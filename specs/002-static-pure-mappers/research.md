# Research: Static Pure Mappers

**Feature**: `002-static-pure-mappers`  
**Date**: 2026-11-29  
**Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/spec.md)

## Research Decisions

### 1. Decomposition of `PathwayMapper` (939 lines)

- **Decision**: Split `PathwayMapper` into three cohesive `public final` static utility classes in `com.biopatternsg.infrastructure.mapper`:
  1. `PathwayMapper`: raw biological pathways (`BiologicalPathway` ↔ `PathwayCollection`), pathway events/objects, `KbEventCollection`/`KbObjectCollection`, `DynamicExecutionResult` → `PathwayInferenceResponseDTO`, and `formatRoleDisplayType(String)`.
  2. `GroupedPathwayMapper`: grouped pathways (`GroupedPathway` ↔ `GroupedPathwayCollection`), grouped sub-documents, `GroupedPathwaysPage` → `GroupedPathwaysResponseDTO`, and pathway grouping helpers (`groupPathways`, `toGroupedPathwaysResponseDTO`).
  3. `PathwayGraphMapper`: consolidated pathway graphs (`PathwayGraph` ↔ `PathwayGraphCollection`), graph edges, and `PathwayGraphResponseDTO` / `PathwayGraphNodeDTO` / `PathwayGraphEdgeDTO`.
- **Rationale**:
  - `PathwayMapper.java` currently has 939 lines and mixes 3 unrelated domain aggregates. Splitting it into 3 focused classes keeps each file ~100–350 lines, single-purpose, and easy to test independently.
  - All three remain in `com.biopatternsg.infrastructure.mapper`, preserving ArchUnit layer isolation.
- **Alternatives considered**:
  - Keeping all 31 methods in one `PathwayMapper` class (rejected: violates single-responsibility and leaves an oversized 939-line file).

### 2. Standardized Static Method Naming & Null-Safety

- **Decision**:
  - Remove `@ApplicationScoped` and all CDI annotations from every mapper class.
  - Declare each mapper as `public final class` with a `private` constructor throwing `UnsupportedOperationException("Utility class")`.
  - Expose `public static` pure methods using standardized names (`requestToModel`, `collectionToModel` / `collectionToModelList`, `modelToCollection` / `modelToCollectionList`, `modelToResponse` / `modelToResponseList`) and cohesive domain sub-element helpers (`eventToDocument`, `documentToEvent`, `objectToDocument`, `documentToObject`, `edgeToDocument`, `documentToEdge`, etc.).
  - Return `null` for `null` single-object inputs and `List.of()` for `null` collection inputs.
- **Rationale**:
  - Directly satisfies Constitution Principle II and `.agents/java-rules.md` §4.1–§4.2.
  - Eliminates CDI proxy overhead and allows callers (`InferenceController`, `InferenceRepositoryAdapter`, `KnowledgeBaseRepositoryAdapter`, `PathwayRepositoryAdapter`) and tests to invoke static methods directly.
- **Alternatives considered**:
  - Keeping `toModel`/`toEntity`/`toResponseDTO` instance-style names as static methods (rejected: `REQ-02` explicitly specifies standardized `requestToModel`, `collectionToModel`, `modelToCollection`, `modelToResponse` naming).

### 3. Eliminating Multi-Line Lambdas

- **Decision**: Replace all multi-line stream/optional lambdas inside `InferenceMapper`, `PathwayMapper`, `GroupedPathwayMapper`, and `PathwayGraphMapper` with `private static` helper methods and method references (e.g., `.map(PathwayMapper::eventToDocument)`).
- **Rationale**:
  - Satisfies Constitution Principle II ("Zero multi-line business logic or object builders inside stream/optional lambdas").

### 4. Caller & Test Updates

- **Decision**: Remove injected `private final InferenceMapper` and `private final PathwayMapper` fields from `InferenceController`, `InferenceRepositoryAdapter`, `KnowledgeBaseRepositoryAdapter`, and `PathwayRepositoryAdapter`, and update `PathwayMapperTest`, `InferenceControllerTest`, and `PathwayRepositoryAdapterTest` (plus add unit tests for `InferenceMapper`, `GroupedPathwayMapper`, and `PathwayGraphMapper` if needed).
- **Rationale**:
  - `grep -rn "InferenceMapper\|PathwayMapper" src/` confirmed all 4 production callers and 3 test classes. Removing constructor-injected mapper fields also simplifies controller and adapter constructors.
