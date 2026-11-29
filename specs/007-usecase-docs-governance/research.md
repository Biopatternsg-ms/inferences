# Research: English Use Case Documentation and Governance Parity

**Feature**: `007-usecase-docs-governance` | **Date**: 2026-11-29

## Findings & Design Decisions

### 1. Concrete Use Case Inventory (Post-REQ-03)
- **Decision**: Document all 13 concrete `*UseCase.java` classes currently in `src/main/java/com/biopatternsg/application/usecase/`:
  1. `ManageInferenceUseCase` (`InferenceUseCase`)
  2. `FindRolesUseCase` (`FindRoles`)
  3. `GetBiologicalObjectsUseCase` (`GetBiologicalObjects`)
  4. `UpdateBiologicalObjectsUseCase` (`UpdateBiologicalObjects`)
  5. `ResetBiologicalObjectsRolesUseCase` (`ResetBiologicalObjectsRoles`)
  6. `SaveClosingObjectsUseCase` (`SaveClosingObjects`)
  7. `RunPipelineInferenceUseCase` (`RunPipelineInference`)
  8. `GeneratePathwaysFromFilesUseCase` (`GeneratePathwaysFromFiles`)
  9. `GetPathwaysUseCase` (`GetPathways`)
  10. `GetGroupedPathwaysUseCase` (`GetGroupedPathways`)
  11. `SetGroupedPathwayFavoriteUseCase` (`SetGroupedPathwayFavorite`)
  12. `GetPathwayGraphUseCase` (`GetPathwayGraph`)
  13. `DeletePathwaysUseCase` (`DeletePathways`)
- **Rationale**: `InferPathwaysUseCase` was decomposed into 7 focused use cases in feature `003`. Replacing the stale `InferPathwaysUseCase` row in `.agents/architecture.md` Section 5 ensures 100% parity with the codebase.
- **Alternatives Considered**: Keeping `InferPathwaysUseCase` in `architecture.md`. Rejected because it would violate governance parity.

### 2. Governance Test Path Resolution
- **Decision**: Implement `DocumentationGovernanceTest` in `src/test/java/archtest/DocumentationGovernanceTest.java` using `Paths.get("").toAbsolutePath()` (walking up if needed or resolving `src/main/java/com/biopatternsg/application/usecase` and `.agents/use_cases` relative to the service root).
- **Rationale**: Works reliably when Maven Surefire runs from the `services/inferences` module root without requiring external classpath resources.
- **Alternatives Considered**: Hardcoding absolute paths. Rejected for portability across developer machines and CI runners.
