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

import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayGraphBuildRequest;
import com.biopatternsg.domain.model.PathwayGroupingRequest;
import com.biopatternsg.domain.model.PathwayObject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathwayApplicationServicesTest {

    @Test
    void groupingServiceShouldGroupIdenticalObjectChainsAndConsolidateRelations() {
        PathwayGroupingServiceImpl service = new PathwayGroupingServiceImpl();
        BiologicalPathway p1 = BiologicalPathway.builder()
                .pipelineId("p-1")
                .events(List.of(new PathwayEvent("e1", "IL6", "association", "STAT3", 1)))
                .objects(List.of(new PathwayObject("IL6", "ligand"), new PathwayObject("STAT3", "protein")))
                .build();
        BiologicalPathway p2 = BiologicalPathway.builder()
                .pipelineId("p-1")
                .events(List.of(new PathwayEvent("e2", "IL6", "bind", "STAT3", 1)))
                .objects(List.of(new PathwayObject("IL6", "ligand"), new PathwayObject("STAT3", "protein")))
                .build();

        List<GroupedPathway> groups = service.buildGroupedPathways(new PathwayGroupingRequest(
                "p-1", "u-1", List.of(p1, p2),
                Map.of("STAT3", "transcription_factor"), Map.of("e1", List.of("PMID1"))));

        assertEquals(1, groups.size());
        assertEquals("IL6->STAT3", groups.get(0).getGroupId());
        assertEquals(2, groups.get(0).getPathwaysCount());
        assertEquals(List.of("association", "bind"), groups.get(0).getRelations());
        assertEquals("transcription_factor", groups.get(0).getObjects().get(1).getRole());
        assertTrue(service.buildGroupedPathways(
                new PathwayGroupingRequest("p-1", "u-1", List.of(), Map.of(), Map.of())).isEmpty());
    }

    @Test
    void graphConsolidationServiceShouldBuildUniqueNodesAndCountedEdges() {
        PathwayGraphConsolidationServiceImpl service = new PathwayGraphConsolidationServiceImpl();
        BiologicalPathway p1 = BiologicalPathway.builder()
                .events(List.of(new PathwayEvent("e1", "IL6", "bind", "STAT3", 1)))
                .objects(List.of(new PathwayObject("IL6", "ligand"), new PathwayObject("STAT3", "protein")))
                .build();
        BiologicalPathway p2 = BiologicalPathway.builder()
                .events(List.of(new PathwayEvent("e2", "IL6", "bind", "STAT3", 1)))
                .objects(List.of(new PathwayObject("IL6", "ligand"), new PathwayObject("STAT3", "protein")))
                .build();

        PathwayGraph graph = service.buildConsolidatedGraph(new PathwayGraphBuildRequest(
                "p-1", "u-1", List.of(p1, p2),
                Map.of("STAT3", "transcription_factor"), 120L));

        assertEquals(2, graph.getTotalPathways());
        assertEquals(2, graph.getNodes().size());
        assertEquals(1, graph.getEdges().size());
        assertEquals(2L, graph.getEdges().get(0).getPathwayCount());
        assertEquals("transcription_factor", graph.getNodes().get(1).getRole());
    }
}
