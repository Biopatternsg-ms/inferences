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

import com.biopatternsg.application.services.PathwayRoleEnricher;
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.port.in.GetPathways;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.List;

/**
 * Use case for querying and counting raw biological pathways for a pipeline.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class GetPathwaysUseCase implements GetPathways {

    private final PathwayRepository pathwayRepository;
    private final InferenceRepository inferenceRepository;

    @Override
    public List<BiologicalPathway> getPathways(
            String pipelineId,
            String startObject,
            String endObject,
            String containsObject,
            int page,
            int size) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return List.of();
        }
        if (pathwayRepository == null) {
            throw new IllegalStateException("PathwayRepository is not configured");
        }
        List<BiologicalPathway> pathways = pathwayRepository.findByPipelineId(
                pipelineId, startObject, endObject, containsObject, page, size);
        PathwayRoleEnricher.enrichPathwayObjectsRoles(
                pathways, PathwayRoleEnricher.resolveConfiguredRoleMap(pipelineId, inferenceRepository));
        return pathways;
    }

    @Override
    public long countPathways(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return 0L;
        }
        if (pathwayRepository == null) {
            throw new IllegalStateException("PathwayRepository is not configured");
        }
        return pathwayRepository.countByPipelineId(pipelineId);
    }
}
