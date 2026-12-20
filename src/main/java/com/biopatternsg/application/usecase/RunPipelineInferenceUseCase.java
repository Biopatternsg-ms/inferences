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
import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.DynamicInferenceInput;
import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.domain.model.PathwayEvent;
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
        Inference inference = inferenceRepository.findByPipelineId(pipelineId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No inference configuration found in inferences collection for pipelineId: " + pipelineId));

        boolean effectiveSummarizeKb = command.summarizeKb() || Boolean.TRUE.equals(inference.getSummarizeKb());
        int configuredMaxDepth = inference.getMaxDepth() != null && inference.getMaxDepth() > 0
                ? inference.getMaxDepth()
                : DEFAULT_MAX_DEPTH;
        int effectiveMaxDepth = command.maxDepth() != null && command.maxDepth() > 0
                ? command.maxDepth()
                : configuredMaxDepth;

        List<KbObject> objects = resolveBiologicalObjects(pipelineId);
        List<PathwayEvent> events = filterEventsByRestrictedObjects(
                knowledgeBaseRepository.findEventsByPipelineId(pipelineId),
                command.restrictedObjects());
        if (events == null || events.isEmpty()) {
            throw new IllegalArgumentException("No biological events found in knowledge base for pipelineId: " + pipelineId);
        }

        List<String> effectiveClosing = !command.closingObjects().isEmpty()
                ? command.closingObjects()
                : (inference.getClosingObjects() != null ? inference.getClosingObjects() : List.of());

        List<String> startFirstRoles = resolveOrDefault(inference.getStartFirstRoles(), List.of("ligand"));
        List<String> startSecondRoles = resolveOrDefault(inference.getStartSecondRoles(), List.of("protein"));
        List<String> intermediateFirstRoles = resolveOrDefault(inference.getIntermediateFirstRoles(), List.of("protein"));
        List<String> intermediateSecondRoles = resolveOrDefault(inference.getIntermediateSecondRoles(), List.of("protein"));
        List<String> endFirstRoles = resolveOrDefault(inference.getEndFirstRoles(), List.of("protein"));
        List<String> endSecondRoles = resolveOrDefault(inference.getEndSecondRoles(), List.of("protein"));

        log.info("[STEP 1/7 - KB LOAD] [pipelineId={}] Starting production inference: user={}, objects={}, events={}, closingObjects={}, summarizeKb={}, maxDepth={}, startRoles=[{}, {}], intermediateRoles=[{}, {}], endRoles=[{}, {}]",
                LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(command.user()),
                objects.size(), events.size(), effectiveClosing.size(), effectiveSummarizeKb, effectiveMaxDepth,
                LogSanitizer.sanitize(startFirstRoles), LogSanitizer.sanitize(startSecondRoles),
                LogSanitizer.sanitize(intermediateFirstRoles), LogSanitizer.sanitize(intermediateSecondRoles),
                LogSanitizer.sanitize(endFirstRoles), LogSanitizer.sanitize(endSecondRoles));

        long deletedPrevious = pathwayRepository.deleteByPipelineId(pipelineId);
        log.info("[STEP 1/7 - KB LOAD] [pipelineId={}] Cleared {} previous pathways before launching new inference",
                LogSanitizer.sanitize(pipelineId), deletedPrevious);

        DynamicInferenceInput input = DynamicInferenceInput.builder()
                .pipelineId(pipelineId)
                .user(command.user())
                .events(events)
                .objects(objects)
                .restrictedObjects(command.restrictedObjects())
                .closingObjects(effectiveClosing)
                .summarizeKb(effectiveSummarizeKb)
                .maxDepth(effectiveMaxDepth)
                .startFirstRoles(startFirstRoles)
                .startSecondRoles(startSecondRoles)
                .intermediateFirstRoles(intermediateFirstRoles)
                .intermediateSecondRoles(intermediateSecondRoles)
                .endFirstRoles(endFirstRoles)
                .endSecondRoles(endSecondRoles)
                .build();

        DynamicExecutionResult result = dynamicInferenceService.execute(input);
        persistInferenceResults(pipelineId, result);

        log.info("[INFERENCE COMPLETE] [pipelineId={}] Production pipeline inference finished successfully in {} ms (pathways={}, groups={})",
                LogSanitizer.sanitize(pipelineId), result.getExecutionTimeMs(), result.getGeneratedPathwaysCount(),
                result.getGroupedPathways() != null ? result.getGroupedPathways().size() : 0);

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

    private void persistInferenceResults(String pipelineId, DynamicExecutionResult result) {
        if (result.getPathways() != null && !result.getPathways().isEmpty()) {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting {} inferred pathways to MongoDB...",
                    LogSanitizer.sanitize(pipelineId), result.getPathways().size());
            pathwayRepository.savePathwaysBatch(result.getPathways());
        } else {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] 0 pathways generated; skipping batch insert",
                    LogSanitizer.sanitize(pipelineId));
        }

        if (result.getGroupedPathways() != null && !result.getGroupedPathways().isEmpty()) {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting {} consolidated grouped pathways to MongoDB...",
                    LogSanitizer.sanitize(pipelineId), result.getGroupedPathways().size());
            pathwayRepository.saveGroupedPathwaysBatch(result.getGroupedPathways());
        } else {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] 0 grouped pathways generated; skipping grouped batch insert",
                    LogSanitizer.sanitize(pipelineId));
        }

        if (result.getGraph() != null) {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting pathway graph ({} nodes, {} edges) to MongoDB...",
                    LogSanitizer.sanitize(pipelineId), result.getGraph().getNodes().size(), result.getGraph().getEdges().size());
            pathwayRepository.savePathwayGraph(result.getGraph());
        }
    }

    private List<KbObject> resolveBiologicalObjects(String pipelineId) {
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

    private static boolean hasValidObjectName(KbObject obj) {
        return obj != null && obj.getName() != null && !obj.getName().isBlank();
    }

    private static List<PathwayEvent> filterEventsByRestrictedObjects(
            List<PathwayEvent> events,
            List<String> restrictedObjects) {
        if (events == null || events.isEmpty() || restrictedObjects == null || restrictedObjects.isEmpty()) {
            return events;
        }
        Set<String> allowed = new HashSet<>();
        for (String name : restrictedObjects) {
            if (name != null && !name.isBlank()) {
                allowed.add(name.trim().toUpperCase());
            }
        }
        if (allowed.isEmpty()) {
            return events;
        }
        return events.stream()
                .filter(ev -> matchesAllowedObjects(ev, allowed))
                .toList();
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
