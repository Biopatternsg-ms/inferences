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

import com.biopatternsg.application.services.DynamicInferenceService;
import com.biopatternsg.application.services.KnowledgeBaseSummarizerService;
import com.biopatternsg.application.services.PathwayRoleEnricher;
import com.biopatternsg.application.services.impl.DynamicInferenceServiceImpl;
import com.biopatternsg.application.services.impl.KnowledgeBaseSummarizerServiceImpl;
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.DynamicInferenceInput;
import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayFilterQuery;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PipelineInferenceCommand;
import com.biopatternsg.domain.port.out.PrologExecutionPort;
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
import com.biopatternsg.infrastructure.adapters.out.PrologExecutionAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InferPathwaysUseCaseDynamicTest {

    private PrologExecutionPort prologExecutionPort;

    @Mock
    private PathwayRepository pathwayRepository;

    @Mock
    private KnowledgeBaseRepository knowledgeBaseRepository;

    @Mock
    private InferenceRepository inferenceRepository;

    private DynamicInferenceService dynamicInferenceService;
    private RunPipelineInferenceUseCase useCase;

    @BeforeEach
    void setUp() {
        prologExecutionPort = new PrologExecutionAdapter("output", 4, 30);
        dynamicInferenceService = new DynamicInferenceServiceImpl(prologExecutionPort, 200_000, 180);
        useCase = new RunPipelineInferenceUseCase(dynamicInferenceService, pathwayRepository, knowledgeBaseRepository, inferenceRepository);
    }

    @Test
    @DisplayName("Should test role resolution hierarchy: enzyme > ligand > receptor > transcription_factor > protein")
    void shouldResolvePrimaryRoleHierarchy() {
        assertEquals("enzyme", PathwayRoleEnricher.resolvePrimaryRole(List.of("protein", "enzyme", "ligand")));
        assertEquals("ligand", PathwayRoleEnricher.resolvePrimaryRole(List.of("protein", "ligand", "receptor")));
        assertEquals("receptor", PathwayRoleEnricher.resolvePrimaryRole(List.of("protein", "receptor")));
        assertEquals("transcription_factor", PathwayRoleEnricher.resolvePrimaryRole(List.of("protein", "tf")));
        assertEquals("protein", PathwayRoleEnricher.resolvePrimaryRole(List.of("protein")));
        assertEquals("protein", PathwayRoleEnricher.resolvePrimaryRole(List.of()));
        assertEquals("protein", PathwayRoleEnricher.resolvePrimaryRole(null));
    }

    @Test
    @DisplayName("Should test summarizeKnowledgeBase normalizing and deduplicating relations")
    void shouldSummarizeKnowledgeBaseCorrectly() {
        List<PathwayEvent> rawEvents = List.of(
                new PathwayEvent("TLR4", "stimulate", "IRF3"),
                new PathwayEvent("TLR4", "activate", "IRF3"),
                new PathwayEvent("IRF3", "suppress", "NFKB1"),
                new PathwayEvent("TLR4", "complex", "MYD88")
        );

        KnowledgeBaseSummarizerService summarizerService = new KnowledgeBaseSummarizerServiceImpl();
        List<PathwayEvent> summarized = summarizerService.summarize(rawEvents);

        // TLR4 -> stimulate -> IRF3 and TLR4 -> activate -> IRF3 both map to positive_correlation, so deduplicated to 1
        assertEquals(3, summarized.size());
        assertTrue(summarized.stream().anyMatch(e ->
                "TLR4".equals(e.getFirst()) && "positive_correlation".equals(e.getRelation()) && "IRF3".equals(e.getSecond())
        ));
        assertTrue(summarized.stream().anyMatch(e ->
                "IRF3".equals(e.getFirst()) && "negative_correlation".equals(e.getRelation()) && "NFKB1".equals(e.getSecond())
        ));
        assertTrue(summarized.stream().anyMatch(e ->
                "TLR4".equals(e.getFirst()) && "bind".equals(e.getRelation()) && "MYD88".equals(e.getSecond())
        ));
    }

    @Test
    @DisplayName("Should execute dynamic inference in RAM-disk and build pathways and graph")
    void shouldExecuteDynamicInferenceInRamDisk() {
        List<KbObject> objects = List.of(
                KbObject.builder().name("IFNA1").confirmedRoles(List.of("ligand", "protein")).build(),
                KbObject.builder().name("IRF7").meshRoles(List.of("protein", "transcription_factor")).confirmedRoles(List.of()).build(),
                KbObject.builder().name("IRF3").confirmedRoles(List.of("transcription_factor", "protein")).build()
        );

        List<PathwayEvent> events = List.of(
                PathwayEvent.builder().id("ev-id-1").first("IFNA1").relation("association").second("IRF7").build(),
                PathwayEvent.builder().id("ev-id-2").first("IRF7").relation("bind").second("IRF3").build()
        );

        DynamicInferenceInput input = DynamicInferenceInput.builder()
                .pipelineId("pipe-dynamic-test")
                .user("test-researcher")
                .objects(objects)
                .events(events)
                .restrictedObjects(List.of("IFNA1", "IRF7", "IRF3"))
                .closingObjects(List.of("IRF3"))
                .summarizeKb(false)
                .maxDepth(5)
                .build();

        DynamicExecutionResult result = dynamicInferenceService.execute(input);

        assertNotNull(result);
        assertEquals("pipe-dynamic-test", result.getPipelineId());
        assertEquals("test-researcher", result.getUser());
        assertEquals(1, result.getGeneratedPathwaysCount());

        BiologicalPathway pathway = result.getPathways().get(0);
        assertNotNull(pathway);
        assertEquals(2, pathway.getEvents().size());
        assertEquals("ev-id-1", pathway.getEvents().get(0).getId());
        assertEquals(1, pathway.getEvents().get(0).getPosition());
        assertEquals("ev-id-2", pathway.getEvents().get(1).getId());
        assertEquals(2, pathway.getEvents().get(1).getPosition());
        assertEquals("IFNA1", pathway.getStartObject());
        assertEquals("IRF3", pathway.getEndObject());

        // Check object roles
        assertEquals("ligand", pathway.getObjects().stream()
                .filter(o -> "IFNA1".equals(o.getName())).findFirst().orElseThrow().getRole());
        assertEquals("transcription_factor", pathway.getObjects().stream()
                .filter(o -> "IRF3".equals(o.getName())).findFirst().orElseThrow().getRole());

        // Check consolidated graph
        PathwayGraph graph = result.getGraph();
        assertNotNull(graph);
        assertEquals("pipe-dynamic-test", graph.getPipelineId());
        assertEquals(1, graph.getTotalPathways());
        assertEquals(3, graph.getNodes().size());
        assertEquals(2, graph.getEdges().size());
        assertEquals(1L, graph.getEdges().get(0).getPathwayCount());
    }

    @Test
    @DisplayName("Should respect maxPathwaysLimit when running with many objects and no closing objects")
    void shouldRespectMaxPathwaysLimitWithoutClosingObjects() {
        DynamicInferenceService cappedService = new DynamicInferenceServiceImpl(prologExecutionPort, 5, 60);

        List<KbObject> objects = new ArrayList<>();
        List<PathwayEvent> events = new ArrayList<>();

        objects.add(KbObject.builder().name("LIG1").confirmedRoles(List.of("ligand", "protein")).build());
        for (int i = 1; i <= 15; i++) {
            String pName = "PROT_" + i;
            objects.add(KbObject.builder().name(pName).confirmedRoles(List.of("protein")).build());
            events.add(new PathwayEvent("LIG1", "association", pName));
            for (int j = 1; j <= 15; j++) {
                if (i != j) {
                    events.add(new PathwayEvent(pName, "association", "PROT_" + j));
                    events.add(new PathwayEvent(pName, "inhibit", "PROT_" + j));
                }
            }
        }

        DynamicInferenceInput input = DynamicInferenceInput.builder()
                .pipelineId("pipe-capped-test")
                .user("test-user")
                .objects(objects)
                .events(events)
                .closingObjects(List.of())
                .summarizeKb(true)
                .maxDepth(5)
                .build();

        DynamicExecutionResult result = cappedService.execute(input);

        assertNotNull(result);
        assertEquals(5, result.getGeneratedPathwaysCount());
        assertEquals(5, result.getPathways().size());
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when pipelineId is blank")
    void shouldThrowWhenPipelineIdIsBlank() {
        assertThrows(IllegalArgumentException.class, () ->
                useCase.execute(new PipelineInferenceCommand("", "user", List.of(), List.of(), false, 5)));
        assertThrows(IllegalArgumentException.class, () ->
                useCase.execute(new PipelineInferenceCommand(null, "user", List.of(), List.of(), false, 5)));
        assertThrows(IllegalArgumentException.class, () ->
                useCase.execute(null));
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when no events found in KB for pipelineId")
    void shouldThrowWhenNoEventsFoundInKnowledgeBase() {
        Inference inference = Inference.builder()
                .pipelineId("empty-pipe")
                .build();
        when(inferenceRepository.findByPipelineId("empty-pipe")).thenReturn(Optional.of(inference));
        when(knowledgeBaseRepository.findObjectsByPipelineId("empty-pipe")).thenReturn(List.of(
                KbObject.builder().pipelineId("empty-pipe").name("A").confirmedRoles(List.of("protein")).build()
        ));
        when(knowledgeBaseRepository.findEventsByPipelineId("empty-pipe"))
                .thenReturn(Collections.emptyList());

        assertThrows(IllegalArgumentException.class, () ->
                useCase.execute(new PipelineInferenceCommand("empty-pipe", "user", List.of(), List.of(), false, 5)));
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when no biological objects with roles found in inferences collection")
    void shouldThrowWhenNoObjectsFoundInInferencesCollection() {
        String pipeId = "pipe-no-objects";
        when(inferenceRepository.findByPipelineId(pipeId)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () ->
                useCase.execute(new PipelineInferenceCommand(pipeId, "user", List.of(), List.of(), false, 5)));
    }

    @Test
    @DisplayName("Should run pipeline inference, persist pathways and graph to repositories and return result")
    void shouldRunPipelineInferenceAndPersistToRepositories() {
        String pipeId = "prod-pipe-01";
        List<PathwayEvent> events = List.of(
                PathwayEvent.builder().id("ev-id-1").first("IFNA1").relation("association").second("IRF7").build(),
                PathwayEvent.builder().id("ev-id-2").first("IRF7").relation("bind").second("IRF3").build()
        );

        List<KbObject> kbObjects = List.of(
                KbObject.builder().pipelineId(pipeId).name("IFNA1").confirmedRoles(List.of("ligand")).build(),
                KbObject.builder().pipelineId(pipeId).name("IRF7").meshRoles(List.of("protein")).confirmedRoles(List.of()).build(),
                KbObject.builder().pipelineId(pipeId).name("IRF3").confirmedRoles(List.of("transcription_factor")).build()
        );
        Inference inference = Inference.builder()
                .pipelineId(pipeId)
                .build();

        when(knowledgeBaseRepository.findObjectsByPipelineId(pipeId)).thenReturn(kbObjects);
        when(knowledgeBaseRepository.findEventsByPipelineId(pipeId)).thenReturn(events);
        when(inferenceRepository.findByPipelineId(pipeId)).thenReturn(Optional.of(inference));

        DynamicExecutionResult result = useCase.execute(new PipelineInferenceCommand(
                pipeId,
                "investigador_01",
                List.of("IFNA1", "IRF7", "IRF3"),
                List.of("IRF3"),
                false,
                5
        ));

        assertNotNull(result);
        assertEquals(pipeId, result.getPipelineId());
        assertEquals("investigador_01", result.getUser());
        assertEquals(1, result.getGeneratedPathwaysCount());

        // Verify repository interactions
        verify(pathwayRepository).deleteByPipelineId(pipeId);
        verify(pathwayRepository).savePathwaysBatch(result.getPathways());
        verify(pathwayRepository).savePathwayGraph(result.getGraph());
    }

    @Test
    @DisplayName("Should query graph by pipelineId")
    void shouldQueryGraphByPipelineId() {
        PathwayGraph graph = PathwayGraph.builder().pipelineId("test-pipe").build();
        when(pathwayRepository.findGraphByPipelineId("test-pipe")).thenReturn(java.util.Optional.of(graph));
        when(pathwayRepository.findGraphByPipelineId("unknown")).thenReturn(java.util.Optional.empty());

        GetPathwayGraphUseCase graphUseCase = new GetPathwayGraphUseCase(pathwayRepository, knowledgeBaseRepository);
        assertTrue(graphUseCase.getPathwayGraph("test-pipe").isPresent());
        assertEquals("test-pipe", graphUseCase.getPathwayGraph("test-pipe").get().getPipelineId());
        assertTrue(graphUseCase.getPathwayGraph("unknown").isEmpty());
        assertTrue(graphUseCase.getPathwayGraph("").isEmpty());
    }

    @Test
    @DisplayName("Should query pathways, count, and delete by pipelineId")
    void shouldQueryPathwaysCountAndDelete() {
        BiologicalPathway p = BiologicalPathway.builder().pipelineId("test-pipe").build();
        when(pathwayRepository.findByPipelineId(new PathwayFilterQuery("test-pipe", "IFNA1", "IRF3", null, 0, 10)))
                .thenReturn(List.of(p));
        when(pathwayRepository.countByPipelineId("test-pipe")).thenReturn(42L);
        when(pathwayRepository.deleteByPipelineId("test-pipe")).thenReturn(42L);

        GetPathwaysUseCase getPathwaysUseCase = new GetPathwaysUseCase(pathwayRepository, knowledgeBaseRepository);
        DeletePathwaysUseCase deletePathwaysUseCase = new DeletePathwaysUseCase(pathwayRepository);
        List<BiologicalPathway> res = getPathwaysUseCase.getPathways(
                new PathwayFilterQuery("test-pipe", "IFNA1", "IRF3", null, 0, 10));
        assertEquals(1, res.size());
        assertEquals(42L, getPathwaysUseCase.countPathways("test-pipe"));
        assertEquals(42L, deletePathwaysUseCase.deletePathways("test-pipe"));

        assertEquals(0, getPathwaysUseCase.getPathways(
                new PathwayFilterQuery("", null, null, null, 0, 10)).size());
        assertEquals(0L, getPathwaysUseCase.countPathways(""));
        assertEquals(0L, deletePathwaysUseCase.deletePathways(""));
    }

    @Test
    @DisplayName("Should run pipeline inference loading objects with confirmedRoles and meshRoles fallback from KnowledgeBaseRepository")
    void shouldRunPipelineInferenceLoadingObjectsFromKnowledgeBase() {
        RunPipelineInferenceUseCase useCaseWithInferenceRepo = new RunPipelineInferenceUseCase(
                dynamicInferenceService,
                pathwayRepository,
                knowledgeBaseRepository,
                inferenceRepository
        );

        String pipeId = "prod-pipe-kb-roles";
        List<KbObject> kbObjects = List.of(
                KbObject.builder().pipelineId(pipeId).name("IFNA1").meshRoles(List.of("protein")).confirmedRoles(List.of("ligand")).build(),
                KbObject.builder().pipelineId(pipeId).name("IRF7").meshRoles(List.of("protein")).confirmedRoles(List.of()).build(),
                KbObject.builder().pipelineId(pipeId).name("IRF3").confirmedRoles(List.of("transcription_factor")).build()
        );
        Inference inference = Inference.builder()
                .pipelineId(pipeId)
                .build();

        List<PathwayEvent> events = List.of(
                PathwayEvent.builder().id("ev-id-1").first("IFNA1").relation("association").second("IRF7").build(),
                PathwayEvent.builder().id("ev-id-2").first("IRF7").relation("bind").second("IRF3").build()
        );

        when(inferenceRepository.findByPipelineId(pipeId)).thenReturn(Optional.of(inference));
        when(knowledgeBaseRepository.findObjectsByPipelineId(pipeId)).thenReturn(kbObjects);
        when(knowledgeBaseRepository.findEventsByPipelineId(pipeId)).thenReturn(events);

        DynamicExecutionResult result = useCaseWithInferenceRepo.execute(new PipelineInferenceCommand(
                pipeId,
                "investigador_01",
                List.of("IFNA1", "IRF7", "IRF3"),
                List.of("IRF3"),
                false,
                5
        ));

        assertNotNull(result);
        assertEquals(pipeId, result.getPipelineId());
        assertEquals(1, result.getGeneratedPathwaysCount());

        verify(pathwayRepository).savePathwaysBatch(result.getPathways());
        verify(pathwayRepository).savePathwayGraph(result.getGraph());
    }

    @Test
    @DisplayName("Should consume all pipeline events from KnowledgeBaseRepository without restrictionLevel")
    void shouldConsumeEventsFromKnowledgeBaseWithoutRestrictionLevel() {
        String pipeId = "pipe-unrestricted-events";
        Inference inference = Inference.builder()
                .pipelineId(pipeId)
                .build();
        List<KbObject> kbObjects = List.of(
                KbObject.builder().pipelineId(pipeId).name("IFNA1").confirmedRoles(List.of("ligand")).build(),
                KbObject.builder().pipelineId(pipeId).name("IRF3").confirmedRoles(List.of("transcription_factor")).build()
        );
        List<PathwayEvent> events = List.of(new PathwayEvent("IFNA1", "association", "IRF3"));

        when(inferenceRepository.findByPipelineId(pipeId)).thenReturn(Optional.of(inference));
        when(knowledgeBaseRepository.findObjectsByPipelineId(pipeId)).thenReturn(kbObjects);
        when(knowledgeBaseRepository.findEventsByPipelineId(pipeId)).thenReturn(events);

        DynamicExecutionResult result = useCase.execute(new PipelineInferenceCommand(
                pipeId,
                "user1",
                List.of(),
                List.of(),
                false,
                5
        ));

        assertNotNull(result);
        verify(knowledgeBaseRepository).findEventsByPipelineId(pipeId);
    }

    @Test
    @DisplayName("Should handle object names with escaped single quotes, apostrophes, double quotes, and commas without JsonParseException")
    void shouldHandleSpecialCharactersInObjectNames() {
        List<KbObject> objects = List.of(
                KbObject.builder().name("5\\'UTR-ligand").confirmedRoles(List.of("ligand")).build(),
                KbObject.builder().name("1,25-dihydroxyvitamin D").confirmedRoles(List.of("protein")).build(),
                KbObject.builder().name("Kaposi's \"receptor\"").confirmedRoles(List.of("transcription_factor")).build()
        );

        List<PathwayEvent> events = List.of(
                new PathwayEvent("5\\'UTR-ligand", "association", "1,25-dihydroxyvitamin D"),
                new PathwayEvent("1,25-dihydroxyvitamin D", "bind", "Kaposi's \"receptor\"")
        );

        DynamicInferenceInput input = DynamicInferenceInput.builder()
                .pipelineId("pipe-special-chars")
                .user("tester")
                .objects(objects)
                .events(events)
                .summarizeKb(true)
                .maxDepth(5)
                .build();

        DynamicExecutionResult result = dynamicInferenceService.execute(input);

        assertNotNull(result);
        assertEquals(1, result.getGeneratedPathwaysCount());
        BiologicalPathway pathway = result.getPathways().get(0);
        assertEquals("5'UTR-ligand", pathway.getStartObject());
        assertEquals("Kaposi's \"receptor\"", pathway.getEndObject());
        assertEquals(3, pathway.getObjects().size());
    }

    @Test
    @DisplayName("Should build Prolog role disjunctions for start rules")
    void shouldBuildStartRoleDisjunctionsCorrectly() {
        assertEquals("ligand(A)", PrologExecutionAdapter.buildStartRoleDisjunction(null, "A", "ligand"));
        assertEquals("protein(B)", PrologExecutionAdapter.buildStartRoleDisjunction(List.of(), "B", "protein"));
        assertEquals("ligand(A)", PrologExecutionAdapter.buildStartRoleDisjunction(List.of("LIGAND"), "A", "ligand"));
        assertEquals(
                "(ligand(A) ; protein(A) ; transcription_factor(A))",
                PrologExecutionAdapter.buildStartRoleDisjunction(List.of("LIGAND", "PROTEIN", "TRANSCRIPTION_FACTOR"), "A", "ligand")
        );
        assertEquals(
                "(receptor(B) ; enzyme(B))",
                PrologExecutionAdapter.buildStartRoleDisjunction(List.of("Receptor", "Enzyme", "RECEPTOR"), "B", "protein")
        );
    }

    @Test
    @DisplayName("Should infer pathways using configurable startFirstRoles and startSecondRoles")
    void shouldInferPathwaysWithCustomStartRoles() {
        List<KbObject> objects = List.of(
                KbObject.builder().name("TF_START").confirmedRoles(List.of("transcription_factor")).build(),
                KbObject.builder().name("REC_MID").confirmedRoles(List.of("receptor")).build(),
                KbObject.builder().name("ENZ_END").confirmedRoles(List.of("enzyme")).build()
        );

        List<PathwayEvent> events = List.of(
                PathwayEvent.builder().id("ev-custom-1").first("TF_START").relation("association").second("REC_MID").build(),
                PathwayEvent.builder().id("ev-custom-2").first("REC_MID").relation("bind").second("ENZ_END").build()
        );

        // With default startFirstRoles=["ligand"], TF_START cannot start a pathway (0 pathways)
        DynamicInferenceInput defaultInput = DynamicInferenceInput.builder()
                .pipelineId("pipe-default-roles")
                .user("researcher")
                .objects(objects)
                .events(events)
                .summarizeKb(false)
                .maxDepth(5)
                .build();
        DynamicExecutionResult defaultResult = dynamicInferenceService.execute(defaultInput);
        assertEquals(0, defaultResult.getGeneratedPathwaysCount());

        // With configurable startFirstRoles=["ligand", "transcription_factor"] and startSecondRoles=["receptor"], TF_START -> REC_MID -> ENZ_END is inferred
        DynamicInferenceInput customInput = DynamicInferenceInput.builder()
                .pipelineId("pipe-custom-roles")
                .user("researcher")
                .objects(objects)
                .events(events)
                .summarizeKb(false)
                .maxDepth(5)
                .startFirstRoles(List.of("LIGAND", "TRANSCRIPTION_FACTOR"))
                .startSecondRoles(List.of("RECEPTOR"))
                .build();
        DynamicExecutionResult customResult = dynamicInferenceService.execute(customInput);
        assertEquals(1, customResult.getGeneratedPathwaysCount());
        assertEquals("TF_START", customResult.getPathways().get(0).getStartObject());
        assertEquals("ENZ_END", customResult.getPathways().get(0).getEndObject());
    }
}
