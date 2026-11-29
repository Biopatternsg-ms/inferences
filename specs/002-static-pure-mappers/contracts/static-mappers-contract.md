# Contract: Static Pure Mapper APIs

**Feature**: `002-static-pure-mappers`  
**Package**: `com.biopatternsg.infrastructure.mapper`

## Common Structural Rules (All Mappers)

1. Class declaration: `public final class <Name>` with zero CDI annotations.
2. Constructor: `private <Name>() { throw new UnsupportedOperationException("Utility class"); }`
3. Methods: All public mapping methods are `public static`, deterministic, and null-safe.
4. Zero multi-line lambdas inside any mapper method.

## 1. `InferenceMapper`

- `public static Inference requestToModel(InferenceRequestDTO dto)`
- `public static InferenceResponseDTO modelToResponse(Inference model)`
- `public static InferenceCollection modelToCollection(Inference model)`
- `public static Inference collectionToModel(InferenceCollection entity)`

## 2. `PathwayMapper`

- `public static PathwayCollection modelToCollection(BiologicalPathway model)`
- `public static List<PathwayCollection> modelToCollectionList(List<BiologicalPathway> models)`
- `public static BiologicalPathway collectionToModel(PathwayCollection entity)`
- `public static List<BiologicalPathway> collectionToModelList(List<PathwayCollection> entities)`
- `public static PathwayEventDocument eventToDocument(PathwayEvent event)`
- `public static PathwayEvent documentToEvent(PathwayEventDocument doc)`
- `public static PathwayObjectDocument objectToDocument(PathwayObject obj)`
- `public static PathwayObject documentToObject(PathwayObjectDocument doc)`
- `public static PathwayEvent kbEventCollectionToModel(KbEventCollection entity)`
- `public static KbObject kbObjectCollectionToModel(KbObjectCollection entity)`
- `public static PathwayInferenceResponseDTO modelToResponse(DynamicExecutionResult result)`
- `public static String formatRoleDisplayType(String role)`

## 3. `GroupedPathwayMapper`

- `public static GroupedPathwayCollection modelToCollection(GroupedPathway model)`
- `public static List<GroupedPathwayCollection> modelToCollectionList(List<GroupedPathway> models)`
- `public static GroupedPathway collectionToModel(GroupedPathwayCollection entity)`
- `public static List<GroupedPathway> collectionToModelList(List<GroupedPathway> entities)` *(for `List<GroupedPathwayCollection>`)*
- `public static GroupedPathwayObjectDocument groupedObjectToDocument(GroupedPathwayObject obj)`
- `public static GroupedPathwayObject documentToGroupedObject(GroupedPathwayObjectDocument doc)`
- `public static GroupedPathwayStepDocument groupedStepToDocument(GroupedPathwayStep step)`
- `public static GroupedPathwayStep documentToGroupedStep(GroupedPathwayStepDocument doc)`
- `public static GroupedPathwayStepEventDocument groupedStepEventToDocument(GroupedPathwayStepEvent ev)`
- `public static GroupedPathwayStepEvent documentToGroupedStepEvent(GroupedPathwayStepEventDocument doc)`
- `public static GroupedPathwayDTO modelToResponse(GroupedPathway model)`
- `public static List<GroupedPathwayDTO> modelToResponseList(List<GroupedPathway> models)`
- `public static GroupedPathwaysResponseDTO modelToResponse(GroupedPathwaysPage pageModel)`
- `public static List<GroupedPathwayDTO> groupPathways(...)` & `toGroupedPathwaysResponseDTO(...)` overloads (pure static)

## 4. `PathwayGraphMapper`

- `public static PathwayGraphCollection modelToCollection(PathwayGraph model)`
- `public static PathwayGraph collectionToModel(PathwayGraphCollection entity)`
- `public static GraphEdgeDocument edgeToDocument(GraphEdge edge)`
- `public static GraphEdge documentToEdge(GraphEdgeDocument doc)`
- `public static PathwayGraphResponseDTO modelToResponse(PathwayGraph graph)`
- `public static PathwayGraphNodeDTO nodeToResponse(PathwayObject node)`
- `public static PathwayGraphEdgeDTO edgeToResponse(GraphEdge edge)`
