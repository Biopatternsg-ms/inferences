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
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetClosingObjectsUseCaseTest {

    @Mock
    private InferenceRepository inferenceRepository;

    @Test
    void executeShouldReturnSavedClosingObjectsOrEmptyList() {
        GetClosingObjectsUseCase useCase = new GetClosingObjectsUseCase(inferenceRepository);
        when(inferenceRepository.findByPipelineId("pipe-saved")).thenReturn(Optional.of(
                Inference.builder().closingObjects(List.of("TP53", "MDM2")).build()
        ));
        when(inferenceRepository.findByPipelineId("pipe-none")).thenReturn(Optional.empty());

        assertEquals(List.of("TP53", "MDM2"), useCase.execute("pipe-saved"));
        assertEquals(Collections.emptyList(), useCase.execute("pipe-none"));
        assertEquals(Collections.emptyList(), useCase.execute("   "));
        assertEquals(Collections.emptyList(), useCase.execute(null));
    }
}
