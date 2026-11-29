# Implementation Plan: Static Pure Mappers

**Branch**: `002-static-pure-mappers` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/002-static-pure-mappers/spec.md)

**Input**: Feature specification from `/specs/002-static-pure-mappers/spec.md`

## Summary

Refactor `InferenceMapper` and `PathwayMapper` (939 lines) under `com.biopatternsg.infrastructure.mapper` into stateless, non-instantiable `public final` static utility classes (`InferenceMapper`, `PathwayMapper`, `GroupedPathwayMapper`, and `PathwayGraphMapper`) with standardized, null-safe `public static` methods, zero CDI annotations, zero multi-line lambdas, and direct static invocations across all controllers, repository adapters, and tests.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus 3.24.2 (`quarkus-arc`, `quarkus-rest`, `quarkus-mongodb-panache`), Lombok 1.18.34, BSON `ObjectId`  
**Storage**: MongoDB (via Quarkus Panache; no schema changes)  
**Testing**: JUnit 5 (`mvn clean test`), ArchUnit (`ArchitectureLayerTest`)  
**Target Platform**: Linux container / JVM server  
**Project Type**: Hexagonal microservice (`inferences`)  
**Performance Goals**: Zero CDI proxy/instantiation overhead on mapping calls  
**Constraints**: `public final` classes, `private` constructors throwing `UnsupportedOperationException`, `public static` null-safe methods, zero multi-line lambdas  
**Scale/Scope**: 2 existing mappers (`InferenceMapper`, `PathwayMapper` split into `PathwayMapper`, `GroupedPathwayMapper`, `PathwayGraphMapper`), 4 production callers (`InferenceController`, `InferenceRepositoryAdapter`, `KnowledgeBaseRepositoryAdapter`, `PathwayRepositoryAdapter`), and test suites (`PathwayMapperTest`, `InferenceControllerTest`, `PathwayRepositoryAdapterTest`, plus new unit tests for split mappers)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Verification |
|-----------|--------|--------------|
| **I. Hexagonal Architecture & Strict Layer Isolation** | PASS | All mappers remain in `com.biopatternsg.infrastructure.mapper`; `domain` and `application` remain untouched and isolated. |
| **II. Clean Java 21 & Static Pure Mappers** | PASS | Directly enforces `public final` stateless utility classes, `private` constructors, `public static` null-safe methods, and zero multi-line lambdas. |
| **III. Security & Safe Observability** | PASS | Preserves all `LogSanitizer.sanitize(...)` calls in updated controllers/adapters. |
| **IV. Isolated & Bounded Concurrency** | PASS | Pure stateless static methods are inherently thread-safe. |
| **V. Automated Verification Gates** | PASS | Verified via `mvn clean compile`, `ArchitectureLayerTest`, mapper unit tests, and `PathwayRepositoryAdapterTest`. |

*Post-Design Re-check*: All 5 gates remain PASS after Phase 1 design (`data-model.md`, `contracts/static-mappers-contract.md`, `quickstart.md`).

## Project Structure

### Documentation (this feature)

```text
specs/002-static-pure-mappers/
├── plan.md              # This file (/speckit-plan command output)
├── research.md          # Phase 0 output (/speckit-plan command)
├── data-model.md        # Phase 1 output (/speckit-plan command)
├── quickstart.md        # Phase 1 output (/speckit-plan command)
├── contracts/           # Phase 1 output (/speckit-plan command)
│   └── static-mappers-contract.md
└── tasks.md             # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

```text
src/
├── main/java/com/biopatternsg/infrastructure/
│   ├── mapper/
│   │   ├── InferenceMapper.java                    # REFACTOR: public final static pure mapper
│   │   ├── PathwayMapper.java                      # REFACTOR: focused on raw pathways/events/objects/results
│   │   ├── GroupedPathwayMapper.java               # NEW: split from PathwayMapper
│   │   └── PathwayGraphMapper.java                 # NEW: split from PathwayMapper
│   └── adapters/
│       ├── in/restcontrollers/
│       │   └── InferenceController.java            # UPDATE: remove injected mappers, use static calls
│       └── out/
│           ├── InferenceRepositoryAdapter.java     # UPDATE: remove InferenceMapper field, use static calls
│           ├── KnowledgeBaseRepositoryAdapter.java # UPDATE: remove PathwayMapper field, use static calls
│           └── PathwayRepositoryAdapter.java       # UPDATE: remove PathwayMapper field, use static calls
└── test/java/com/biopatternsg/infrastructure/
    ├── mapper/
    │   ├── InferenceMapperTest.java                # NEW: unit tests for InferenceMapper
    │   ├── PathwayMapperTest.java                  # UPDATE: static calls + null-safety
    │   ├── GroupedPathwayMapperTest.java           # NEW: unit tests for GroupedPathwayMapper
    │   └── PathwayGraphMapperTest.java             # NEW: unit tests for PathwayGraphMapper
    ├── adapters/in/restcontrollers/
    │   └── InferenceControllerTest.java            # UPDATE if needed for static mapper usage
    └── adapters/out/
        └── PathwayRepositoryAdapterTest.java       # UPDATE: remove PathwayMapper field/mock
```

**Structure Decision**: Standard single-service Maven/Quarkus Hexagonal Architecture layout under `src/main/java/com/biopatternsg` and `src/test/java`.

## Complexity Tracking

No constitution violations; no complexity justifications required.
