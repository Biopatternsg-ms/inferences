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
package com.biopatternsg.infrastructure.adapters.out;

import com.biopatternsg.domain.model.KbEvent;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.infrastructure.clients.KnowledgeBaseServiceHttpClient;
import com.biopatternsg.infrastructure.dtos.AlignedResultDTO;
import com.biopatternsg.infrastructure.dtos.KbConfigDTO;
import com.biopatternsg.infrastructure.dtos.KbEventDTO;
import com.biopatternsg.infrastructure.dtos.KbEventsByRestrictionRequestDTO;
import com.biopatternsg.infrastructure.dtos.KbObjectDTO;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KnowledgeBaseServiceRepositoryAdapterTest {

    @Mock
    private KnowledgeBaseServiceHttpClient knowledgeBaseServiceHttpClient;

    @InjectMocks
    private KnowledgeBaseServiceRepositoryAdapter adapter;

    @Test
    @DisplayName("getEventsByPipeline fetches kb-config, aligned-results and filtered kb-events by restriction preserving pubmedIds")
    void testGetEventsByPipeline_RestrictedSuccess() {
        KbEventDTO dto1 = new KbEventDTO("pipe-1", "BRCA1", "BINDS_TO", "RAD51", List.of("12345"));
        KbEventDTO dto2 = new KbEventDTO("pipe-1", "TP53", "ACTIVATES", "MDM2", List.of("67890"));
        when(knowledgeBaseServiceHttpClient.getKbConfig("pipe-1"))
                .thenReturn(new KbConfigDTO("cfg-1", "pipe-1", "VERY_RESTRICTED"));
        when(knowledgeBaseServiceHttpClient.getAlignedResults("pipe-1"))
                .thenReturn(new AlignedResultDTO("pipe-1", List.of("BRCA1", "RAD51", "TP53", "MDM2")));
        when(knowledgeBaseServiceHttpClient.getKbEventsByRestriction(
                "pipe-1",
                new KbEventsByRestrictionRequestDTO("VERY_RESTRICTED", List.of("BRCA1", "RAD51", "TP53", "MDM2"))))
                .thenReturn(List.of(dto1, dto2));

        List<KbEvent> result = adapter.getEventsByPipeline("pipe-1");

        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("BRCA1", result.get(0).first());
        assertEquals(List.of("12345"), result.get(0).pubmedIds());
        assertEquals("TP53", result.get(1).first());
        assertEquals(List.of("67890"), result.get(1).pubmedIds());
    }

    @Test
    @DisplayName("getEventsByPipeline skips aligned-results when restrictionLevel is UNRESTRICTED")
    void testGetEventsByPipeline_UnrestrictedSkipsAligned() {
        KbEventDTO dto = new KbEventDTO("pipe-u", "A", "association", "B", List.of("999"));
        when(knowledgeBaseServiceHttpClient.getKbConfig("pipe-u"))
                .thenReturn(new KbConfigDTO("cfg-u", "pipe-u", "UNRESTRICTED"));
        when(knowledgeBaseServiceHttpClient.getKbEventsByRestriction(
                "pipe-u",
                new KbEventsByRestrictionRequestDTO("UNRESTRICTED", List.of())))
                .thenReturn(List.of(dto));

        List<KbEvent> result = adapter.getEventsByPipeline("pipe-u");

        assertEquals(1, result.size());
        assertEquals(List.of("999"), result.get(0).pubmedIds());
        verify(knowledgeBaseServiceHttpClient, never()).getAlignedResults(anyString());
    }

    @Test
    @DisplayName("getEventsByPipeline handles empty or 404 response gracefully")
    void testGetEventsByPipeline_EmptyAnd404() {
        when(knowledgeBaseServiceHttpClient.getKbConfig("pipe-1"))
                .thenReturn(new KbConfigDTO("cfg-1", "pipe-1", "UNRESTRICTED"));
        when(knowledgeBaseServiceHttpClient.getKbEventsByRestriction(
                "pipe-1",
                new KbEventsByRestrictionRequestDTO("UNRESTRICTED", List.of())))
                .thenReturn(Collections.emptyList());
        assertTrue(adapter.getEventsByPipeline("pipe-1").isEmpty());

        Response response = Response.status(404).build();
        when(knowledgeBaseServiceHttpClient.getKbConfig("pipe-2"))
                .thenThrow(new WebApplicationException(response));
        assertTrue(adapter.getEventsByPipeline("pipe-2").isEmpty());

        assertTrue(adapter.getEventsByPipeline(null).isEmpty());
        assertTrue(adapter.getEventsByPipeline("   ").isEmpty());
    }

    @Test
    @DisplayName("getAllKbObjects calls restricted biological-objects endpoint and maps meshRoles and confirmedRoles")
    void testGetAllKbObjects_Success() {
        KbObjectDTO dto = new KbObjectDTO(
                "TP53", List.of("P53"), List.of("gene"), List.of("PROTEIN"), List.of("TRANSCRIPTION_FACTOR")
        );
        when(knowledgeBaseServiceHttpClient.getBiologicalObjects("pipe-1")).thenReturn(List.of(dto));

        List<KbObject> result = adapter.getAllKbObjects("pipe-1");

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("pipe-1", result.get(0).pipelineId());
        assertEquals("TP53", result.get(0).name());
        assertEquals(List.of("P53"), result.get(0).synonyms());
        assertEquals(List.of("gene"), result.get(0).biotypes());
        assertEquals(List.of("PROTEIN"), result.get(0).meshRoles());
        assertEquals(List.of("TRANSCRIPTION_FACTOR"), result.get(0).confirmedRoles());
        assertEquals(List.of("TRANSCRIPTION_FACTOR"), result.get(0).resolveActiveRoles());
    }

    @Test
    @DisplayName("getAllKbObjects handles empty or error gracefully")
    void testGetAllKbObjects_EmptyAndError() {
        assertTrue(adapter.getAllKbObjects(null).isEmpty());
        assertTrue(adapter.getAllKbObjects("  ").isEmpty());

        when(knowledgeBaseServiceHttpClient.getBiologicalObjects("pipe-1")).thenReturn(Collections.emptyList());
        assertTrue(adapter.getAllKbObjects("pipe-1").isEmpty());

        when(knowledgeBaseServiceHttpClient.getBiologicalObjects("pipe-err"))
                .thenThrow(new RuntimeException("Error"));
        assertTrue(adapter.getAllKbObjects("pipe-err").isEmpty());
    }
}
