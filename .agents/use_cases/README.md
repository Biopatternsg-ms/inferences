# Use Cases Index (`inferences`)

This directory contains the English behavioral specifications, contracts, sequence diagrams, and edge-case documentation for every concrete `*UseCase` in `com.biopatternsg.application.usecase`.

| Use Case | Inbound Port (`domain.port.in`) | Summary |
|---|---|---|
| [CreateInferenceUseCase](CreateInferenceUseCase.md) | `CreateInference` | Creates/updates pipeline inference configurations (`CONFIGURE_INFERENCES`). |
| [GetInferenceByPipelineIdUseCase](GetInferenceByPipelineIdUseCase.md) | `GetInferenceByPipelineId` | Retrieves an inference configuration by `pipelineId`. |
| [GetInferenceByIdUseCase](GetInferenceByIdUseCase.md) | `GetInferenceById` | Retrieves an inference configuration by its document ID. |
| [GetAllInferencesUseCase](GetAllInferencesUseCase.md) | `GetAllInferences` | Lists all persisted inference configurations. |
| [SaveClosingObjectsUseCase](SaveClosingObjectsUseCase.md) | `SaveClosingObjects` | Persists target closing objects (`SELECT_CLOSING_OBJECTS`) and triggers pathway inference (`INFER_PATHWAYS`). |
| [GetClosingObjectsUseCase](GetClosingObjectsUseCase.md) | `GetClosingObjects` | Retrieves saved closing objects filtered against curated `kb_objects` with active roles (`confirmedRoles` / `meshRoles`). |
| [RunPipelineInferenceUseCase](RunPipelineInferenceUseCase.md) | `RunPipelineInference` | Orchestrates dynamic Prolog execution, bounded DFS traversal, grouping, and graph consolidation. |
| [GeneratePathwaysFromFilesUseCase](GeneratePathwaysFromFilesUseCase.md) | `GeneratePathwaysFromFiles` | Runs legacy file-based SWI-Prolog pathway generation. |
| [GetPathwaysUseCase](GetPathwaysUseCase.md) | `GetPathways` | Queries, filters, enriches, and counts raw inferred biological pathways. |
| [GetGroupedPathwaysUseCase](GetGroupedPathwaysUseCase.md) | `GetGroupedPathways` | Queries paginated/filtered grouped pathways with available filter facets. |
| [SetGroupedPathwayFavoriteUseCase](SetGroupedPathwayFavoriteUseCase.md) | `SetGroupedPathwayFavorite` | Toggles the `favorite` flag on a grouped pathway. |
| [GetPathwayGraphUseCase](GetPathwayGraphUseCase.md) | `GetPathwayGraph` | Retrieves and role-enriches the consolidated pathway graph for a pipeline. |
| [DeletePathwaysUseCase](DeletePathwaysUseCase.md) | `DeletePathways` | Deletes all raw pathways, grouped pathways, and pathway graphs for a pipeline. |
