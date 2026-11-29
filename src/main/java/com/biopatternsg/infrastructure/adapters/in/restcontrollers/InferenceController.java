/*
 * Copyright © 2026 biopatternsg (biopatternsg@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.biopatternsg.infrastructure.adapters.in.restcontrollers;

import com.biopatternsg.domain.model.BiologicalObject;
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.GroupedPathwaysPage;
import com.biopatternsg.domain.model.GroupedPathwaysQuery;
import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.domain.model.PathwayFilterQuery;
import com.biopatternsg.domain.model.PipelineInferenceCommand;
import com.biopatternsg.domain.model.SaveClosingObjectsCommand;
import com.biopatternsg.domain.port.in.DeletePathways;
import com.biopatternsg.domain.port.in.FindRoles;
import com.biopatternsg.domain.port.in.GeneratePathwaysFromFiles;
import com.biopatternsg.domain.port.in.GetBiologicalObjects;
import com.biopatternsg.domain.port.in.GetGroupedPathways;
import com.biopatternsg.domain.port.in.GetPathwayGraph;
import com.biopatternsg.domain.port.in.GetPathways;
import com.biopatternsg.domain.util.LogSanitizer;
import com.biopatternsg.domain.port.in.InferenceUseCase;
import com.biopatternsg.domain.port.in.ResetBiologicalObjectsRoles;
import com.biopatternsg.domain.port.in.RunPipelineInference;
import com.biopatternsg.domain.port.in.SaveClosingObjects;
import com.biopatternsg.domain.port.in.SetGroupedPathwayFavorite;
import com.biopatternsg.domain.port.in.UpdateBiologicalObjects;
import com.biopatternsg.infrastructure.dtos.BiologicalObjectDTO;
import com.biopatternsg.infrastructure.dtos.FindRolesRequestDTO;
import com.biopatternsg.infrastructure.dtos.GroupedPathwaysResponseDTO;
import com.biopatternsg.infrastructure.dtos.InferenceRequestDTO;
import com.biopatternsg.infrastructure.dtos.InferenceResponseDTO;
import com.biopatternsg.infrastructure.dtos.PathwayGraphResponseDTO;
import com.biopatternsg.infrastructure.dtos.PathwayInferenceRequestDTO;
import com.biopatternsg.infrastructure.dtos.PathwayInferenceResponseDTO;
import com.biopatternsg.infrastructure.dtos.SaveClosingObjectsRequestDTO;
import com.biopatternsg.infrastructure.dtos.UpdateBiologicalObjectsRequestDTO;
import com.biopatternsg.infrastructure.mapper.GroupedPathwayMapper;
import com.biopatternsg.infrastructure.mapper.InferenceMapper;
import com.biopatternsg.infrastructure.mapper.PathwayGraphMapper;
import com.biopatternsg.infrastructure.mapper.PathwayMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.context.ManagedExecutor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponses;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
@Path("/inferences")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Inferences", description = "Endpoints for managing pipeline inferences")
public class InferenceController {

    private final InferenceUseCase inferenceUseCase;
    private final RunPipelineInference runPipelineInference;
    private final GeneratePathwaysFromFiles generatePathwaysFromFiles;
    private final GetPathways getPathways;
    private final GetGroupedPathways getGroupedPathways;
    private final SetGroupedPathwayFavorite setGroupedPathwayFavorite;
    private final GetPathwayGraph getPathwayGraph;
    private final DeletePathways deletePathways;
    private final FindRoles findRoles;
    private final GetBiologicalObjects getBiologicalObjects;
    private final UpdateBiologicalObjects updateBiologicalObjects;
    private final ResetBiologicalObjectsRoles resetBiologicalObjectsRoles;
    private final SaveClosingObjects saveClosingObjects;
    private final ManagedExecutor executor;

    @POST
    @Path("/find-roles")
    @Operation(summary = "Find biological roles for aligned objects", description = "Triggers the identification of biological roles using MeSH ontology")
    @APIResponses({
            @APIResponse(
                    responseCode = "202",
                    description = "Find roles process initiated successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = Map.class))
            ),
            @APIResponse(responseCode = "400", description = "Invalid request payload")
    })
    public Response findRoles(@Valid FindRolesRequestDTO requestDTO, @HeaderParam("x-user-id") String userId) {
        int objectsCount = (requestDTO.getAlignedObjects() != null) ? requestDTO.getAlignedObjects().size() : 0;
        log.info("Received request to find roles for pipeline: {} with {} aligned objects",
                LogSanitizer.sanitize(requestDTO.getPipelineId()), objectsCount);
        CompletableFuture.runAsync(() -> {
            findRoles.execute(requestDTO.getPipelineId(), requestDTO.getAlignedObjects(), userId);
            try {
            } catch (Throwable t) {
                log.error("Error executing findRoles asynchronously for pipeline: {}", LogSanitizer.sanitize(requestDTO.getPipelineId()), t);
            }
        }, executor).whenComplete((res, ex) -> {
            if (ex != null) {
                log.error("Unhandled async completion error in findRoles for pipeline: {}", LogSanitizer.sanitize(requestDTO.getPipelineId()), ex);
            }
        });

        return Response.accepted(Map.of(
                "message", "Find roles process initiated",
                "pipelineId", requestDTO.getPipelineId()
        )).build();
    }

    @GET
    @Path("/ping")
    @Operation(summary = "Service ping check", description = "Returns service connectivity status")
    @APIResponse(responseCode = "200", description = "Service is up")
    public Response ping() {
        return Response.ok(Map.of(
                "status", "UP",
                "service", "inferences",
                "timestamp", System.currentTimeMillis()
        )).build();
    }

    @GET
    @Path("/pathways/from-files")
    @Operation(summary = "Generate biological pathways from files", description = "Generates biological pathways from physical Prolog files and writes output/pathways_generated.txt without persisting to MongoDB")
    @APIResponse(responseCode = "200", description = "Generation statistics and output file path")
    public Response generatePathwaysFromFiles() {
        log.info("Received request to generate biological pathways from physical files");
        Map<String, Object> result = generatePathwaysFromFiles.generateFromFiles();
        return Response.ok(result).build();
    }

    @POST
    @Path("/pathways/run")
    @Operation(summary = "Execute production pathway inference from MongoDB knowledge base",
            description = "Loads biological events and objects from kb_events and kb_objects for the specified pipelineId, executes dynamic inference in RAM, and persists generated pathways and graph to MongoDB.")
    @APIResponses({
            @APIResponse(
                    responseCode = "200",
                    description = "Inference completed and persisted successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PathwayInferenceResponseDTO.class))
            ),
            @APIResponse(responseCode = "400", description = "Invalid request or missing pipelineId"),
            @APIResponse(responseCode = "404", description = "Knowledge base events or objects not found for the pipelineId"),
            @APIResponse(responseCode = "500", description = "Internal inference error")
    })
    public Response runPathwayInference(
            @HeaderParam("x-user-id") String headerUser,
            @Valid PathwayInferenceRequestDTO request) {
        if (request == null || request.getPipelineId() == null || request.getPipelineId().isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(PathwayInferenceResponseDTO.builder()
                            .status("ERROR")
                            .message("pipelineId is required")
                            .build())
                    .build();
        }

        String effectiveUser = request.getUser();
        if (effectiveUser == null || effectiveUser.isBlank()) {
            effectiveUser = (headerUser != null && !headerUser.isBlank()) ? headerUser : "anonymous";
        }

        try {
            DynamicExecutionResult result = runPipelineInference.runPipelineInference(
                    new PipelineInferenceCommand(
                            request.getPipelineId(),
                            effectiveUser,
                            request.getRestrictedObjects(),
                            request.getClosingObjects(),
                            request.isSummarizeKb(),
                            request.getMaxDepth()
                    )
            );

            PathwayInferenceResponseDTO response = PathwayMapper.modelToResponse(result);
            return Response.ok(response).build();

        } catch (IllegalArgumentException e) {
            log.warn("Invalid inference request for pipelineId {}: {}",
                    LogSanitizer.sanitize(request.getPipelineId()), LogSanitizer.sanitize(e.getMessage()));
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(PathwayInferenceResponseDTO.builder()
                            .status("ERROR")
                            .pipelineId(request.getPipelineId())
                            .message(e.getMessage())
                            .build())
                    .build();
        } catch (Throwable t) {
            log.error("Error executing production pathway inference for pipelineId: {}", LogSanitizer.sanitize(request.getPipelineId()), t);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(PathwayInferenceResponseDTO.builder()
                            .status("ERROR")
                            .pipelineId(request.getPipelineId())
                            .message("Inference failed: " + t.getMessage())
                            .build())
                    .build();
        }
    }

    @GET
    @Path("/pathway-graphs/{pipelineId}")
    @Operation(summary = "Get consolidated pathway graph by pipelineId",
            description = "Returns the consolidated biological pathway graph (nodes with formatted biological types and edges with pathway frequencies) from pathway_graphs for the specified pipelineId")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Pathway graph found",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PathwayGraphResponseDTO.class))),
            @APIResponse(responseCode = "404", description = "Pathway graph not found for pipelineId")
    })
    public Response getPathwayGraphByPipelineId(@PathParam("pipelineId") String pipelineId) {
        log.info("Fetching pathway graph from pathway_graphs for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
        return getPathwayGraph.getPathwayGraph(pipelineId)
                .map(PathwayGraphMapper::modelToResponse)
                .map(dto -> Response.ok(dto).build())
                .orElse(Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("status", "NOT_FOUND", "message", "Pathway graph not found for pipelineId: " + pipelineId))
                        .build());
    }

    @GET
    @Path("/pathways/{pipelineId}/graph")
    @Operation(summary = "Get consolidated pathway graph for pipeline",
            description = "Returns the consolidated biological pathway graph (nodes and edges with pathway frequencies) for the specified pipelineId")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Pathway graph found",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PathwayGraphResponseDTO.class))),
            @APIResponse(responseCode = "404", description = "Pathway graph not found for pipelineId")
    })
    public Response getPathwayGraph(@PathParam("pipelineId") String pipelineId) {
        return getPathwayGraphByPipelineId(pipelineId);
    }

    @GET
    @Path("/pathways/{pipelineId}/grouped")
    @Operation(summary = "Get biological pathways grouped by identical ordered object sequences",
            description = "Retrieves pre-generated biological pathways grouped by identical length and ordered sequence of objects across steps, with backend pagination and filtering")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Grouped biological pathways",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = GroupedPathwaysResponseDTO.class))),
            @APIResponse(responseCode = "404", description = "No pathways found for pipelineId")
    })
    public Response getGroupedPathways(
            @PathParam("pipelineId") String pipelineId,
            @QueryParam("startObject") String startObject,
            @QueryParam("endObject") String endObject,
            @QueryParam("containsObject") String containsObject,
            @QueryParam("length") Integer length,
            @QueryParam("search") String search,
            @QueryParam("favorite") Boolean favorite,
            @QueryParam("page") @DefaultValue("0") int page,
            @QueryParam("size") @DefaultValue("50") int size) {
        log.info("Fetching grouped pathways for pipelineId: {}, page: {}, size: {}, length: {}, search: {}, favorite: {}, startObject: {}, endObject: {}, containsObject: {}",
                LogSanitizer.sanitize(pipelineId), page, size, LogSanitizer.sanitize(length),
                LogSanitizer.sanitize(search), LogSanitizer.sanitize(favorite),
                LogSanitizer.sanitize(startObject), LogSanitizer.sanitize(endObject), LogSanitizer.sanitize(containsObject));

        GroupedPathwaysPage pageModel = getGroupedPathways.getGroupedPathways(
                new GroupedPathwaysQuery(
                        pipelineId, startObject, endObject, containsObject, length, search, favorite, page, size
                ));

        boolean hasNoDataAtAll = pageModel == null || (
                pageModel.getTotalRawPathways() == 0
                && pageModel.getTotalGroups() == 0
                && (pageModel.getAvailableLengths() == null || pageModel.getAvailableLengths().isEmpty())
                && (pageModel.getGroups() == null || pageModel.getGroups().isEmpty()));

        if (hasNoDataAtAll) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("status", "NOT_FOUND", "message", "No pathways found for pipelineId: " + pipelineId))
                    .build();
        }

        GroupedPathwaysResponseDTO response = GroupedPathwayMapper.modelToResponse(pageModel);
        return Response.ok(response).build();
    }

    public Response getGroupedPathways(
            String pipelineId,
            String startObject,
            String endObject,
            String containsObject,
            int page,
            int size) {
        return getGroupedPathways(pipelineId, startObject, endObject, containsObject, null, null, null, page, size);
    }

    @PUT
    @Path("/pathways/{pipelineId}/grouped/{groupId}/favorite")
    @Operation(summary = "Set favorite status for a grouped pathway",
            description = "Updates the favorite boolean flag for a specific grouped pathway identified by pipelineId and groupId")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Favorite status updated successfully"),
            @APIResponse(responseCode = "404", description = "Grouped pathway not found for pipelineId and groupId")
    })
    public Response setGroupedPathwayFavorite(
            @PathParam("pipelineId") String pipelineId,
            @PathParam("groupId") String groupId,
            @QueryParam("favorite") @DefaultValue("true") boolean favorite) {
        log.info("Setting favorite={} for pipelineId: {}, groupId: {}",
                favorite, LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(groupId));
        boolean updated = setGroupedPathwayFavorite.setGroupedPathwayFavorite(pipelineId, groupId, favorite);
        if (!updated) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("status", "NOT_FOUND", "message", "Grouped pathway not found for pipelineId: " + pipelineId + " and groupId: " + groupId))
                    .build();
        }
        return Response.ok(Map.of("status", "SUCCESS", "pipelineId", pipelineId, "groupId", groupId, "favorite", favorite))
                .build();
    }

    @GET
    @Path("/pathways/{pipelineId}")
    @Operation(summary = "Get paginated biological pathways for pipeline",
            description = "Retrieves paginated biological pathways with optional filtering by startObject, endObject, and containsObject")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "List of biological pathways",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(type = SchemaType.ARRAY, implementation = BiologicalPathway.class))),
            @APIResponse(responseCode = "404", description = "No pathways found for pipelineId")
    })
    public Response getPathways(
            @PathParam("pipelineId") String pipelineId,
            @QueryParam("startObject") String startObject,
            @QueryParam("endObject") String endObject,
            @QueryParam("containsObject") String containsObject,
            @QueryParam("page") @DefaultValue("0") int page,
            @QueryParam("size") @DefaultValue("50") int size) {
        log.info("Fetching pathways for pipelineId: {}, page: {}, size: {}, startObject: {}, endObject: {}, containsObject: {}",
                LogSanitizer.sanitize(pipelineId), page, size,
                LogSanitizer.sanitize(startObject), LogSanitizer.sanitize(endObject), LogSanitizer.sanitize(containsObject));

        long total = getPathways.countPathways(pipelineId);
        List<BiologicalPathway> pathways = getPathways.getPathways(
                new PathwayFilterQuery(pipelineId, startObject, endObject, containsObject, page, size));

        return Response.ok(pathways)
                .header("X-Total-Count", total)
                .header("X-Page", page)
                .header("X-Page-Size", size)
                .build();
    }

    @DELETE
    @Path("/pathways/{pipelineId}")
    @Operation(summary = "Delete pathways and graph for pipeline",
            description = "Deletes all biological pathways and the consolidated graph associated with the specified pipelineId")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Pathways and graph deleted successfully"),
            @APIResponse(responseCode = "500", description = "Internal error deleting pathways")
    })
    public Response deletePathways(@PathParam("pipelineId") String pipelineId) {
        log.info("Deleting pathways and graph for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
        long deletedCount = deletePathways.deletePathways(pipelineId);
        return Response.ok(Map.of(
                "status", "SUCCESS",
                "pipelineId", pipelineId,
                "deletedPathwaysCount", deletedCount
        )).build();
    }


    @POST
    @Operation(summary = "Save inference configuration", description = "Persists or updates inference restriction level for a pipeline in MongoDB")
    @APIResponses({
            @APIResponse(
                    responseCode = "201",
                    description = "Inference configuration saved successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = InferenceResponseDTO.class))
            ),
            @APIResponse(responseCode = "400", description = "Invalid request payload")
    })
    public Response createInference(@Valid InferenceRequestDTO requestDTO, @HeaderParam("x-user-id") String userId) {
        log.info("Received request to save inference configuration for pipeline: {}", LogSanitizer.sanitize(requestDTO.getPipelineId()));
        Inference domainModel = InferenceMapper.requestToModel(requestDTO);
        Inference saved = inferenceUseCase.createInference(domainModel, userId);
        InferenceResponseDTO responseDTO = InferenceMapper.modelToResponse(saved);
        return Response.created(URI.create("/inferences/" + responseDTO.getId())).entity(responseDTO).build();
    }

    @GET
    @Path("/pipeline/{pipelineId}")
    @Operation(summary = "Get inference configuration by pipelineId", description = "Retrieves the inference configuration associated with a pipeline")
    @APIResponses({
            @APIResponse(
                    responseCode = "200",
                    description = "Inference configuration found",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = InferenceResponseDTO.class))
            ),
            @APIResponse(responseCode = "404", description = "Inference configuration not found")
    })
    public Response getByPipelineId(@PathParam("pipelineId") String pipelineId) {
        return inferenceUseCase.getByPipelineId(pipelineId)
                .map(InferenceMapper::modelToResponse)
                .map(dto -> Response.ok(dto).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    @GET
    @Operation(summary = "List all inferences", description = "Retrieves all inference records stored in MongoDB")
    @APIResponse(
            responseCode = "200",
            description = "List of inferences",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(type = SchemaType.ARRAY, implementation = InferenceResponseDTO.class))
    )
    public Response getAllInferences() {
        List<InferenceResponseDTO> list = inferenceUseCase.getAllInferences().stream()
                .map(InferenceMapper::modelToResponse)
                .toList();
        return Response.ok(list).build();
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Get inference by ID", description = "Retrieves a specific inference record by its MongoDB ID")
    @APIResponses({
            @APIResponse(
                    responseCode = "200",
                    description = "Inference found",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = InferenceResponseDTO.class))
            ),
            @APIResponse(responseCode = "404", description = "Inference not found")
    })
    public Response getInferenceById(@PathParam("id") String id) {
        return inferenceUseCase.getInferenceById(id)
                .map(InferenceMapper::modelToResponse)
                .map(dto -> Response.ok(dto).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    @GET
    @Path("/biological-objects/{pipelineId}")
    @Operation(summary = "Get biological objects with unified roles", description = "Retrieves evaluated biological objects with unified MeSH roles and biotypes")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Biological objects retrieved successfully"),
            @APIResponse(responseCode = "404", description = "Inference configuration not found")
    })
    public Response getBiologicalObjects(@PathParam("pipelineId") String pipelineId) {
        log.info("Received request to get biological objects for pipeline: {}", LogSanitizer.sanitize(pipelineId));
        List<BiologicalObject> domainList = getBiologicalObjects.execute(pipelineId);
        List<BiologicalObjectDTO> dtos = domainList.stream()
                .map(bo -> new BiologicalObjectDTO(
                        bo.name(),
                        bo.synonyms(),
                        bo.biotypes(),
                        bo.meshRoles(),
                        bo.roles()
                ))
                .toList();
        return Response.ok(dtos).build();
    }

    @PUT
    @Path("/biological-objects/{pipelineId}")
    @Operation(summary = "Update biological objects roles", description = "Persists edited roles to kb_objects asynchronously and completes the UPDATE_BIOLOGICAL_OBJECTS step")
    @APIResponses({
            @APIResponse(
                    responseCode = "202",
                    description = "Update biological objects roles process initiated successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = Map.class))
            ),
            @APIResponse(responseCode = "400", description = "Invalid request payload")
    })
    public Response updateBiologicalObjects(
            @PathParam("pipelineId") String pipelineId,
            @Valid UpdateBiologicalObjectsRequestDTO requestDTO,
            @HeaderParam("x-user-id") String userId
    ) {
        log.info("Received request to update biological objects roles for pipeline: {}", LogSanitizer.sanitize(pipelineId));
        if (requestDTO == null || requestDTO.roles() == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("message", "Payload with roles map is required"))
                    .build();
        }
        CompletableFuture.runAsync(() -> {
            try {
                updateBiologicalObjects.execute(pipelineId, requestDTO.roles(), userId);
            } catch (Throwable t) {
                log.error("Error executing updateBiologicalObjects asynchronously for pipeline: {}", LogSanitizer.sanitize(pipelineId), t);
            }
        }, executor).whenComplete((res, ex) -> {
            if (ex != null) {
                log.error("Unhandled async completion error in updateBiologicalObjects for pipeline: {}", LogSanitizer.sanitize(pipelineId), ex);
            }
        });

        return Response.accepted(Map.of(
                "message", "Update biological objects roles initiated",
                "pipelineId", pipelineId
        )).build();
    }

    @DELETE
    @Path("/biological-objects/{pipelineId}/roles")
    @Operation(summary = "Reset biological objects roles", description = "Resets biological objects roles back to the initial biotypes and MeSH evaluation")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Biological objects roles reset successfully")
    })
    public Response resetBiologicalObjectsRoles(
            @PathParam("pipelineId") String pipelineId,
            @HeaderParam("x-user-id") String userId
    ) {
        log.info("Received request to reset biological objects roles for pipeline: {}", LogSanitizer.sanitize(pipelineId));
        resetBiologicalObjectsRoles.execute(pipelineId, userId);
        return Response.ok(Map.of("message", "Biological objects roles reset successfully", "pipelineId", pipelineId)).build();
    }

    @GET
    @Path("/closing-objects/{pipelineId}")
    @Operation(summary = "Get configured closing objects for pipeline", description = "Retrieves previously saved target closing objects for the pipeline")
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Closing objects retrieved successfully")
    })
    public Response getClosingObjects(@PathParam("pipelineId") String pipelineId) {
        log.info("Received request to get closing objects for pipeline: {}", LogSanitizer.sanitize(pipelineId));
        List<String> closingObjects = saveClosingObjects.getClosingObjects(pipelineId);
        return Response.ok(Map.of(
                "pipelineId", pipelineId,
                "closingObjects", closingObjects != null ? closingObjects : List.of()
        )).build();
    }

    @POST
    @Path("/closing-objects/{pipelineId}")
    @Operation(summary = "Save closing objects and trigger pathway inference",
            description = "Asynchronously saves selected target closing objects and triggers pathway inference.")
    @APIResponses({
            @APIResponse(
                    responseCode = "202",
                    description = "Pathway inference process initiated successfully",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = Map.class))
            ),
            @APIResponse(responseCode = "400", description = "Invalid request payload")
    })
    public Response saveClosingObjects(
            @PathParam("pipelineId") String pipelineId,
            SaveClosingObjectsRequestDTO requestDTO,
            @HeaderParam("x-user-id") String userId
    ) {
        log.info("Received request to save closing objects and trigger inference for pipeline: {}", LogSanitizer.sanitize(pipelineId));
        if (pipelineId == null || pipelineId.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("message", "Path parameter 'pipelineId' is required"))
                    .build();
        }

        List<String> closingObjects = (requestDTO != null && requestDTO.closingObjects() != null)
                ? requestDTO.closingObjects()
                : List.of();
        Boolean summarize = requestDTO != null ? requestDTO.summarizeKb() : null;
        Integer maxDepth = requestDTO != null ? requestDTO.maxDepth() : null;

        CompletableFuture.runAsync(() -> {
            try {
                saveClosingObjects.execute(new SaveClosingObjectsCommand(pipelineId, closingObjects, summarize, maxDepth, userId));
            } catch (Throwable t) {
                log.error("Error executing saveClosingObjects asynchronously for pipeline: {}", LogSanitizer.sanitize(pipelineId), t);
            }
        }, executor).whenComplete((res, ex) -> {
            if (ex != null) {
                log.error("Unhandled async completion error in saveClosingObjects for pipeline: {}", LogSanitizer.sanitize(pipelineId), ex);
            }
        });

        return Response.accepted(Map.of(
                "message", "Pathway inference process initiated",
                "pipelineId", pipelineId
        )).build();
    }
}
