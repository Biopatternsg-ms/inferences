# Implementation Plan: Single-Responsibility Inference and Closing-Objects Use Cases

**Branch**: `008-single-responsibility-usecases` | **Date**: 2026-11-29 | **Spec**: [spec.md](file:///home/yacson/Proyectos/biopatternsg-ms/services/inferences/specs/008-single-responsibility-usecases/spec.md)
**Input**: Feature specification from `specs/008-single-responsibility-usecases/spec.md`

## Summary

Decompose `InferenceUseCase` / `ManageInferenceUseCase` into four single-entry-point inbound ports and use cases (`CreateInference` / `CreateInferenceUseCase`, `GetInferenceByPipelineId` / `GetInferenceByPipelineIdUseCase`, `GetInferenceById` / `GetInferenceByIdUseCase`, `GetAllInferences` / `GetAllInferencesUseCase`), extract `GetClosingObjects` / `GetClosingObjectsUseCase` from `SaveClosingObjects` / `SaveClosingObjectsUseCase`, update `InferenceController` to inject the five dedicated inbound ports, update/split unit tests (`CreateInferenceUseCaseTest`, `InferenceQueryUseCasesTest`, `SaveClosingObjectsUseCaseTest`, `GetClosingObjectsUseCaseTest`, `InferenceControllerTest`), and update `.agents/use_cases/*` + `.agents/architecture.md` so `DocumentationGovernanceTest` and `ArchitectureLayerTest` pass.

## Technical Context

**Language/Version**: Java 21 (Quarkus 3.24.2)  
**Primary Dependencies**: Jakarta CDI (`@ApplicationScoped`), Lombok (`@RequiredArgsConstructor`, `@Slf4j`), `LogSanitizer`  
**Storage**: MongoDB Panache via `InferenceRepository`, HTTP via `ConfigAndControlRepository`  
**Testing**: JUnit 5, Mockito, ArchUnit (`ArchitectureLayerTest`, `DocumentationGovernanceTest`)  
**Target Platform**: Linux / JVM 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)  
**Project Type**: Hexagonal microservice (`inferences`)  
**Constraints**:
- Every new/updated inbound port under `domain.port.in.*` exposes a single `execute(...)` method.
- `<= 3` parameters per method across all new/updated ports and use cases.
- Preserve all REST endpoints, HTTP status codes, and DTO schemas in `InferenceController`.
- Maintain 1:1 parity between concrete `*UseCase.java` files and `.agents/use_cases/<UseCaseName>.md`, `README.md`, and `.agents/architecture.md` (`DocumentationGovernanceTest`).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Compliance | Notes |
| --- | --- | --- |
| I. Hexagonal Architecture & Strict Layer Isolation | PASS | `InferenceController` injects only `domain.port.in.*` interfaces; each `*UseCase` depends only on `domain.*`. |
| II. Clean Java 21 & Static Pure Mappers | PASS | Constructor injection (`private final`), `<= 2` parameters on all split `execute(...)` methods. |
| III. Security & Safe Observability | PASS | Preserves `LogSanitizer.sanitize(...)` in `CreateInferenceUseCase` and `GetClosingObjectsUseCase`. |
| IV. Isolated & Bounded Concurrency | PASS | Preserves `SaveClosingObjectsUseCase` failure/completion step notifications. |
| V. Automated Verification Gates | PASS | Must pass `mvn -o clean test-compile`, `ArchitectureLayerTest`, `DocumentationGovernanceTest`, and all unit tests. |

## Project Structure

### Documentation (this feature)

```text
specs/008-single-responsibility-usecases/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
└── contracts/
    └── single-responsibility-usecases-contract.md
```

### Source Code (repository root)

```text
src/
├── main/java/com/biopatternsg/
│   ├── domain/port/in/
│   │   ├── CreateInference.java                             # New
│   │   ├── GetInferenceByPipelineId.java                    # New
│   │   ├── GetInferenceById.java                            # New
│   │   ├── GetAllInferences.java                            # New
│   │   ├── GetClosingObjects.java                           # New
│   │   ├── SaveClosingObjects.java                          # Remove getClosingObjects(...)
│   │   └── InferenceUseCase.java                            # Remove
│   ├── application/usecase/
│   │   ├── CreateInferenceUseCase.java                      # New (from ManageInferenceUseCase.createInference)
│   │   ├── GetInferenceByPipelineIdUseCase.java             # New
│   │   ├── GetInferenceByIdUseCase.java                     # New
│   │   ├── GetAllInferencesUseCase.java                     # New
│   │   ├── GetClosingObjectsUseCase.java                    # New (from SaveClosingObjectsUseCase.getClosingObjects)
│   │   ├── SaveClosingObjectsUseCase.java                   # Remove getClosingObjects(...)
│   │   └── ManageInferenceUseCase.java                      # Remove
│   └── infrastructure/adapters/in/restcontrollers/
│       └── InferenceController.java                         # Inject 5 new inbound ports
└── test/java/com/biopatternsg/
    └── application/usecase/
        ├── CreateInferenceUseCaseTest.java                  # Replaces ManageInferenceUseCaseTest
        ├── InferenceQueryUseCasesTest.java                  # Tests GetInferenceByPipelineId/ById/All
        ├── GetClosingObjectsUseCaseTest.java                # Extracted from SaveClosingObjectsUseCaseTest
        └── SaveClosingObjectsUseCaseTest.java               # Updated to test execute(...) only
```

## Complexity Tracking

No constitution violations or exemptions needed.
