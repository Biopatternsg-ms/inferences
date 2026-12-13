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

import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.domain.model.PipelineStepUpdate;
import com.biopatternsg.domain.port.in.CreateInference;
import com.biopatternsg.domain.port.out.repositories.ConfigAndControlRepository;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class CreateInferenceUseCase implements CreateInference {

    private static final int DEFAULT_MAX_DEPTH = 10;
    private static final int MIN_MAX_DEPTH = 1;
    private static final int MAX_MAX_DEPTH = 20;

    private final InferenceRepository inferenceRepository;
    private final ConfigAndControlRepository configAndControlRepository;

    @Override
    public Inference execute(Inference inference, String userId) {
        boolean summarizeKb = inference.getSummarizeKb() == null || inference.getSummarizeKb();
        int maxDepth = resolveAndValidateMaxDepth(inference.getMaxDepth());
        List<String> startFirstRoles = resolveRolesOrDefault(inference.getStartFirstRoles(), List.of("LIGAND"));
        List<String> startSecondRoles = resolveRolesOrDefault(inference.getStartSecondRoles(), List.of("PROTEIN"));
        List<String> intermediateFirstRoles = resolveRolesOrDefault(inference.getIntermediateFirstRoles(), List.of("PROTEIN"));
        List<String> intermediateSecondRoles = resolveRolesOrDefault(inference.getIntermediateSecondRoles(), List.of("PROTEIN"));
        List<String> endFirstRoles = resolveRolesOrDefault(inference.getEndFirstRoles(), List.of("PROTEIN"));
        List<String> endSecondRoles = resolveRolesOrDefault(inference.getEndSecondRoles(), List.of("PROTEIN"));

        inference.setSummarizeKb(summarizeKb);
        inference.setMaxDepth(maxDepth);
        inference.setStartFirstRoles(startFirstRoles);
        inference.setStartSecondRoles(startSecondRoles);
        inference.setIntermediateFirstRoles(intermediateFirstRoles);
        inference.setIntermediateSecondRoles(intermediateSecondRoles);
        inference.setEndFirstRoles(endFirstRoles);
        inference.setEndSecondRoles(endSecondRoles);

        log.info("Saving inference configuration for pipeline: {} with summarizeKb: {}, maxDepth: {}, startRoles=[{}, {}], intermediateRoles=[{}, {}], endRoles=[{}, {}]",
                LogSanitizer.sanitize(inference.getPipelineId()),
                summarizeKb, maxDepth,
                LogSanitizer.sanitize(startFirstRoles), LogSanitizer.sanitize(startSecondRoles),
                LogSanitizer.sanitize(intermediateFirstRoles), LogSanitizer.sanitize(intermediateSecondRoles),
                LogSanitizer.sanitize(endFirstRoles), LogSanitizer.sanitize(endSecondRoles));
        Inference saved = inferenceRepository.save(inference);

        Map<String, String> metrics = new LinkedHashMap<>();
        metrics.put("Summarize KB", String.valueOf(summarizeKb));
        metrics.put("Max Depth", String.valueOf(maxDepth));
        metrics.put("Start First Roles", String.join(", ", startFirstRoles));
        metrics.put("Start Second Roles", String.join(", ", startSecondRoles));
        metrics.put("Intermediate First Roles", String.join(", ", intermediateFirstRoles));
        metrics.put("Intermediate Second Roles", String.join(", ", intermediateSecondRoles));
        metrics.put("End First Roles", String.join(", ", endFirstRoles));
        metrics.put("End Second Roles", String.join(", ", endSecondRoles));

        configAndControlRepository.updateStep(new PipelineStepUpdate(
                inference.getPipelineId(),
                "CONFIGURE_INFERENCES",
                "COMPLETED",
                userId,
                metrics
        ));
        return saved;
    }

    private static int resolveAndValidateMaxDepth(Integer requestedMaxDepth) {
        if (requestedMaxDepth == null) {
            return DEFAULT_MAX_DEPTH;
        }
        if (requestedMaxDepth < MIN_MAX_DEPTH || requestedMaxDepth > MAX_MAX_DEPTH) {
            throw new IllegalArgumentException("maxDepth must be between " + MIN_MAX_DEPTH + " and " + MAX_MAX_DEPTH);
        }
        return requestedMaxDepth;
    }

    private static List<String> resolveRolesOrDefault(List<String> roles, List<String> fallback) {
        return (roles != null && !roles.isEmpty()) ? roles : fallback;
    }
}
