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

import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.GroupedPathwaysPage;
import com.biopatternsg.infrastructure.dtos.GroupedPathwaysResponseDTO;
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

class GroupedPathwayMapperTest {

    @Test
    void shouldNotAllowInstantiation() throws NoSuchMethodException {
        Constructor<GroupedPathwayMapper> ctor = GroupedPathwayMapper.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        InvocationTargetException ex = assertThrows(InvocationTargetException.class, ctor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, ex.getCause());
    }

    @Test
    void shouldReturnNullAndEmptyListsForNullInputs() {
        assertNull(GroupedPathwayMapper.modelToCollection(null));
        assertNull(GroupedPathwayMapper.collectionToModel(null));
        assertNull(GroupedPathwayMapper.groupedObjectToDocument(null));
        assertNull(GroupedPathwayMapper.documentToGroupedObject(null));
        assertNull(GroupedPathwayMapper.groupedStepToDocument(null));
        assertNull(GroupedPathwayMapper.documentToGroupedStep(null));
        assertNull(GroupedPathwayMapper.groupedStepEventToDocument(null));
        assertNull(GroupedPathwayMapper.documentToGroupedStepEvent(null));
        assertNull(GroupedPathwayMapper.modelToResponse((GroupedPathway) null));
        assertNull(GroupedPathwayMapper.modelToResponse((GroupedPathwaysPage) null));
        assertTrue(GroupedPathwayMapper.modelToCollectionList(null).isEmpty());
        assertTrue(GroupedPathwayMapper.collectionToModelList(null).isEmpty());
        assertTrue(GroupedPathwayMapper.modelToResponseList(null).isEmpty());
        assertTrue(GroupedPathwayMapper.groupPathways(null, Map.of()).isEmpty());
    }

    @Test
    void shouldMapEmptyPageSafely() {
        GroupedPathwaysResponseDTO dto = GroupedPathwayMapper.toGroupedPathwaysResponseDTO("p-empty", null, Map.of(), 0, 20);
        assertNotNull(dto);
        assertEquals("p-empty", dto.getPipelineId());
        assertEquals(0L, dto.getTotalRawPathways());
        assertEquals(0, dto.getTotalGroups());
        assertTrue(dto.getGroups().isEmpty());
    }
}
