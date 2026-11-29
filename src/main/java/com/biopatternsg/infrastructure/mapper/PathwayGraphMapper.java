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

import com.biopatternsg.domain.model.GraphEdge;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.infrastructure.dtos.PathwayGraphEdgeDTO;
import com.biopatternsg.infrastructure.dtos.PathwayGraphNodeDTO;
import com.biopatternsg.infrastructure.dtos.PathwayGraphResponseDTO;
import com.biopatternsg.infrastructure.mongo.GraphEdgeDocument;
import com.biopatternsg.infrastructure.mongo.PathwayGraphCollection;

import java.time.Instant;
import java.util.List;

/**
 * Stateless pure utility mapper for {@link PathwayGraph} and {@link GraphEdge} conversions.
 */
public final class PathwayGraphMapper {

    private PathwayGraphMapper() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static PathwayGraphCollection modelToCollection(PathwayGraph model) {
        if (model == null) {
            return null;
        }
        PathwayGraphCollection entity = new PathwayGraphCollection();
        entity.setPipelineId(model.getPipelineId());
        entity.setUser(model.getUser());
        entity.setTotalPathways(model.getTotalPathways());
        entity.setExecutionTimeMs(model.getExecutionTimeMs());

        if (model.getNodes() != null) {
            entity.setNodes(model.getNodes().stream()
                    .map(PathwayMapper::objectToDocument)
                    .toList());
        }

        if (model.getEdges() != null) {
            entity.setEdges(model.getEdges().stream()
                    .map(PathwayGraphMapper::edgeToDocument)
                    .toList());
        }

        entity.setCreatedAt(Instant.now());
        return entity;
    }

    public static PathwayGraph collectionToModel(PathwayGraphCollection entity) {
        if (entity == null) {
            return null;
        }
        List<PathwayObject> nodes = entity.getNodes() != null
                ? entity.getNodes().stream().map(PathwayMapper::documentToObject).toList()
                : List.of();

        List<GraphEdge> edges = entity.getEdges() != null
                ? entity.getEdges().stream().map(PathwayGraphMapper::documentToEdge).toList()
                : List.of();

        return PathwayGraph.builder()
                .pipelineId(entity.getPipelineId())
                .user(entity.getUser())
                .totalPathways(entity.getTotalPathways())
                .executionTimeMs(entity.getExecutionTimeMs())
                .nodes(nodes)
                .edges(edges)
                .build();
    }

    public static GraphEdgeDocument edgeToDocument(GraphEdge edge) {
        if (edge == null) {
            return null;
        }
        return GraphEdgeDocument.builder()
                .first(edge.getFirst())
                .relation(edge.getRelation())
                .second(edge.getSecond())
                .pathwayCount(edge.getPathwayCount())
                .build();
    }

    public static GraphEdge documentToEdge(GraphEdgeDocument doc) {
        if (doc == null) {
            return null;
        }
        return GraphEdge.builder()
                .first(doc.getFirst())
                .relation(doc.getRelation())
                .second(doc.getSecond())
                .pathwayCount(doc.getPathwayCount())
                .build();
    }

    public static PathwayGraphResponseDTO modelToResponse(PathwayGraph graph) {
        if (graph == null) {
            return null;
        }
        List<PathwayGraphNodeDTO> nodeDTOs = graph.getNodes() != null
                ? graph.getNodes().stream().map(PathwayGraphMapper::nodeToResponse).toList()
                : List.of();

        List<PathwayGraphEdgeDTO> edgeDTOs = graph.getEdges() != null
                ? graph.getEdges().stream().map(PathwayGraphMapper::edgeToResponse).toList()
                : List.of();

        return PathwayGraphResponseDTO.builder()
                .pipelineId(graph.getPipelineId())
                .user(graph.getUser())
                .totalPathways(graph.getTotalPathways())
                .executionTimeMs(graph.getExecutionTimeMs())
                .nodes(nodeDTOs)
                .edges(edgeDTOs)
                .build();
    }

    public static PathwayGraphNodeDTO nodeToResponse(PathwayObject node) {
        if (node == null) {
            return null;
        }
        String rawRole = node.getRole() != null && !node.getRole().isBlank() ? node.getRole() : "protein";
        return PathwayGraphNodeDTO.builder()
                .name(node.getName())
                .role(rawRole)
                .type(PathwayMapper.formatRoleDisplayType(rawRole))
                .build();
    }

    public static PathwayGraphEdgeDTO edgeToResponse(GraphEdge edge) {
        if (edge == null) {
            return null;
        }
        return PathwayGraphEdgeDTO.builder()
                .first(edge.getFirst())
                .relation(edge.getRelation())
                .second(edge.getSecond())
                .object1(edge.getFirst())
                .interaction(edge.getRelation())
                .object2(edge.getSecond())
                .pathwayCount(edge.getPathwayCount())
                .build();
    }
}
