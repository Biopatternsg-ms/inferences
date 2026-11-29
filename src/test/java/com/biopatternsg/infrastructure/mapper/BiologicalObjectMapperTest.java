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

import com.biopatternsg.domain.model.BiologicalObject;
import com.biopatternsg.infrastructure.dtos.BiologicalObjectDTO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class BiologicalObjectMapperTest {

    @Test
    void modelToResponseShouldReturnNullOnNullInput() {
        assertNull(BiologicalObjectMapper.modelToResponse(null));
    }

    @Test
    void modelToResponseShouldMapAllFields() {
        BiologicalObject domain = new BiologicalObject(
                "TP53",
                List.of("p53"),
                List.of("gene"),
                List.of("PROTEIN"),
                List.of("TRANSCRIPTION_FACTOR")
        );

        BiologicalObjectDTO dto = BiologicalObjectMapper.modelToResponse(domain);

        assertNotNull(dto);
        assertEquals("TP53", dto.name());
        assertEquals(List.of("p53"), dto.synonyms());
        assertEquals(List.of("gene"), dto.biotypes());
        assertEquals(List.of("PROTEIN"), dto.meshRoles());
        assertEquals(List.of("TRANSCRIPTION_FACTOR"), dto.roles());
    }
}
