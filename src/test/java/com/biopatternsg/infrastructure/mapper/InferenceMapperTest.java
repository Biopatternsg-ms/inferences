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
package com.biopatternsg.infrastructure.mapper;

import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.infrastructure.dtos.InferenceRequestDTO;
import com.biopatternsg.infrastructure.dtos.InferenceResponseDTO;
import com.biopatternsg.infrastructure.mongo.InferenceCollection;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InferenceMapperTest {

    @Test
    void shouldNotAllowInstantiation() throws NoSuchMethodException {
        Constructor<InferenceMapper> ctor = InferenceMapper.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        InvocationTargetException ex = assertThrows(InvocationTargetException.class, ctor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, ex.getCause());
    }

    @Test
    void shouldReturnNullForNullInputs() {
        assertNull(InferenceMapper.requestToModel(null));
        assertNull(InferenceMapper.modelToResponse(null));
        assertNull(InferenceMapper.modelToCollection(null));
        assertNull(InferenceMapper.collectionToModel(null));
    }

    @Test
    void shouldMapRequestToModelWithDefaults() {
        InferenceRequestDTO dto = new InferenceRequestDTO();
        dto.setPipelineId("pipe-1");
        dto.setRestrictionLevel("RESTRICTED");
        dto.setStartFirstRoles(List.of(" ligand ", "LIGAND"));

        Inference model = InferenceMapper.requestToModel(dto);
        assertNotNull(model);
        assertEquals("pipe-1", model.getPipelineId());
        assertEquals("RESTRICTED", model.getRestrictionLevel());
        assertTrue(model.getSummarizeKb());
        assertEquals(10, model.getMaxDepth());
        assertEquals(List.of("LIGAND"), model.getStartFirstRoles());
        assertEquals(List.of("PROTEIN"), model.getStartSecondRoles());
    }

    @Test
    void shouldRoundTripModelCollectionAndResponse() {
        String hexId = new ObjectId().toHexString();
        Inference model = Inference.builder()
                .id(hexId)
                .pipelineId("pipe-2")
                .restrictionLevel("UNRESTRICTED")
                .summarizeKb(false)
                .maxDepth(4)
                .roles(Map.of("IL6", List.of("PROTEIN")))
                .closingObjects(List.of("STAT3"))
                .build();

        InferenceCollection collection = InferenceMapper.modelToCollection(model);
        assertNotNull(collection);
        assertEquals(hexId, collection.id.toHexString());
        assertEquals("pipe-2", collection.getPipelineId());

        Inference restored = InferenceMapper.collectionToModel(collection);
        assertNotNull(restored);
        assertEquals(hexId, restored.getId());
        assertEquals(4, restored.getMaxDepth());
        assertEquals(List.of("STAT3"), restored.getClosingObjects());

        InferenceResponseDTO response = InferenceMapper.modelToResponse(restored);
        assertNotNull(response);
        assertEquals(hexId, response.getId());
        assertEquals("pipe-2", response.getPipelineId());
        assertEquals(4, response.getMaxDepth());
    }
}
