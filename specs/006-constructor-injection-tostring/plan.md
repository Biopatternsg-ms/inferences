# Implementation Plan: Immutable Constructor Injection and Explicit String Representations

**Branch**: `006-constructor-injection-tostring` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/006-constructor-injection-tostring/spec.md)
**Input**: Feature specification from `specs/006-constructor-injection-tostring/spec.md`

## Summary

Audit and verify `private final` constructor injection across all outbound adapters (`ConfigAndControlRepositoryAdapter`, `OntologiesRepositoryAdapter`, `PubmedIntegrationRepositoryAdapter`, `SwiPrologCliExecutorAdapter`, `PrologExecutionAdapter`, `PathwayRepositoryAdapter`, `InferenceRepositoryAdapter`, `KnowledgeBaseRepositoryAdapter`), add explicit `@Inject` on `SwiPrologCliExecutorAdapter`'s constructor if helpful for CDI clarity, and add Lombok `@ToString` to `domain.model.Inference` and the 8 DTO classes (`FindRolesRequestDTO`, `InferenceRequestDTO`, `InferenceResponseDTO`, `PathwayGraphEdgeDTO`, `PathwayGraphNodeDTO`, `PathwayGraphResponseDTO`, `PathwayInferenceRequestDTO`, `PathwayInferenceResponseDTO`) so every class in `domain.model.*` and `infrastructure.dtos.*` defines an explicit `toString()`.

## Technical Context

**Language/Version**: Java 21 (Quarkus 3.24.2)  
**Primary Dependencies**: Lombok (`@ToString`), Jakarta Inject (`@Inject`), MicroProfile Config (`@ConfigProperty`), MicroProfile REST Client (`@RestClient`)  
**Storage**: MongoDB Panache (unchanged)  
**Testing**: JUnit 5, Mockito, ArchUnit (`ArchitectureLayerTest`)  
**Target Platform**: Linux / JVM 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)  
**Project Type**: Hexagonal microservice (`inferences`)  
**Constraints**:
- Preserve JSON serialization/deserialization compatibility across all 8 DTOs and MongoDB mapping for `Inference`.
- Zero mutable field injection in outbound adapters or use cases.
- Every class in `domain.model.*` and `infrastructure.dtos.*` must define an explicit `toString()` (via `record`, `@ToString`, or `@Data`).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Compliance | Notes |
| --- | --- | --- |
| I. Hexagonal Architecture & Strict Layer Isolation | PASS | `Inference` uses only Lombok `@ToString` (`domain` stays framework-free); outbound adapters use constructor injection behind outbound ports. |
| II. Clean Java 21 & Static Pure Mappers | PASS | Satisfies constructor injection (`private final`) and explicit `toString()` rules across all models and DTOs. |
| III. Security & Safe Observability | PASS | Explicit `toString()` avoids `Object@hash` logs; no sensitive fields exist in `Inference` or the 8 DTOs (`@ToString.Exclude` available if added later). |
| IV. Isolated & Bounded Concurrency | PASS | No concurrency behavior altered. |
| V. Automated Verification Gates | PASS | Must pass `mvn -o clean test-compile`, `ArchitectureLayerTest`, and unit tests (`ExplicitToStringTest`, `PubmedIntegrationRepositoryAdapterTest`, etc.). |

## Project Structure

### Documentation (this feature)

```text
specs/006-constructor-injection-tostring/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
└── contracts/
    └── tostring-and-injection-contract.md
```

### Source Code (repository root)

```text
src/
├── main/java/com/biopatternsg/
│   ├── domain/model/
│   │   └── Inference.java                                   # Add @ToString
│   └── infrastructure/
│       ├── adapters/out/
│       │   ├── ConfigAndControlRepositoryAdapter.java       # Verify constructor injection
│       │   ├── OntologiesRepositoryAdapter.java             # Verify constructor injection
│       │   ├── PubmedIntegrationRepositoryAdapter.java      # Verify constructor injection
│       │   └── SwiPrologCliExecutorAdapter.java             # Add @Inject on constructor / verify
│       └── dtos/
│           ├── FindRolesRequestDTO.java                     # Add @ToString
│           ├── InferenceRequestDTO.java                     # Add @ToString
│           ├── InferenceResponseDTO.java                    # Add @ToString
│           ├── PathwayGraphEdgeDTO.java                     # Add @ToString
│           ├── PathwayGraphNodeDTO.java                     # Add @ToString
│           ├── PathwayGraphResponseDTO.java                 # Add @ToString
│           ├── PathwayInferenceRequestDTO.java              # Add @ToString
│           └── PathwayInferenceResponseDTO.java             # Add @ToString
└── test/java/com/biopatternsg/
    └── domain/model/
        └── ExplicitToStringTest.java                        # Verify explicit toString() on Inference & all 8 DTOs
```

## Complexity Tracking

No constitution violations or exemptions needed.
