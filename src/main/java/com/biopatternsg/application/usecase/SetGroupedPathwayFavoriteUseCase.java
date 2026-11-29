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

import com.biopatternsg.domain.port.in.SetGroupedPathwayFavorite;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

/**
 * Use case for toggling the favorite status of a grouped pathway.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SetGroupedPathwayFavoriteUseCase implements SetGroupedPathwayFavorite {

    private final PathwayRepository pathwayRepository;

    @Override
    public boolean setGroupedPathwayFavorite(String pipelineId, String groupId, boolean favorite) {
        if (pipelineId == null || pipelineId.isBlank() || groupId == null || groupId.isBlank()) {
            return false;
        }
        if (pathwayRepository == null) {
            throw new IllegalStateException("PathwayRepository is not configured");
        }
        return pathwayRepository.updateGroupedPathwayFavorite(pipelineId, groupId, favorite);
    }
}
