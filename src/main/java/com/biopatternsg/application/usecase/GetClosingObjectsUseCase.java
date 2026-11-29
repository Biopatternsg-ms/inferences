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
import com.biopatternsg.domain.port.in.GetClosingObjects;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class GetClosingObjectsUseCase implements GetClosingObjects {

    private final InferenceRepository inferenceRepository;

    @Override
    public List<String> execute(String pipelineId) {
        log.info("Fetching closing objects for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
        if (pipelineId == null || pipelineId.isBlank()) {
            return Collections.emptyList();
        }
        return inferenceRepository.findByPipelineId(pipelineId)
                .map(Inference::getClosingObjects)
                .orElse(Collections.emptyList());
    }
}
