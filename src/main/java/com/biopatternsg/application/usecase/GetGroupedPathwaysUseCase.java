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
import com.biopatternsg.domain.model.GroupedPathwaysQuery;
import com.biopatternsg.domain.port.in.GetGroupedPathways;
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository;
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
    private final KnowledgeBaseRepository knowledgeBaseRepository;

    @Override
    public GroupedPathwaysPage getGroupedPathways(GroupedPathwaysQuery query) {
        if (query == null || query.pipelineId() == null || query.pipelineId().isBlank()) {
            int safePage = query != null ? Math.max(query.page(), 0) : 0;
            int safeSize = query != null ? query.size() : 0;
            String pipelineId = query != null ? query.pipelineId() : null;
            return GroupedPathwaysPage.builder()
                    .pipelineId(pipelineId)
                    .totalRawPathways(0L)
                    .totalGroups(0L)
                    .availableLengths(List.of())
                    .availableStartObjects(List.of())
                    .availableEndObjects(List.of())
                    .page(safePage)
                    .size(safeSize)
                    .groups(List.of())
                    .build();
        }
        if (pathwayRepository == null) {
            throw new IllegalStateException("PathwayRepository is not configured");
        }

        String pipelineId = query.pipelineId();
        long totalGroups = pathwayRepository.countGroupedByPipelineId(query);
        List<GroupedPathway> groups = pathwayRepository.findGroupedByPipelineId(query);
        List<Integer> availableLengths = pathwayRepository.findDistinctGroupedLengthsByPipelineId(pipelineId);
        List<String> availableStartObjects = pathwayRepository.findDistinctGroupedStartObjectsByPipelineId(pipelineId);
        List<String> availableEndObjects = pathwayRepository.findDistinctGroupedEndObjectsByPipelineId(pipelineId);
        long totalRawPathways = pathwayRepository.countByPipelineId(pipelineId);

        PathwayRoleEnricher.enrichGroupedPathwayObjectsRoles(
                groups, PathwayRoleEnricher.resolveConfiguredRoleMap(pipelineId, knowledgeBaseRepository));

        return GroupedPathwaysPage.builder()
                .pipelineId(pipelineId)
                .totalRawPathways(totalRawPathways)
                .totalGroups(totalGroups)
                .availableLengths(availableLengths)
                .availableStartObjects(availableStartObjects)
                .availableEndObjects(availableEndObjects)
                .page(Math.max(query.page(), 0))
                .size(query.size())
                .groups(groups)
                .build();
    }
}
