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
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.GroupedPathwaysPage;
import com.biopatternsg.domain.port.in.GetGroupedPathways;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.List;

/**
 * Use case for querying filtered and paginated grouped pathways for a pipeline.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class GetGroupedPathwaysUseCase implements GetGroupedPathways {

    private final PathwayRepository pathwayRepository;
    private final InferenceRepository inferenceRepository;

    @Override
    public GroupedPathwaysPage getGroupedPathways(
            String pipelineId,
            String startObject,
            String endObject,
            String containsObject,
            Integer length,
            String search,
            Boolean favorite,
            int page,
            int size) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return GroupedPathwaysPage.builder()
                    .pipelineId(pipelineId)
                    .totalRawPathways(0L)
                    .totalGroups(0L)
                    .availableLengths(List.of())
                    .availableStartObjects(List.of())
                    .availableEndObjects(List.of())
                    .page(Math.max(page, 0))
                    .size(size)
                    .groups(List.of())
                    .build();
        }
        if (pathwayRepository == null) {
            throw new IllegalStateException("PathwayRepository is not configured");
        }

        long totalGroups = pathwayRepository.countGroupedByPipelineId(
                pipelineId, startObject, endObject, containsObject, length, search, favorite);
        List<GroupedPathway> groups = pathwayRepository.findGroupedByPipelineId(
                pipelineId, startObject, endObject, containsObject, length, search, favorite, page, size);
        List<Integer> availableLengths = pathwayRepository.findDistinctGroupedLengthsByPipelineId(pipelineId);
        List<String> availableStartObjects = pathwayRepository.findDistinctGroupedStartObjectsByPipelineId(pipelineId);
        List<String> availableEndObjects = pathwayRepository.findDistinctGroupedEndObjectsByPipelineId(pipelineId);
        long totalRawPathways = pathwayRepository.countByPipelineId(pipelineId);

        PathwayRoleEnricher.enrichGroupedPathwayObjectsRoles(
                groups, PathwayRoleEnricher.resolveConfiguredRoleMap(pipelineId, inferenceRepository));

        return GroupedPathwaysPage.builder()
                .pipelineId(pipelineId)
                .totalRawPathways(totalRawPathways)
                .totalGroups(totalGroups)
                .availableLengths(availableLengths)
                .availableStartObjects(availableStartObjects)
                .availableEndObjects(availableEndObjects)
                .page(Math.max(page, 0))
                .size(size)
                .groups(groups)
                .build();
    }
}
