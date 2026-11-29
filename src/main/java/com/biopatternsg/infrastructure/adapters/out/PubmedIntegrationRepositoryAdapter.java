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
import com.biopatternsg.domain.port.out.repositories.PubmedIntegrationRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import com.biopatternsg.infrastructure.clients.PubmedIntegrationHttpClient;
import com.biopatternsg.infrastructure.dtos.AlignedResultResponseDTO;
import com.biopatternsg.infrastructure.dtos.KbEventDTO;
import com.biopatternsg.infrastructure.dtos.KbEventsByRestrictionRequestDTO;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.util.Collections;
import java.util.List;

@Slf4j
@ApplicationScoped
public class PubmedIntegrationRepositoryAdapter implements PubmedIntegrationRepository {

    private final PubmedIntegrationHttpClient pubmedIntegrationHttpClient;

    @Inject
    public PubmedIntegrationRepositoryAdapter(@RestClient PubmedIntegrationHttpClient pubmedIntegrationHttpClient) {
        this.pubmedIntegrationHttpClient = pubmedIntegrationHttpClient;
    }

    @Override
    public List<KbEvent> getEventsByTerm(String pipelineId, String term) {
        if (pipelineId == null || pipelineId.isBlank() || term == null || term.isBlank()) {
            return Collections.emptyList();
        }

        try {
            List<KbEventDTO> dtos = pubmedIntegrationHttpClient.getKbEventsByTerm(pipelineId, term);
            if (dtos == null || dtos.isEmpty()) {
                log.debug("No events found in pubmed-integration for pipelineId: {} and term: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(term));
                return Collections.emptyList();
            }

            return dtos.stream()
                    .filter(java.util.Objects::nonNull)
                    .map(dto -> new KbEvent(
                            dto.id(),
                            dto.pipelineId(),
                            dto.first(),
                            dto.relation(),
                            dto.second(),
                            dto.pubmedIds()
                    ))
                    .toList();

        } catch (WebApplicationException e) {
            if (e.getResponse() != null && e.getResponse().getStatus() == 404) {
                log.debug("Events not found (404) in pubmed-integration for pipelineId: {} and term: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(term));
            } else {
                log.warn("Error calling pubmed-integration for pipelineId: {} and term: {}: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(term), LogSanitizer.sanitize(e.getMessage()));
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Unexpected error fetching events from pubmed-integration for pipelineId: {} and term: {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(term), LogSanitizer.sanitize(e.getMessage()));
            return Collections.emptyList();
        }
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
                    .filter(java.util.Objects::nonNull)
                    .map(dto -> new KbEvent(
                            dto.id(),
                            dto.pipelineId(),
                            dto.first(),
                            dto.relation(),
                            dto.second(),
                            dto.pubmedIds()
                    ))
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
    public List<KbEvent> getEventsByRestriction(String pipelineId, String restrictionLevel, List<String> alignedObjects) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return Collections.emptyList();
        }

        try {
            KbEventsByRestrictionRequestDTO request = new KbEventsByRestrictionRequestDTO(restrictionLevel, alignedObjects);
            List<KbEventDTO> dtos = pubmedIntegrationHttpClient.getKbEventsByRestriction(pipelineId, request);
            if (dtos == null || dtos.isEmpty()) {
                log.debug("No restricted events found in pubmed-integration for pipelineId: {} and level: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(restrictionLevel));
                return Collections.emptyList();
            }

            return dtos.stream()
                    .filter(java.util.Objects::nonNull)
                    .map(dto -> new KbEvent(
                            dto.id(),
                            dto.pipelineId(),
                            dto.first(),
                            dto.relation(),
                            dto.second(),
                            dto.pubmedIds()
                    ))
                    .toList();

        } catch (WebApplicationException e) {
            if (e.getResponse() != null && e.getResponse().getStatus() == 404) {
                log.debug("Restricted events not found (404) in pubmed-integration for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
            } else {
                log.warn("Error calling pubmed-integration for pipelineId: {} by restriction: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Unexpected error fetching restricted events from pubmed-integration for pipelineId: {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            return Collections.emptyList();
        }
    }

    @Override
    public List<com.biopatternsg.domain.model.KbObject> getAllKbObjects(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return Collections.emptyList();
        }

        try {
            List<com.biopatternsg.infrastructure.dtos.KbObjectDTO> dtos = pubmedIntegrationHttpClient.getAllKbObjects(pipelineId);
            if (dtos == null || dtos.isEmpty()) {
                log.debug("No kb_objects found in pubmed-integration for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
                return Collections.emptyList();
            }

            return dtos.stream()
                    .filter(java.util.Objects::nonNull)
                    .map(dto -> new com.biopatternsg.domain.model.KbObject(
                            dto.name(),
                            dto.synonyms() != null ? dto.synonyms() : Collections.emptyList(),
                            dto.biotypes() != null ? dto.biotypes() : Collections.emptyList(),
                            dto.roles() != null ? dto.roles() : Collections.emptyList()
                    ))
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

    @Override
    public void updateKbObjectRoles(String pipelineId, java.util.Map<String, List<String>> roles) {
        if (pipelineId == null || pipelineId.isBlank() || roles == null || roles.isEmpty()) {
            return;
        }

        try {
            pubmedIntegrationHttpClient.updateKbObjectRoles(pipelineId, roles);
            log.info("Updated roles in pubmed-integration for pipelineId: {}, count: {}", LogSanitizer.sanitize(pipelineId), roles.size());
        } catch (Exception e) {
            log.error("Error updating roles in pubmed-integration for pipelineId: {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()), e);
            throw new RuntimeException("Failed to update roles in pubmed-integration", e);
        }
    }

    @Override
    public void resetKbObjectRoles(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return;
        }

        try {
            pubmedIntegrationHttpClient.resetKbObjectRoles(pipelineId);
            log.info("Reset roles in pubmed-integration for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
        } catch (Exception e) {
            log.error("Error resetting roles in pubmed-integration for pipelineId: {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()), e);
            throw new RuntimeException("Failed to reset roles in pubmed-integration", e);
        }
    }

    @Override
    public List<String> getAlignedObjects(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return Collections.emptyList();
        }

        try {
            AlignedResultResponseDTO dto = pubmedIntegrationHttpClient.getAlignedResults(pipelineId);
            if (dto != null && dto.aligned() != null) {
                return dto.aligned();
            }
            return Collections.emptyList();
        } catch (WebApplicationException e) {
            if (e.getResponse() != null && e.getResponse().getStatus() == 404) {
                log.debug("Aligned results not found (404) in pubmed-integration for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
            } else {
                log.warn("Error calling pubmed-integration getAlignedResults for pipelineId: {}: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Unexpected error fetching aligned results from pubmed-integration for pipelineId: {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            return Collections.emptyList();
        }
    }
}
