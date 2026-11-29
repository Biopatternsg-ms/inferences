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

import com.biopatternsg.domain.model.GraphEdge;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.infrastructure.dtos.PathwayGraphResponseDTO;
import com.biopatternsg.infrastructure.mongo.PathwayGraphCollection;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PathwayGraphMapperTest {

    @Test
    void shouldNotAllowInstantiation() throws NoSuchMethodException {
        Constructor<PathwayGraphMapper> ctor = PathwayGraphMapper.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        InvocationTargetException ex = assertThrows(InvocationTargetException.class, ctor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, ex.getCause());
    }

    @Test
    void shouldReturnNullForNullInputs() {
        assertNull(PathwayGraphMapper.modelToCollection(null));
        assertNull(PathwayGraphMapper.collectionToModel(null));
        assertNull(PathwayGraphMapper.edgeToDocument(null));
        assertNull(PathwayGraphMapper.documentToEdge(null));
        assertNull(PathwayGraphMapper.modelToResponse(null));
        assertNull(PathwayGraphMapper.nodeToResponse(null));
        assertNull(PathwayGraphMapper.edgeToResponse(null));
    }

    @Test
    void shouldRoundTripGraphAndResponse() {
        PathwayGraph graph = PathwayGraph.builder()
                .pipelineId("p-1")
                .user("u-1")
                .totalPathways(3)
                .executionTimeMs(45L)
                .nodes(List.of(new PathwayObject("IL6", "ligand")))
                .edges(List.of(new GraphEdge("IL6", "activates", "STAT3", 2L)))
                .build();

        PathwayGraphCollection collection = PathwayGraphMapper.modelToCollection(graph);
        assertNotNull(collection);
        PathwayGraph restored = PathwayGraphMapper.collectionToModel(collection);
        assertNotNull(restored);
        assertEquals("p-1", restored.getPipelineId());

        PathwayGraphResponseDTO dto = PathwayGraphMapper.modelToResponse(restored);
        assertNotNull(dto);
        assertEquals(1, dto.getNodes().size());
        assertEquals("Ligand", dto.getNodes().get(0).getType());
        assertEquals(1, dto.getEdges().size());
        assertEquals("activates", dto.getEdges().get(0).getInteraction());
    }
}
