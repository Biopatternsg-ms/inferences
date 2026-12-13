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
import com.biopatternsg.infrastructure.clients.PubmedIntegrationHttpClient;
import com.biopatternsg.infrastructure.dtos.KbEventDTO;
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
class PubmedIntegrationRepositoryAdapterTest {

    @Mock
    private PubmedIntegrationHttpClient pubmedIntegrationHttpClient;

    @InjectMocks
    private PubmedIntegrationRepositoryAdapter adapter;

    @Test
    @DisplayName("getEventsByPipeline maps DTOs to domain KbEvent correctly")
    void testGetEventsByPipeline_Success() {
        KbEventDTO dto1 = new KbEventDTO("pipe-1", "BRCA1", "BINDS_TO", "RAD51", List.of("12345"));
        KbEventDTO dto2 = new KbEventDTO("pipe-1", "TP53", "ACTIVATES", "MDM2", List.of("67890"));
        when(pubmedIntegrationHttpClient.getKbEventsByPipeline("pipe-1")).thenReturn(List.of(dto1, dto2));

        List<KbEvent> result = adapter.getEventsByPipeline("pipe-1");

        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("BRCA1", result.get(0).first());
        assertEquals("TP53", result.get(1).first());
    }

    @Test
    @DisplayName("getEventsByPipeline handles empty or 404 response gracefully")
    void testGetEventsByPipeline_EmptyAnd404() {
        when(pubmedIntegrationHttpClient.getKbEventsByPipeline("pipe-1")).thenReturn(Collections.emptyList());
        assertTrue(adapter.getEventsByPipeline("pipe-1").isEmpty());

        Response response = Response.status(404).build();
        when(pubmedIntegrationHttpClient.getKbEventsByPipeline("pipe-2"))
                .thenThrow(new WebApplicationException(response));
        assertTrue(adapter.getEventsByPipeline("pipe-2").isEmpty());

        assertTrue(adapter.getEventsByPipeline(null).isEmpty());
        assertTrue(adapter.getEventsByPipeline("   ").isEmpty());
    }

    @Test
    @DisplayName("getAllKbObjects maps meshRoles and confirmedRoles to domain KbObject correctly")
    void testGetAllKbObjects_Success() {
        KbObjectDTO dto = new KbObjectDTO(
                "TP53", List.of("P53"), List.of("gene"), List.of("PROTEIN"), List.of("TRANSCRIPTION_FACTOR")
        );
        when(pubmedIntegrationHttpClient.getAllKbObjects("pipe-1")).thenReturn(List.of(dto));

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

        when(pubmedIntegrationHttpClient.getAllKbObjects("pipe-1")).thenReturn(Collections.emptyList());
        assertTrue(adapter.getAllKbObjects("pipe-1").isEmpty());

        when(pubmedIntegrationHttpClient.getAllKbObjects("pipe-err"))
                .thenThrow(new RuntimeException("Error"));
        assertTrue(adapter.getAllKbObjects("pipe-err").isEmpty());
    }
}
