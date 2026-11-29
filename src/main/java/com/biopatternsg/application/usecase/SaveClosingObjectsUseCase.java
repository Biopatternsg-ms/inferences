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

import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.domain.model.PipelineInferenceCommand;
import com.biopatternsg.domain.model.PipelineStepUpdate;
import com.biopatternsg.domain.model.SaveClosingObjectsCommand;
import com.biopatternsg.domain.port.in.RunPipelineInference;
import com.biopatternsg.domain.port.in.SaveClosingObjects;
import com.biopatternsg.domain.port.out.repositories.ConfigAndControlRepository;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class SaveClosingObjectsUseCase implements SaveClosingObjects {

    private static final String STEP_SELECT_CLOSING_OBJECTS = "SELECT_CLOSING_OBJECTS";
    private static final String STEP_INFER_PATHWAYS = "INFER_PATHWAYS";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String STATUS_FAILED = "FAILED";

    private final InferenceRepository inferenceRepository;
    private final ConfigAndControlRepository configAndControlRepository;
    private final RunPipelineInference runPipelineInference;

    @Override
    public DynamicExecutionResult execute(SaveClosingObjectsCommand command) {
        if (command == null || command.pipelineId() == null || command.pipelineId().isBlank()) {
            throw new IllegalArgumentException("PipelineId must not be null or blank");
        }
        String pipelineId = command.pipelineId();
        List<String> closingObjects = command.closingObjects();
        Boolean summarizeKb = command.summarizeKb();
        Integer maxDepth = command.maxDepth();
        String userId = command.userId();

        log.info("Executing SaveClosingObjects for pipelineId: {}, closingObjects count: {}, summarizeKb: {}, maxDepth: {}, userId: {}",
                LogSanitizer.sanitize(pipelineId), closingObjects.size(),
                LogSanitizer.sanitize(summarizeKb), LogSanitizer.sanitize(maxDepth), LogSanitizer.sanitize(userId));

        List<String> sanitizedClosing = closingObjects.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .distinct()
                .toList();

        boolean effectiveSummarize = Boolean.TRUE.equals(summarizeKb);
        int effectiveDepth = (maxDepth != null && maxDepth > 0) ? maxDepth : 5;

        Optional<Inference> inferenceOpt = inferenceRepository.findByPipelineId(pipelineId);
        if (inferenceOpt.isPresent()) {
            Inference inference = inferenceOpt.get();
            inference.setClosingObjects(new ArrayList<>(sanitizedClosing));
            effectiveSummarize = resolveSummarize(summarizeKb, inference);
            effectiveDepth = resolveDepth(maxDepth, inference);
            inferenceRepository.save(inference);
        } else {
            log.warn("No inference document found for pipelineId: {} when saving closing objects", LogSanitizer.sanitize(pipelineId));
        }

        PipelineInferenceCommand inferenceCommand = new PipelineInferenceCommand(
                pipelineId, userId, null, sanitizedClosing, effectiveSummarize, effectiveDepth);
        notifySelectClosingCompleted(pipelineId, userId, sanitizedClosing);
        notifyInferInProgress(inferenceCommand);

        DynamicExecutionResult result;
        try {
            result = runPipelineInference.runPipelineInference(inferenceCommand);
        } catch (Throwable t) {
            handleInferenceFailure(pipelineId, userId, t);
            throw wrapOrRethrow(t);
        }

        notifyInferCompleted(inferenceCommand, result);
        return result;
    }

    @Override
    public List<String> getClosingObjects(String pipelineId) {
        log.info("Fetching closing objects for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
        if (pipelineId == null || pipelineId.isBlank()) {
            return Collections.emptyList();
        }
        return inferenceRepository.findByPipelineId(pipelineId)
                .map(Inference::getClosingObjects)
                .orElse(Collections.emptyList());
    }

    private static boolean resolveSummarize(Boolean summarizeKb, Inference inference) {
        if (summarizeKb != null) {
            inference.setSummarizeKb(summarizeKb);
            return summarizeKb;
        }
        if (inference.getSummarizeKb() != null) {
            return inference.getSummarizeKb();
        }
        inference.setSummarizeKb(true);
        return true;
    }

    private static int resolveDepth(Integer maxDepth, Inference inference) {
        if (maxDepth != null && maxDepth > 0) {
            inference.setMaxDepth(maxDepth);
            return maxDepth;
        }
        if (inference.getMaxDepth() != null && inference.getMaxDepth() > 0) {
            return inference.getMaxDepth();
        }
        inference.setMaxDepth(5);
        return 5;
    }

    private void notifySelectClosingCompleted(String pipelineId, String userId, List<String> sanitizedClosing) {
        Map<String, String> closingMetrics = new LinkedHashMap<>();
        closingMetrics.put("closingObjectsCount", String.valueOf(sanitizedClosing.size()));
        closingMetrics.put("statusMessage", sanitizedClosing.isEmpty()
                ? "No closing filter applied (all terminal objects valid)"
                : "Target closing objects confirmed: " + sanitizedClosing.size());
        try {
            configAndControlRepository.updateStep(new PipelineStepUpdate(
                    pipelineId, STEP_SELECT_CLOSING_OBJECTS, STATUS_COMPLETED, userId, closingMetrics));
        } catch (Exception e) {
            log.warn("Failed updating step {} in config-and-control for pipeline {}: {}",
                    STEP_SELECT_CLOSING_OBJECTS, LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
        }
    }

    private void notifyInferInProgress(PipelineInferenceCommand cmd) {
        try {
            configAndControlRepository.updateStep(new PipelineStepUpdate(
                    cmd.pipelineId(), STEP_INFER_PATHWAYS, STATUS_IN_PROGRESS, cmd.user(),
                    Map.of(
                            "statusMessage", "Inference execution triggered in SWI-Prolog",
                            "summarizeKb", String.valueOf(cmd.summarizeKb()),
                            "maxDepth", String.valueOf(cmd.maxDepth())
                    )));
        } catch (Exception e) {
            log.warn("Failed setting step {} to IN_PROGRESS in config-and-control for pipeline {}: {}",
                    STEP_INFER_PATHWAYS, LogSanitizer.sanitize(cmd.pipelineId()), LogSanitizer.sanitize(e.getMessage()));
        }
    }

    private void handleInferenceFailure(String pipelineId, String userId, Throwable t) {
        String errorType = t.getClass().getSimpleName();
        String errorMsg = t.getMessage() != null ? t.getMessage() : errorType;
        log.error("Fatal error ({}) executing pathway inference for pipelineId {}: {}",
                errorType, LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(errorMsg), t);
        try {
            configAndControlRepository.updateStep(new PipelineStepUpdate(
                    pipelineId, STEP_INFER_PATHWAYS, STATUS_FAILED, userId,
                    Map.of(
                            "statusMessage", "Inference failed (" + errorType + "): " + errorMsg,
                            "error", errorMsg
                    )));
        } catch (Throwable ex) {
            log.warn("Failed marking step {} as FAILED in config-and-control: {}",
                    STEP_INFER_PATHWAYS, LogSanitizer.sanitize(ex.getMessage()));
        }
    }

    private void notifyInferCompleted(PipelineInferenceCommand cmd, DynamicExecutionResult result) {
        Map<String, String> inferenceMetrics = new LinkedHashMap<>();
        int pathwaysCount = result.getPathways() != null ? result.getPathways().size() : 0;
        int nodesCount = result.getGraph() != null && result.getGraph().getNodes() != null ? result.getGraph().getNodes().size() : 0;
        int edgesCount = result.getGraph() != null && result.getGraph().getEdges() != null ? result.getGraph().getEdges().size() : 0;

        inferenceMetrics.put("pathwaysCount", String.valueOf(pathwaysCount));
        inferenceMetrics.put("graphNodesCount", String.valueOf(nodesCount));
        inferenceMetrics.put("graphEdgesCount", String.valueOf(edgesCount));
        inferenceMetrics.put("executionTimeMs", String.valueOf(result.getExecutionTimeMs()));
        inferenceMetrics.put("summarizeKb", String.valueOf(cmd.summarizeKb()));
        inferenceMetrics.put("maxDepth", String.valueOf(cmd.maxDepth()));
        inferenceMetrics.put("statusMessage", "Pathway inference completed successfully");

        try {
            configAndControlRepository.updateStep(new PipelineStepUpdate(
                    cmd.pipelineId(), STEP_INFER_PATHWAYS, STATUS_COMPLETED, cmd.user(), inferenceMetrics));
        } catch (Exception e) {
            log.warn("Failed setting step {} to COMPLETED in config-and-control for pipeline {}: {}",
                    STEP_INFER_PATHWAYS, LogSanitizer.sanitize(cmd.pipelineId()), LogSanitizer.sanitize(e.getMessage()));
        }
    }

    private static RuntimeException wrapOrRethrow(Throwable t) {
        if (t instanceof RuntimeException re) {
            return re;
        }
        if (t instanceof Error err) {
            throw err;
        }
        String errorMsg = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
        return new RuntimeException("Pathway inference failed: " + errorMsg, t);
    }
}
