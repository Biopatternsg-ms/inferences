# Implementation Plan: Controller Cleanup, Async Error Fix, and Lambda Simplification

**Branch**: `005-controller-cleanup-lambdas` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/005-controller-cleanup-lambdas/spec.md)
**Input**: Feature specification from `specs/005-controller-cleanup-lambdas/spec.md`

## Summary

Clean up `InferenceController.java` by fixing the unguarded `findRoles.execute(...)` call (currently outside its empty `try {} catch (Throwable t)` block), extracting reusable private helpers for safe asynchronous dispatch (`runAsyncSafely`), effective user resolution, and standardized inference error responses, delegating domain emptiness (`hasNoDataAtAll`) to `GroupedPathwaysPage.isEmpty()`, delegating `BiologicalObject` -> `BiologicalObjectDTO` conversion to a static pure `BiologicalObjectMapper`, and removing the unannotated 6-parameter `getGroupedPathways` legacy overload.

## Technical Context

**Language/Version**: Java 21 (Quarkus 3.24.2)  
**Primary Dependencies**: Quarkus REST (JAX-RS), MicroProfile OpenAPI, SmallRye Context Propagation (`ManagedExecutor`), Lombok, `LogSanitizer`  
**Storage**: N/A (no schema or repository changes)  
**Testing**: JUnit 5, Mockito, REST Assured (`InferenceControllerTest`), ArchUnit (`ArchitectureLayerTest`)  
**Target Platform**: Linux / JVM 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)  
**Project Type**: Hexagonal microservice (`inferences`)  
**Constraints**:
- Preserve all HTTP routes, status codes, headers, and JSON response formats.
- Preserve `LogSanitizer.sanitize(...)` on all logged user/external values.
- Zero multi-line lambdas, zero manual DTO construction, zero domain emptiness logic inside `InferenceController`.
- Comply with ArchUnit layer and naming rules (`*Controller`, `*Mapper`, pure `domain`).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Compliance | Notes |
| --- | --- | --- |
| I. Hexagonal Architecture & Strict Layer Isolation | PASS | Domain emptiness moves into `GroupedPathwaysPage` (`domain.model`); DTO mapping moves to `infrastructure.mapper.BiologicalObjectMapper`; controller delegates exclusively to inbound ports. |
| II. Clean Java 21 & Static Pure Mappers | PASS | Eliminates all 6 multi-line lambdas, adds `public final` pure static `BiologicalObjectMapper`, keeps helper methods concise (`<= 3` parameters). |
| III. Security & Safe Observability | PASS | Preserves `LogSanitizer.sanitize(...)` in all async error/completion logs and inference error responses. |
| IV. Isolated & Bounded Concurrency | PASS | Preserves `ManagedExecutor` async execution and request-thread header capture (`x-user-id`), while fixing `findRoles` exception boundary. |
| V. Automated Verification Gates | PASS | Must pass `mvn -o clean test-compile`, `ArchitectureLayerTest`, and unit tests (`BiologicalObjectMapperTest`, `GroupedPathwaysPageTest`, `InferenceControllerTest` where `swipl` is not required). |

## Project Structure

### Documentation (this feature)

```text
specs/005-controller-cleanup-lambdas/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
└── contracts/
    └── controller-cleanup-contract.md
```

### Source Code (repository root)

```text
src/
├── main/java/com/biopatternsg/
│   ├── domain/model/
│   │   └── GroupedPathwaysPage.java                         # Add cohesive isEmpty() method
│   └── infrastructure/
│       ├── adapters/in/restcontrollers/
│       │   └── InferenceController.java                     # Fix findRoles try/catch, extract async/error/user helpers, delegate mapping & isEmpty(), remove legacy overload
│       └── mapper/
│           └── BiologicalObjectMapper.java                  # New pure static mapper: BiologicalObject -> BiologicalObjectDTO
└── test/java/com/biopatternsg/
    ├── domain/model/
    │   └── GroupedPathwaysPageTest.java                     # Unit tests for GroupedPathwaysPage.isEmpty()
    ├── infrastructure/mapper/
    │   └── BiologicalObjectMapperTest.java                  # Unit tests for BiologicalObjectMapper.modelToResponse()
    └── infrastructure/adapters/in/restcontrollers/
        └── InferenceControllerTest.java                     # Verify async error handling & endpoints
```

## Complexity Tracking

No constitution violations or exemptions needed.
