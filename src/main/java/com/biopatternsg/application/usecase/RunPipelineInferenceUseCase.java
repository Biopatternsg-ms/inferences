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
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.DynamicInferenceInput;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PipelineInferenceCommand;
import com.biopatternsg.domain.port.in.RunPipelineInference;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Use case for orchestrating production pipeline pathway inference:
 * loads configuration and KB data, delegates dynamic inference to {@link DynamicInferenceService},
 * and persists inferred pathways, grouped pathways, and consolidated graph.
 */
@Slf4j
@ApplicationScoped
public class RunPipelineInferenceUseCase implements RunPipelineInference {

    private static final int DEFAULT_MAX_DEPTH = 5;
    private static final List<String> DEFAULT_LIGAND_ROLE = List.of("ligand");
    private static final List<String> DEFAULT_PROTEIN_ROLE = List.of("protein");

    private final DynamicInferenceService dynamicInferenceService;
    private final PathwayRepository pathwayRepository;
    private final KnowledgeBaseRepository knowledgeBaseRepository;
    private final InferenceRepository inferenceRepository;

    @Inject
    public RunPipelineInferenceUseCase(
            DynamicInferenceService dynamicInferenceService,
            PathwayRepository pathwayRepository,
            KnowledgeBaseRepository knowledgeBaseRepository,
            InferenceRepository inferenceRepository) {
        this.dynamicInferenceService = dynamicInferenceService;
        this.pathwayRepository = pathwayRepository;
        this.knowledgeBaseRepository = knowledgeBaseRepository;
        this.inferenceRepository = inferenceRepository;
    }

    @Override
    public DynamicExecutionResult execute(PipelineInferenceCommand command) {
        validatePreconditions(command);

        String pipelineId = command.pipelineId();
        Inference inference = loadInferenceConfiguration(pipelineId);
        DynamicInferenceInput input = prepareInferenceInput(command, inference);

        logInferenceStart(input);
        clearPreviousPathways(pipelineId);

        DynamicExecutionResult result = dynamicInferenceService.execute(input);
        persistInferenceResults(pipelineId, result);
        logInferenceCompletion(pipelineId, result);

        return result;
    }

    private void validatePreconditions(PipelineInferenceCommand command) {
        if (command == null || command.pipelineId() == null || command.pipelineId().isBlank()) {
            throw new IllegalArgumentException("pipelineId cannot be null or blank");
        }
        if (knowledgeBaseRepository == null || pathwayRepository == null) {
            throw new IllegalStateException("Repositories are not configured for pipeline inference");
        }
        if (inferenceRepository == null) {
            throw new IllegalStateException("InferenceRepository is not configured for pipeline inference");
        }
    }

    private Inference loadInferenceConfiguration(String pipelineId) {
        return inferenceRepository.findByPipelineId(pipelineId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No inference configuration found in inferences collection for pipelineId: " + pipelineId));
    }

    private DynamicInferenceInput prepareInferenceInput(PipelineInferenceCommand command, Inference inference) {
        String pipelineId = command.pipelineId();
        List<KbObject> objects = loadBiologicalObjects(pipelineId);
        List<PathwayEvent> events = loadBiologicalEvents(pipelineId, command.restrictedObjects());
        return DynamicInferenceInput.builder()
                .pipelineId(pipelineId)
                .user(command.user())
                .events(events)
                .objects(objects)
                .restrictedObjects(command.restrictedObjects())
                .closingObjects(resolveClosingObjects(command, inference))
                .summarizeKb(resolveSummarizeKb(command, inference))
                .maxDepth(resolveMaxDepth(command, inference))
                .startFirstRoles(resolveOrDefault(inference.getStartFirstRoles(), DEFAULT_LIGAND_ROLE))
                .startSecondRoles(resolveOrDefault(inference.getStartSecondRoles(), DEFAULT_PROTEIN_ROLE))
                .intermediateFirstRoles(resolveOrDefault(inference.getIntermediateFirstRoles(), DEFAULT_PROTEIN_ROLE))
                .intermediateSecondRoles(resolveOrDefault(inference.getIntermediateSecondRoles(), DEFAULT_PROTEIN_ROLE))
                .endFirstRoles(resolveOrDefault(inference.getEndFirstRoles(), DEFAULT_PROTEIN_ROLE))
                .endSecondRoles(resolveOrDefault(inference.getEndSecondRoles(), DEFAULT_PROTEIN_ROLE))
                .build();
    }

    private List<KbObject> loadBiologicalObjects(String pipelineId) {
        List<KbObject> kbObjects = knowledgeBaseRepository.findObjectsByPipelineId(pipelineId);
        if (kbObjects == null || kbObjects.isEmpty()) {
            throw new IllegalArgumentException("No biological objects found in knowledge base for pipelineId: " + pipelineId);
        }
        log.info("Loaded {} biological objects from knowledge base for pipelineId: {}",
                kbObjects.size(), LogSanitizer.sanitize(pipelineId));

        List<KbObject> validObjects = kbObjects.stream()
                .filter(RunPipelineInferenceUseCase::hasValidObjectName)
                .toList();
        if (validObjects.isEmpty()) {
            throw new IllegalArgumentException("No biological objects found in knowledge base for pipelineId: " + pipelineId);
        }
        return validObjects;
    }

    private List<PathwayEvent> loadBiologicalEvents(String pipelineId, List<String> restrictedObjects) {
        List<PathwayEvent> allEvents = knowledgeBaseRepository.findEventsByPipelineId(pipelineId);
        List<PathwayEvent> events = filterEventsByRestrictedObjects(allEvents, restrictedObjects);
        if (events == null || events.isEmpty()) {
            throw new IllegalArgumentException("No biological events found in knowledge base for pipelineId: " + pipelineId);
        }
        return events;
    }

    private void clearPreviousPathways(String pipelineId) {
        long deletedPrevious = pathwayRepository.deleteByPipelineId(pipelineId);
        log.info("[STEP 1/7 - KB LOAD] [pipelineId={}] Cleared {} previous pathways before launching new inference",
                LogSanitizer.sanitize(pipelineId), deletedPrevious);
    }

    private void persistInferenceResults(String pipelineId, DynamicExecutionResult result) {
        persistRawPathways(pipelineId, result.getPathways());
        persistGroupedPathways(pipelineId, result.getGroupedPathways());
        persistPathwayGraph(pipelineId, result.getGraph());
    }

    private void persistRawPathways(String pipelineId, List<BiologicalPathway> pathways) {
        if (pathways != null && !pathways.isEmpty()) {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting {} inferred pathways to MongoDB...",
                    LogSanitizer.sanitize(pipelineId), pathways.size());
            pathwayRepository.savePathwaysBatch(pathways);
            return;
        }
        log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] 0 pathways generated; skipping batch insert",
                LogSanitizer.sanitize(pipelineId));
    }

    private void persistGroupedPathways(String pipelineId, List<GroupedPathway> groupedPathways) {
        if (groupedPathways != null && !groupedPathways.isEmpty()) {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting {} consolidated grouped pathways to MongoDB...",
                    LogSanitizer.sanitize(pipelineId), groupedPathways.size());
            pathwayRepository.saveGroupedPathwaysBatch(groupedPathways);
            return;
        }
        log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] 0 grouped pathways generated; skipping grouped batch insert",
                LogSanitizer.sanitize(pipelineId));
    }

    private void persistPathwayGraph(String pipelineId, PathwayGraph graph) {
        if (graph == null) {
            return;
        }
        log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting pathway graph ({} nodes, {} edges) to MongoDB...",
                LogSanitizer.sanitize(pipelineId), graph.getNodes().size(), graph.getEdges().size());
        pathwayRepository.savePathwayGraph(graph);
    }

    private void logInferenceStart(DynamicInferenceInput input) {
        log.info("[STEP 1/7 - KB LOAD] [pipelineId={}] Starting production inference: user={}, objects={}, events={}, closingObjects={}, summarizeKb={}, maxDepth={}, startRoles=[{}, {}], intermediateRoles=[{}, {}], endRoles=[{}, {}]",
                LogSanitizer.sanitize(input.getPipelineId()), LogSanitizer.sanitize(input.getUser()),
                input.getObjects().size(), input.getEvents().size(), input.getClosingObjects().size(),
                input.isSummarizeKb(), input.getMaxDepth(),
                LogSanitizer.sanitize(input.getStartFirstRoles()), LogSanitizer.sanitize(input.getStartSecondRoles()),
                LogSanitizer.sanitize(input.getIntermediateFirstRoles()), LogSanitizer.sanitize(input.getIntermediateSecondRoles()),
                LogSanitizer.sanitize(input.getEndFirstRoles()), LogSanitizer.sanitize(input.getEndSecondRoles()));
    }

    private void logInferenceCompletion(String pipelineId, DynamicExecutionResult result) {
        int groupsCount = result.getGroupedPathways() != null ? result.getGroupedPathways().size() : 0;
        log.info("[INFERENCE COMPLETE] [pipelineId={}] Production pipeline inference finished successfully in {} ms (pathways={}, groups={})",
                LogSanitizer.sanitize(pipelineId), result.getExecutionTimeMs(), result.getGeneratedPathwaysCount(), groupsCount);
    }

    private static boolean resolveSummarizeKb(PipelineInferenceCommand command, Inference inference) {
        return command.summarizeKb() || Boolean.TRUE.equals(inference.getSummarizeKb());
    }

    private static int resolveMaxDepth(PipelineInferenceCommand command, Inference inference) {
        if (command.maxDepth() != null && command.maxDepth() > 0) {
            return command.maxDepth();
        }
        return inference.getMaxDepth() != null && inference.getMaxDepth() > 0
                ? inference.getMaxDepth()
                : DEFAULT_MAX_DEPTH;
    }

    private static List<String> resolveClosingObjects(PipelineInferenceCommand command, Inference inference) {
        if (!command.closingObjects().isEmpty()) {
            return command.closingObjects();
        }
        return inference.getClosingObjects() != null ? inference.getClosingObjects() : List.of();
    }

    private static boolean hasValidObjectName(KbObject obj) {
        return obj != null && obj.getName() != null && !obj.getName().isBlank();
    }

    private static List<PathwayEvent> filterEventsByRestrictedObjects(
            List<PathwayEvent> events,
            List<String> restrictedObjects) {
        if (events == null || events.isEmpty() || restrictedObjects == null || restrictedObjects.isEmpty()) {
            return events;
        }
        Set<String> allowed = collectNormalizedNames(restrictedObjects);
        if (allowed.isEmpty()) {
            return events;
        }
        return events.stream()
                .filter(ev -> matchesAllowedObjects(ev, allowed))
                .toList();
    }

    private static Set<String> collectNormalizedNames(List<String> names) {
        Set<String> allowed = new HashSet<>();
        for (String name : names) {
            if (name != null && !name.isBlank()) {
                allowed.add(name.trim().toUpperCase());
            }
        }
        return allowed;
    }

    private static boolean matchesAllowedObjects(PathwayEvent ev, Set<String> allowed) {
        if (ev == null) {
            return false;
        }
        boolean firstMatch = ev.getFirst() != null && allowed.contains(ev.getFirst().trim().toUpperCase());
        boolean secondMatch = ev.getSecond() != null && allowed.contains(ev.getSecond().trim().toUpperCase());
        return firstMatch || secondMatch;
    }

    private static List<String> resolveOrDefault(List<String> value, List<String> fallback) {
        return value != null && !value.isEmpty() ? value : fallback;
    }
}
