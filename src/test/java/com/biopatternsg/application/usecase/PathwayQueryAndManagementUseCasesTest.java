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
package com.biopatternsg.application.usecase;

import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.GroupedPathwayObject;
import com.biopatternsg.domain.model.GroupedPathwaysPage;
import com.biopatternsg.domain.model.GroupedPathwaysQuery;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.domain.model.PathwayFilterQuery;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.domain.port.out.PrologExecutionPort;
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PathwayQueryAndManagementUseCasesTest {

    @Mock
    private PathwayRepository pathwayRepository;
    @Mock
    private KnowledgeBaseRepository knowledgeBaseRepository;
    @Mock
    private PrologExecutionPort prologExecutionPort;

    @Test
    void getPathwaysShouldEnrichRolesFromConfirmedRolesAndCount() {
        GetPathwaysUseCase useCase = new GetPathwaysUseCase(pathwayRepository, knowledgeBaseRepository);
        BiologicalPathway pw = BiologicalPathway.builder()
                .pipelineId("p-1")
                .objects(List.of(new PathwayObject("IL6", "protein")))
                .build();
        when(pathwayRepository.findByPipelineId(new PathwayFilterQuery("p-1", null, null, null, 0, 10))).thenReturn(List.of(pw));
        when(pathwayRepository.countByPipelineId("p-1")).thenReturn(1L);
        when(knowledgeBaseRepository.findObjectsByPipelineId("p-1")).thenReturn(List.of(
                KbObject.builder().pipelineId("p-1").name("IL6").meshRoles(List.of("protein")).confirmedRoles(List.of("ligand")).build()
        ));

        List<BiologicalPathway> result = useCase.getPathways(new PathwayFilterQuery("p-1", null, null, null, 0, 10));
        assertEquals(1, result.size());
        assertEquals("ligand", result.get(0).getObjects().get(0).getRole());
        assertEquals(1L, useCase.countPathways("p-1"));
        assertTrue(useCase.getPathways(new PathwayFilterQuery(" ", null, null, null, 0, 10)).isEmpty());
        assertEquals(0L, useCase.countPathways(null));
    }

    @Test
    void getGroupedPathwaysShouldReturnPagedAndEnrichedResultsWithMeshFallback() {
        GetGroupedPathwaysUseCase useCase = new GetGroupedPathwaysUseCase(pathwayRepository, knowledgeBaseRepository);
        GroupedPathway group = GroupedPathway.builder()
                .groupId("IL6->STAT3")
                .objects(List.of(new GroupedPathwayObject("IL6", "protein", 1)))
                .build();
        GroupedPathwaysQuery query = new GroupedPathwaysQuery("p-1", null, null, null, null, null, null, 0, 20);
        when(pathwayRepository.countGroupedByPipelineId(query)).thenReturn(1L);
        when(pathwayRepository.findGroupedByPipelineId(query)).thenReturn(List.of(group));
        when(pathwayRepository.findDistinctGroupedLengthsByPipelineId("p-1")).thenReturn(List.of(1));
        when(pathwayRepository.findDistinctGroupedStartObjectsByPipelineId("p-1")).thenReturn(List.of("IL6"));
        when(pathwayRepository.findDistinctGroupedEndObjectsByPipelineId("p-1")).thenReturn(List.of("STAT3"));
        when(pathwayRepository.countByPipelineId("p-1")).thenReturn(3L);
        when(knowledgeBaseRepository.findObjectsByPipelineId("p-1")).thenReturn(List.of(
                KbObject.builder().pipelineId("p-1").name("IL6").meshRoles(List.of("ligand")).confirmedRoles(List.of()).build()
        ));

        GroupedPathwaysPage page = useCase.getGroupedPathways(query);
        assertEquals(3L, page.getTotalRawPathways());
        assertEquals(1L, page.getTotalGroups());
        assertEquals("ligand", page.getGroups().get(0).getObjects().get(0).getRole());
        assertTrue(useCase.getGroupedPathways(
                new GroupedPathwaysQuery("", null, null, null, null, null, null, 0, 20)).getGroups().isEmpty());
    }

    @Test
    void setGroupedPathwayFavoriteShouldDelegateOrReturnFalseOnBlank() {
        SetGroupedPathwayFavoriteUseCase useCase = new SetGroupedPathwayFavoriteUseCase(pathwayRepository);
        when(pathwayRepository.updateGroupedPathwayFavorite("p-1", "g-1", true)).thenReturn(true);

        assertTrue(useCase.setGroupedPathwayFavorite("p-1", "g-1", true));
        assertFalse(useCase.setGroupedPathwayFavorite(" ", "g-1", true));
        assertFalse(useCase.setGroupedPathwayFavorite("p-1", null, true));
    }

    @Test
    void getPathwayGraphShouldEnrichNodesFromConfirmedRoles() {
        GetPathwayGraphUseCase useCase = new GetPathwayGraphUseCase(pathwayRepository, knowledgeBaseRepository);
        PathwayGraph graph = PathwayGraph.builder()
                .pipelineId("p-1")
                .nodes(List.of(new PathwayObject("STAT3", "protein")))
                .build();
        when(pathwayRepository.findGraphByPipelineId("p-1")).thenReturn(Optional.of(graph));
        when(knowledgeBaseRepository.findObjectsByPipelineId("p-1")).thenReturn(List.of(
                KbObject.builder().pipelineId("p-1").name("STAT3").meshRoles(List.of("protein")).confirmedRoles(List.of("tf")).build()
        ));

        Optional<PathwayGraph> result = useCase.getPathwayGraph("p-1");
        assertTrue(result.isPresent());
        assertEquals("transcription_factor", result.get().getNodes().get(0).getRole());
        assertTrue(useCase.getPathwayGraph(null).isEmpty());
    }

    @Test
    void deletePathwaysShouldDelegateWithoutTouchingKnowledgeBase() {
        DeletePathwaysUseCase useCase = new DeletePathwaysUseCase(pathwayRepository);
        when(pathwayRepository.deleteByPipelineId("p-1")).thenReturn(5L);

        assertEquals(5L, useCase.deletePathways("p-1"));
        assertEquals(0L, useCase.deletePathways(" "));
        verifyNoInteractions(knowledgeBaseRepository);
    }

    @Test
    void generatePathwaysFromFilesShouldDelegateToPort() {
        GeneratePathwaysFromFilesUseCase useCase = new GeneratePathwaysFromFilesUseCase(prologExecutionPort);
        when(prologExecutionPort.generatePathwaysFromFiles()).thenReturn(Map.of("status", "SUCCESS"));

        Map<String, Object> result = useCase.generateFromFiles();
        assertEquals("SUCCESS", result.get("status"));
        verify(prologExecutionPort).generatePathwaysFromFiles();
    }
}
