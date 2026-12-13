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
import com.biopatternsg.domain.port.out.repositories.PubmedIntegrationRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import com.biopatternsg.infrastructure.clients.PubmedIntegrationHttpClient;
import com.biopatternsg.infrastructure.dtos.KbEventDTO;
import com.biopatternsg.infrastructure.dtos.KbObjectDTO;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Slf4j
@ApplicationScoped
public class PubmedIntegrationRepositoryAdapter implements PubmedIntegrationRepository {

    private final PubmedIntegrationHttpClient pubmedIntegrationHttpClient;

    @Inject
    public PubmedIntegrationRepositoryAdapter(@RestClient PubmedIntegrationHttpClient pubmedIntegrationHttpClient) {
        this.pubmedIntegrationHttpClient = pubmedIntegrationHttpClient;
    }

    @Override
    public List<KbEvent> getEventsByPipeline(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return Collections.emptyList();
        }

        try {
            List<KbEventDTO> dtos = pubmedIntegrationHttpClient.getKbEventsByPipeline(pipelineId);
            if (dtos == null || dtos.isEmpty()) {
                log.debug("No events found in pubmed-integration for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
                return Collections.emptyList();
            }

            return dtos.stream()
                    .filter(Objects::nonNull)
                    .map(PubmedIntegrationRepositoryAdapter::toKbEvent)
                    .toList();

        } catch (WebApplicationException e) {
            if (e.getResponse() != null && e.getResponse().getStatus() == 404) {
                log.debug("Events not found (404) in pubmed-integration for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
            } else {
                log.warn("Error calling pubmed-integration for pipelineId: {}: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Unexpected error fetching events from pubmed-integration for pipelineId: {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            return Collections.emptyList();
        }
    }

    @Override
    public List<KbObject> getAllKbObjects(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return Collections.emptyList();
        }

        try {
            List<KbObjectDTO> dtos = pubmedIntegrationHttpClient.getAllKbObjects(pipelineId);
            if (dtos == null || dtos.isEmpty()) {
                log.debug("No kb_objects found in pubmed-integration for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
                return Collections.emptyList();
            }

            return dtos.stream()
                    .filter(Objects::nonNull)
                    .map(dto -> toKbObject(pipelineId, dto))
                    .toList();

        } catch (WebApplicationException e) {
            if (e.getResponse() != null && e.getResponse().getStatus() == 404) {
                log.debug("KB objects not found (404) in pubmed-integration for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
            } else {
                log.warn("Error calling pubmed-integration getAllKbObjects for pipelineId: {}: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Unexpected error fetching kb_objects from pubmed-integration for pipelineId: {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            return Collections.emptyList();
        }
    }

    private static KbEvent toKbEvent(KbEventDTO dto) {
        return new KbEvent(
                dto.id(),
                dto.pipelineId(),
                dto.first(),
                dto.relation(),
                dto.second(),
                dto.pubmedIds()
        );
    }

    private static KbObject toKbObject(String pipelineId, KbObjectDTO dto) {
        return new KbObject(
                pipelineId,
                dto.name(),
                dto.synonyms() != null ? dto.synonyms() : Collections.emptyList(),
                dto.biotypes() != null ? dto.biotypes() : Collections.emptyList(),
                dto.meshRoles() != null ? dto.meshRoles() : Collections.emptyList(),
                dto.confirmedRoles() != null ? dto.confirmedRoles() : Collections.emptyList()
        );
    }
}
