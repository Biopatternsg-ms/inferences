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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InferenceQueryUseCasesTest {

    @Mock
    private InferenceRepository inferenceRepository;

    private Inference sampleInference;

    @BeforeEach
    void setUp() {
        sampleInference = Inference.builder()
                .id("60c72b2f9b1d8b2bad000001")
                .pipelineId("pipeline-123")
                .maxDepth(10)
                .build();
    }

    @Test
    void getByPipelineIdShouldReturnInferenceWhenFound() {
        GetInferenceByPipelineIdUseCase useCase = new GetInferenceByPipelineIdUseCase(inferenceRepository);
        when(inferenceRepository.findByPipelineId("pipeline-123")).thenReturn(Optional.of(sampleInference));

        Optional<Inference> result = useCase.execute("pipeline-123");

        assertTrue(result.isPresent());
        assertEquals("pipeline-123", result.get().getPipelineId());
        assertEquals(10, result.get().getMaxDepth());
    }

    @Test
    void getByIdShouldReturnInferenceWhenFound() {
        GetInferenceByIdUseCase useCase = new GetInferenceByIdUseCase(inferenceRepository);
        when(inferenceRepository.findById("60c72b2f9b1d8b2bad000001")).thenReturn(Optional.of(sampleInference));

        Optional<Inference> result = useCase.execute("60c72b2f9b1d8b2bad000001");

        assertTrue(result.isPresent());
        assertEquals("60c72b2f9b1d8b2bad000001", result.get().getId());
    }

    @Test
    void getAllInferencesShouldReturnAllItems() {
        GetAllInferencesUseCase useCase = new GetAllInferencesUseCase(inferenceRepository);
        when(inferenceRepository.findAllInferences()).thenReturn(List.of(sampleInference));

        List<Inference> list = useCase.execute();

        assertEquals(1, list.size());
        assertEquals("pipeline-123", list.get(0).getPipelineId());
    }
}
