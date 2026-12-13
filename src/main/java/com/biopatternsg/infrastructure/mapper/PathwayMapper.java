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
package com.biopatternsg.infrastructure.mapper;

import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.infrastructure.dtos.PathwayInferenceResponseDTO;
import com.biopatternsg.infrastructure.mongo.KbEventCollection;
import com.biopatternsg.infrastructure.mongo.KbObjectCollection;
import com.biopatternsg.infrastructure.mongo.PathwayCollection;
import com.biopatternsg.infrastructure.mongo.PathwayEventDocument;
import com.biopatternsg.infrastructure.mongo.PathwayObjectDocument;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Stateless pure utility mapper for raw {@link BiologicalPathway}, {@link PathwayEvent},
 * {@link PathwayObject}, KB collections, and {@link DynamicExecutionResult}.
 */
public final class PathwayMapper {

    private PathwayMapper() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static PathwayCollection modelToCollection(BiologicalPathway model) {
        if (model == null) {
            return null;
        }
        PathwayCollection entity = new PathwayCollection();
        if (model.getId() != null && ObjectId.isValid(model.getId())) {
            entity.id = new ObjectId(model.getId());
        }
        entity.setPipelineId(model.getPipelineId());
        entity.setUser(model.getUser());
        entity.setRawPattern(model.getRawPattern());
        entity.setLength(model.getLength());
        entity.setStartObject(model.getStartObject());
        entity.setEndObject(model.getEndObject());

        if (model.getEvents() != null) {
            entity.setEvents(model.getEvents().stream()
                    .map(PathwayMapper::eventToDocument)
                    .toList());
        }

        if (model.getObjects() != null) {
            entity.setObjects(model.getObjects().stream()
                    .map(PathwayMapper::objectToDocument)
                    .toList());
        }

        entity.setCreatedAt(Instant.now());
        return entity;
    }

    public static List<PathwayCollection> modelToCollectionList(List<BiologicalPathway> models) {
        if (models == null || models.isEmpty()) {
            return List.of();
        }
        return models.stream().map(PathwayMapper::modelToCollection).toList();
    }

    public static BiologicalPathway collectionToModel(PathwayCollection entity) {
        if (entity == null) {
            return null;
        }
        List<PathwayEvent> events = entity.getEvents() != null
                ? entity.getEvents().stream().map(PathwayMapper::documentToEvent).toList()
                : new ArrayList<>();

        List<PathwayObject> objects = entity.getObjects() != null
                ? entity.getObjects().stream().map(PathwayMapper::documentToObject).toList()
                : new ArrayList<>();

        return BiologicalPathway.builder()
                .id(entity.id != null ? entity.id.toHexString() : null)
                .pipelineId(entity.getPipelineId())
                .user(entity.getUser())
                .rawPattern(entity.getRawPattern())
                .length(entity.getLength())
                .startObject(entity.getStartObject())
                .endObject(entity.getEndObject())
                .events(events)
                .objects(objects)
                .build();
    }

    public static List<BiologicalPathway> collectionToModelList(List<PathwayCollection> entities) {
        if (entities == null || entities.isEmpty()) {
            return List.of();
        }
        return entities.stream().map(PathwayMapper::collectionToModel).toList();
    }

    public static PathwayEventDocument eventToDocument(PathwayEvent event) {
        if (event == null) {
            return null;
        }
        return PathwayEventDocument.builder()
                .id(event.getId())
                .first(event.getFirst())
                .relation(event.getRelation())
                .second(event.getSecond())
                .position(event.getPosition())
                .build();
    }

    public static PathwayEvent documentToEvent(PathwayEventDocument doc) {
        if (doc == null) {
            return null;
        }
        return PathwayEvent.builder()
                .id(doc.getId())
                .first(doc.getFirst())
                .relation(doc.getRelation())
                .second(doc.getSecond())
                .position(doc.getPosition())
                .build();
    }

    public static PathwayObjectDocument objectToDocument(PathwayObject obj) {
        if (obj == null) {
            return null;
        }
        return PathwayObjectDocument.builder()
                .name(obj.getName())
                .role(obj.getRole())
                .build();
    }

    public static PathwayObject documentToObject(PathwayObjectDocument doc) {
        if (doc == null) {
            return null;
        }
        return PathwayObject.builder()
                .name(doc.getName())
                .role(doc.getRole())
                .build();
    }

    public static PathwayEvent kbEventCollectionToModel(KbEventCollection entity) {
        if (entity == null) {
            return null;
        }
        return PathwayEvent.builder()
                .id(entity.id != null ? entity.id.toHexString() : null)
                .first(entity.getFirst())
                .relation(entity.getRelation())
                .second(entity.getSecond())
                .position(null)
                .pubmedIds(entity.getPubmedIds() != null ? new ArrayList<>(entity.getPubmedIds()) : new ArrayList<>())
                .build();
    }

    public static KbObject kbObjectCollectionToModel(KbObjectCollection entity) {
        if (entity == null) {
            return null;
        }
        return KbObject.builder()
                .pipelineId(entity.getPipelineId())
                .name(entity.getName())
                .synonyms(entity.getSynonyms() != null ? entity.getSynonyms() : new ArrayList<>())
                .biotypes(entity.getBiotypes() != null ? entity.getBiotypes() : new ArrayList<>())
                .meshRoles(entity.getMeshRoles() != null ? entity.getMeshRoles() : new ArrayList<>())
                .confirmedRoles(entity.getConfirmedRoles() != null ? entity.getConfirmedRoles() : new ArrayList<>())
                .build();
    }

    public static PathwayInferenceResponseDTO modelToResponse(DynamicExecutionResult result) {
        if (result == null) {
            return null;
        }
        int nodesCount = result.getGraph() != null && result.getGraph().getNodes() != null
                ? result.getGraph().getNodes().size()
                : 0;
        int edgesCount = result.getGraph() != null && result.getGraph().getEdges() != null
                ? result.getGraph().getEdges().size()
                : 0;

        return PathwayInferenceResponseDTO.builder()
                .status("SUCCESS")
                .pipelineId(result.getPipelineId())
                .user(result.getUser())
                .generatedPathwaysCount(result.getGeneratedPathwaysCount())
                .uniqueNodesCount(nodesCount)
                .uniqueEdgesCount(edgesCount)
                .executionTimeMs(result.getExecutionTimeMs())
                .build();
    }

    public static String formatRoleDisplayType(String role) {
        if (role == null || role.isBlank()) {
            return "Protein";
        }
        String normalized = role.toLowerCase().trim().replace("-", "_").replace(" ", "_");
        return switch (normalized) {
            case "protein" -> "Protein";
            case "gene" -> "Gene";
            case "enzyme" -> "Enzyme";
            case "receptor" -> "Receptor";
            case "ligand" -> "Ligand";
            case "transcription_factor", "tf" -> "Transcription Factor";
            case "adaptor_protein" -> "Adaptor Protein";
            case "disease" -> "Disease";
            case "variant" -> "Variant";
            default -> {
                String[] parts = normalized.split("_");
                StringBuilder sb = new StringBuilder();
                for (String p : parts) {
                    if (!p.isEmpty()) {
                        if (sb.length() > 0) sb.append(" ");
                        sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
                    }
                }
                yield sb.isEmpty() ? "Protein" : sb.toString();
            }
        };
    }
}
