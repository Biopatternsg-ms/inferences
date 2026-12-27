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
import com.biopatternsg.domain.port.in.GetInferenceById;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * @deprecated Not consumed by any service or UI client. Use {@link GetInferenceByPipelineIdUseCase} instead.
 */
@Deprecated(forRemoval = true)
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class GetInferenceByIdUseCase implements GetInferenceById {

    private final InferenceRepository inferenceRepository;

    @Override
    public Optional<Inference> execute(String id) {
        log.info("Fetching inference by id: {}", LogSanitizer.sanitize(id));
        return inferenceRepository.findById(id);
    }
}
