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
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.port.in.GetPathwayGraph;
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.Optional;

/**
 * Use case for retrieving the consolidated pathway graph for a pipeline.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class GetPathwayGraphUseCase implements GetPathwayGraph {

    private final PathwayRepository pathwayRepository;
    private final KnowledgeBaseRepository knowledgeBaseRepository;

    @Override
    public Optional<PathwayGraph> getPathwayGraph(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return Optional.empty();
        }
        if (pathwayRepository == null) {
            throw new IllegalStateException("PathwayRepository is not configured");
        }
        Optional<PathwayGraph> graphOpt = pathwayRepository.findGraphByPipelineId(pipelineId);
        graphOpt.ifPresent(graph -> PathwayRoleEnricher.enrichGraphNodesRoles(
                graph, PathwayRoleEnricher.resolveConfiguredRoleMap(pipelineId, knowledgeBaseRepository)));
        return graphOpt;
    }
}
