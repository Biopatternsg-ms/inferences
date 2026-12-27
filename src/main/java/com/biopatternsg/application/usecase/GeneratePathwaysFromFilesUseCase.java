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

import com.biopatternsg.domain.port.in.GeneratePathwaysFromFiles;
import com.biopatternsg.domain.port.out.PrologExecutionPort;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.Map;

/**
 * Use case for generating biological pathways from legacy physical Prolog files.
 *
 * @deprecated Legacy diagnostic/benchmark flow over static files. Use {@link RunPipelineInferenceUseCase} instead.
 */
@Deprecated(forRemoval = true)
@ApplicationScoped
@RequiredArgsConstructor
public class GeneratePathwaysFromFilesUseCase implements GeneratePathwaysFromFiles {

    private final PrologExecutionPort prologExecutionPort;

    @Override
    public Map<String, Object> generateFromFiles() {
        return prologExecutionPort.generatePathwaysFromFiles();
    }
}
