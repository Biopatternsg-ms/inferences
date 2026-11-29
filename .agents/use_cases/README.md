# Use Cases Index (`inferences`)

This directory contains the English behavioral specifications, contracts, sequence diagrams, and edge-case documentation for every concrete `*UseCase` in `com.biopatternsg.application.usecase`.

| Use Case | Inbound Port (`domain.port.in`) | Summary |
|---|---|---|
| [ManageInferenceUseCase](ManageInferenceUseCase.md) | `InferenceUseCase` | Creates/updates and queries pipeline inference configurations (`CONFIGURE_INFERENCES`). |
| [FindRolesUseCase](FindRolesUseCase.md) | `FindRoles` | Evaluates biological roles via MeSH (`ontologies`) by `restrictionLevel` (`FIND_ROLES`). |
| [GetBiologicalObjectsUseCase](GetBiologicalObjectsUseCase.md) | `GetBiologicalObjects` | Unifies MeSH roles with `kb_objects` biotypes/synonyms (with `FindRoles` self-healing). |
| [UpdateBiologicalObjectsUseCase](UpdateBiologicalObjectsUseCase.md) | `UpdateBiologicalObjects` | Persists user-edited roles in `kb_objects` and `Inference` (`UPDATE_BIOLOGICAL_OBJECTS`). |
| [ResetBiologicalObjectsRolesUseCase](ResetBiologicalObjectsRolesUseCase.md) | `ResetBiologicalObjectsRoles` | Clears manual role edits, restores default MeSH roles, and resets `UPDATE_BIOLOGICAL_OBJECTS` to `PENDING`. |
| [SaveClosingObjectsUseCase](SaveClosingObjectsUseCase.md) | `SaveClosingObjects` | Persists target closing objects (`SELECT_CLOSING_OBJECTS`) and triggers pathway inference (`INFER_PATHWAYS`). |
| [RunPipelineInferenceUseCase](RunPipelineInferenceUseCase.md) | `RunPipelineInference` | Orchestrates dynamic Prolog execution, bounded DFS traversal, grouping, and graph consolidation. |
| [GeneratePathwaysFromFilesUseCase](GeneratePathwaysFromFilesUseCase.md) | `GeneratePathwaysFromFiles` | Runs legacy file-based SWI-Prolog pathway generation. |
| [GetPathwaysUseCase](GetPathwaysUseCase.md) | `GetPathways` | Queries, filters, enriches, and counts raw inferred biological pathways. |
| [GetGroupedPathwaysUseCase](GetGroupedPathwaysUseCase.md) | `GetGroupedPathways` | Queries paginated/filtered grouped pathways with available filter facets. |
| [SetGroupedPathwayFavoriteUseCase](SetGroupedPathwayFavoriteUseCase.md) | `SetGroupedPathwayFavorite` | Toggles the `favorite` flag on a grouped pathway. |
| [GetPathwayGraphUseCase](GetPathwayGraphUseCase.md) | `GetPathwayGraph` | Retrieves and role-enriches the consolidated pathway graph for a pipeline. |
| [DeletePathwaysUseCase](DeletePathwaysUseCase.md) | `DeletePathways` | Deletes all raw pathways, grouped pathways, and pathway graphs for a pipeline. |
