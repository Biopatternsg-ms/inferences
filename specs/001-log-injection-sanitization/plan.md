# Implementation Plan: Log Injection Sanitization

**Branch**: `001-log-injection-sanitization` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/001-log-injection-sanitization/spec.md)

**Input**: Feature specification from `/specs/001-log-injection-sanitization/spec.md`

## Summary

Eliminate CWE-117 log injection vulnerabilities across the `inferences` microservice by introducing a pure, framework-free `LogSanitizer` utility in `com.biopatternsg.domain.util` and wrapping all user-supplied and externally sourced values passed to SLF4J log calls across all 14 affected classes (filters, controllers, use cases, and outbound adapters), backed by unit tests and ArchUnit verification.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Quarkus 3.24.2 (`quarkus-arc`, `quarkus-rest`, `quarkus-rest-client-jackson`, `quarkus-mongodb-panache`), SLF4J, Lombok 1.18.34  
**Storage**: MongoDB (via Quarkus Panache; no schema changes required for this feature)  
**Testing**: JUnit 5 (`mvn clean test`, `mvn clean verify`), ArchUnit (`ArchitectureLayerTest`)  
**Target Platform**: Linux container / JVM server  
**Project Type**: Hexagonal microservice (`inferences`)  
**Performance Goals**: Negligible overhead on logging paths (primitive char replacement without regex compilation)  
**Constraints**: Zero external/framework imports in `domain`; full compliance with ArchUnit layer rules and CodeQL `java/log-injection`  
**Scale/Scope**: 1 new domain utility (`LogSanitizer`), 1 new unit test class (`LogSanitizerTest`), and 14 existing classes containing 150 SLF4J log calls (`21` in `InferenceController`, `1` in `InferencesPathFilter`, `73` across 7 use cases, `54` across 5 outbound adapters — note: static literal-only calls remain untouched; all untrusted/dynamic arguments wrapped)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Verification |
|-----------|--------|--------------|
| **I. Hexagonal Architecture & Strict Layer Isolation** | PASS | `LogSanitizer` resides in `com.biopatternsg.domain.util` with zero `application` or `infrastructure` imports; `application` and `infrastructure` may depend on `domain`. |
| **II. Clean Java 21 & Static Pure Mappers** | PASS | `LogSanitizer` is a `public final` stateless utility class with `private` constructor and a `public static` pure, null-safe `sanitize(Object)` method (1 parameter). |
| **III. Security & Safe Observability** | PASS | Directly implements CWE-117 log injection prevention by stripping/neutralizing `\r`, `\n`, and `\t` before logging untrusted or external values. |
| **IV. Isolated & Bounded Concurrency** | PASS | `LogSanitizer.sanitize(Object)` is stateless and thread-safe; no impact on `ManagedExecutor` or `swipl` concurrency boundaries. |
| **V. Automated Verification Gates** | PASS | Verified via `mvn clean compile`, `ArchitectureLayerTest`, `LogSanitizerTest`, and `mvn clean verify`. |

*Post-Design Re-check*: All 5 gates remain PASS after Phase 1 design (`data-model.md`, `contracts/log-sanitizer-contract.md`, `quickstart.md`). No complexity tracking violations.

## Project Structure

### Documentation (this feature)

```text
specs/001-log-injection-sanitization/
├── plan.md              # This file (/speckit-plan command output)
├── research.md          # Phase 0 output (/speckit-plan command)
├── data-model.md        # Phase 1 output (/speckit-plan command)
├── quickstart.md        # Phase 1 output (/speckit-plan command)
├── contracts/           # Phase 1 output (/speckit-plan command)
│   └── log-sanitizer-contract.md
└── tasks.md             # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

```text
src/
├── main/java/com/biopatternsg/
│   ├── domain/
│   │   └── util/
│   │       └── LogSanitizer.java                                  # NEW: pure domain sanitizer
│   ├── application/
│   │   └── usecase/
│   │       ├── FindRolesUseCase.java                              # UPDATE: wrap log args
│   │       ├── GetBiologicalObjectsUseCase.java                   # UPDATE: wrap log args
│   │       ├── InferPathwaysUseCase.java                          # UPDATE: wrap log args
│   │       ├── ManageInferenceUseCase.java                        # UPDATE: wrap log args
│   │       ├── ResetBiologicalObjectsRolesUseCase.java            # UPDATE: wrap log args
│   │       ├── SaveClosingObjectsUseCase.java                     # UPDATE: wrap log args
│   │       └── UpdateBiologicalObjectsUseCase.java                # UPDATE: wrap log args
│   └── infrastructure/
│       ├── filters/
│       │   └── InferencesPathFilter.java                          # UPDATE: wrap log args
│       └── adapters/
│           ├── in/restcontrollers/
│           │   └── InferenceController.java                       # UPDATE: wrap log args
│           └── out/
│               ├── KnowledgeBaseRepositoryAdapter.java            # UPDATE: wrap log args
│               ├── OntologiesRepositoryAdapter.java               # UPDATE: wrap log args
│               ├── PathwayRepositoryAdapter.java                  # UPDATE: wrap log args
│               ├── PubmedIntegrationRepositoryAdapter.java        # UPDATE: wrap log args
│               └── SwiPrologCliExecutorAdapter.java               # UPDATE: wrap log args
└── test/java/
    ├── archtest/
    │   └── ArchitectureLayerTest.java                             # EXISTING: verifies layer rules
    └── com/biopatternsg/domain/util/
        └── LogSanitizerTest.java                                  # NEW: unit tests for LogSanitizer
```

**Structure Decision**: Standard single-service Maven/Quarkus Hexagonal Architecture layout under `src/main/java/com/biopatternsg` and `src/test/java`.

## Complexity Tracking

No constitution violations; no complexity justifications required.
