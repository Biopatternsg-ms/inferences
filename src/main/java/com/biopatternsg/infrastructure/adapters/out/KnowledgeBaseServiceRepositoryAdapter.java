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
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseServiceRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import com.biopatternsg.infrastructure.clients.KnowledgeBaseServiceHttpClient;
import com.biopatternsg.infrastructure.dtos.AlignedResultDTO;
import com.biopatternsg.infrastructure.dtos.KbConfigDTO;
import com.biopatternsg.infrastructure.dtos.KbEventDTO;
import com.biopatternsg.infrastructure.dtos.KbEventsByRestrictionRequestDTO;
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
public class KnowledgeBaseServiceRepositoryAdapter implements KnowledgeBaseServiceRepository {

    private static final String UNRESTRICTED = "UNRESTRICTED";
    private static final String NO_RESTRICTED = "NO_RESTRICTED";

    private final KnowledgeBaseServiceHttpClient knowledgeBaseServiceHttpClient;

    @Inject
    public KnowledgeBaseServiceRepositoryAdapter(@RestClient KnowledgeBaseServiceHttpClient knowledgeBaseServiceHttpClient) {
        this.knowledgeBaseServiceHttpClient = knowledgeBaseServiceHttpClient;
    }

    @Override
    public List<KbEvent> getEventsByPipeline(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return Collections.emptyList();
        }

        try {
            KbConfigDTO config = knowledgeBaseServiceHttpClient.getKbConfig(pipelineId);
            String restrictionLevel = config != null ? config.restrictionLevel() : null;
            List<String> alignedObjects = resolveAlignedObjects(pipelineId, restrictionLevel);

            List<KbEventDTO> dtos = knowledgeBaseServiceHttpClient.getKbEventsByRestriction(
                    pipelineId,
                    new KbEventsByRestrictionRequestDTO(restrictionLevel, alignedObjects)
            );
            if (dtos == null || dtos.isEmpty()) {
                log.debug("No restricted events found in knowledge-base-service for pipelineId: {} (restrictionLevel: {})",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(restrictionLevel));
                return Collections.emptyList();
            }

            return dtos.stream()
                    .filter(Objects::nonNull)
                    .map(KnowledgeBaseServiceRepositoryAdapter::toKbEvent)
                    .toList();

        } catch (WebApplicationException e) {
            if (e.getResponse() != null && e.getResponse().getStatus() == 404) {
                log.debug("KB config or restricted events not found (404) in knowledge-base-service for pipelineId: {}",
                        LogSanitizer.sanitize(pipelineId));
            } else {
                log.warn("Error calling knowledge-base-service restricted events for pipelineId: {}: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Unexpected error fetching restricted events from knowledge-base-service for pipelineId: {}: {}",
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
            List<KbObjectDTO> dtos = knowledgeBaseServiceHttpClient.getBiologicalObjects(pipelineId);
            if (dtos == null || dtos.isEmpty()) {
                log.debug("No biological objects found in knowledge-base-service for pipelineId: {}",
                        LogSanitizer.sanitize(pipelineId));
                return Collections.emptyList();
            }

            return dtos.stream()
                    .filter(Objects::nonNull)
                    .map(dto -> toKbObject(pipelineId, dto))
                    .toList();

        } catch (WebApplicationException e) {
            if (e.getResponse() != null && e.getResponse().getStatus() == 404) {
                log.debug("Biological objects not found (404) in knowledge-base-service for pipelineId: {}",
                        LogSanitizer.sanitize(pipelineId));
            } else {
                log.warn("Error calling knowledge-base-service getBiologicalObjects for pipelineId: {}: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Unexpected error fetching biological objects from knowledge-base-service for pipelineId: {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            return Collections.emptyList();
        }
    }

    private List<String> resolveAlignedObjects(String pipelineId, String restrictionLevel) {
        if (isUnrestricted(restrictionLevel)) {
            return List.of();
        }
        AlignedResultDTO alignedResult = knowledgeBaseServiceHttpClient.getAlignedResults(pipelineId);
        return alignedResult != null && alignedResult.aligned() != null
                ? alignedResult.aligned()
                : List.of();
    }

    private static boolean isUnrestricted(String restrictionLevel) {
        return restrictionLevel == null
                || restrictionLevel.isBlank()
                || UNRESTRICTED.equalsIgnoreCase(restrictionLevel)
                || NO_RESTRICTED.equalsIgnoreCase(restrictionLevel);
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
