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
package com.biopatternsg.application.services.impl;

import com.biopatternsg.application.services.PathwayGraphConsolidationService;
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.GraphEdge;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayObject;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class PathwayGraphConsolidationServiceImpl implements PathwayGraphConsolidationService {

    @Override
    public PathwayGraph buildConsolidatedGraph(
            String pipelineId,
            String user,
            List<BiologicalPathway> pathways,
            Map<String, String> primaryRoleMap,
            long executionTimeMs) {
        Map<String, Long> edgeCounts = new LinkedHashMap<>();
        Map<String, String> graphNodes = new LinkedHashMap<>();

        if (pathways != null) {
            for (BiologicalPathway pathway : pathways) {
                if (pathway == null) {
                    continue;
                }
                if (pathway.getEvents() != null) {
                    for (PathwayEvent ev : pathway.getEvents()) {
                        String edgeKey = ev.getFirst() + "|" + ev.getRelation() + "|" + ev.getSecond();
                        edgeCounts.put(edgeKey, edgeCounts.getOrDefault(edgeKey, 0L) + 1L);
                    }
                }
                if (pathway.getObjects() != null) {
                    for (PathwayObject obj : pathway.getObjects()) {
                        String role = primaryRoleMap != null
                                ? primaryRoleMap.getOrDefault(obj.getName(), obj.getRole())
                                : obj.getRole();
                        graphNodes.putIfAbsent(obj.getName(), role != null ? role : "protein");
                    }
                }
            }
        }

        List<PathwayObject> nodes = graphNodes.entrySet().stream()
                .map(PathwayGraphConsolidationServiceImpl::entryToNode)
                .toList();

        List<GraphEdge> edges = edgeCounts.entrySet().stream()
                .map(PathwayGraphConsolidationServiceImpl::entryToEdge)
                .toList();

        return PathwayGraph.builder()
                .pipelineId(pipelineId)
                .user(user)
                .totalPathways(pathways != null ? pathways.size() : 0)
                .executionTimeMs(executionTimeMs)
                .nodes(nodes)
                .edges(edges)
                .build();
    }

    private static PathwayObject entryToNode(Map.Entry<String, String> entry) {
        return new PathwayObject(entry.getKey(), entry.getValue());
    }

    private static GraphEdge entryToEdge(Map.Entry<String, Long> entry) {
        String[] parts = entry.getKey().split("\\|");
        return new GraphEdge(parts[0], parts[1], parts[2], entry.getValue());
    }
}
