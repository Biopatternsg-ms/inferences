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
package com.biopatternsg.domain.model;

import com.biopatternsg.infrastructure.dtos.FindRolesRequestDTO;
import com.biopatternsg.infrastructure.dtos.InferenceRequestDTO;
import com.biopatternsg.infrastructure.dtos.InferenceResponseDTO;
import com.biopatternsg.infrastructure.dtos.PathwayGraphEdgeDTO;
import com.biopatternsg.infrastructure.dtos.PathwayGraphNodeDTO;
import com.biopatternsg.infrastructure.dtos.PathwayGraphResponseDTO;
import com.biopatternsg.infrastructure.dtos.PathwayInferenceRequestDTO;
import com.biopatternsg.infrastructure.dtos.PathwayInferenceResponseDTO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExplicitToStringTest {

    @Test
    void inferenceAndDtosShouldImplementExplicitToString() {
        List<Object> instances = List.of(
                Inference.builder().pipelineId("p-1").restrictionLevel("RESTRICTED").build(),
                FindRolesRequestDTO.builder().pipelineId("p-1").build(),
                InferenceRequestDTO.builder().pipelineId("p-1").restrictionLevel("RESTRICTED").build(),
                InferenceResponseDTO.builder().pipelineId("p-1").build(),
                PathwayGraphEdgeDTO.builder().first("A").relation("bind").second("B").build(),
                PathwayGraphNodeDTO.builder().name("A").role("ligand").build(),
                PathwayGraphResponseDTO.builder().pipelineId("p-1").build(),
                PathwayInferenceRequestDTO.builder().pipelineId("p-1").build(),
                PathwayInferenceResponseDTO.builder().status("OK").pipelineId("p-1").build()
        );

        for (Object instance : instances) {
            String str = instance.toString();
            String defaultPrefix = instance.getClass().getName() + "@";
            assertFalse(str.startsWith(defaultPrefix),
                    () -> instance.getClass().getSimpleName() + " should not use Object.toString()");
            assertTrue(str.contains(instance.getClass().getSimpleName()),
                    () -> instance.getClass().getSimpleName() + ".toString() should include class name");
        }
    }
}
