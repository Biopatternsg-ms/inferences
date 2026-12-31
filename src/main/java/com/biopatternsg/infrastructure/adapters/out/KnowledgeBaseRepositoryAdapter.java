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
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository;
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseServiceRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import com.biopatternsg.infrastructure.mapper.PathwayMapper;
import com.biopatternsg.infrastructure.mongo.KbEventCollection;
import com.biopatternsg.infrastructure.mongo.KbObjectCollection;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class KnowledgeBaseRepositoryAdapter implements KnowledgeBaseRepository {

    private final KnowledgeBaseServiceRepository knowledgeBaseServiceRepository;

    @Override
    public List<PathwayEvent> findEventsByPipelineId(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return List.of();
        }

        if (knowledgeBaseServiceRepository != null) {
            log.info("Fetching kb_events from knowledge-base-service for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
            try {
                List<KbEvent> events = knowledgeBaseServiceRepository.getEventsByPipeline(pipelineId);
                if (events != null && !events.isEmpty()) {
                    log.info("Retrieved {} kb_events from knowledge-base-service for pipelineId: {}",
                            events.size(), LogSanitizer.sanitize(pipelineId));
                    return events.stream()
                            .map(KnowledgeBaseRepositoryAdapter::toPathwayEvent)
                            .toList();
                }
            } catch (Exception e) {
                log.warn("Could not retrieve events from knowledge-base-service for pipelineId {}: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            }
        }

        List<KbEventCollection> entities = KbEventCollection.list("pipelineId", pipelineId);
        if (!entities.isEmpty()) {
            log.info("Found {} kb_events in local MongoDB for pipelineId: {}",
                    entities.size(), LogSanitizer.sanitize(pipelineId));
            return entities.stream()
                    .map(PathwayMapper::kbEventCollectionToModel)
                    .toList();
        }

        return List.of();
    }

    @Override
    public List<KbObject> findObjectsByPipelineId(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return List.of();
        }

        if (knowledgeBaseServiceRepository != null) {
            log.info("Fetching kb_objects from knowledge-base-service for pipelineId: {}", LogSanitizer.sanitize(pipelineId));
            try {
                List<KbObject> objects = knowledgeBaseServiceRepository.getAllKbObjects(pipelineId);
                if (objects != null && !objects.isEmpty()) {
                    log.info("Retrieved {} kb_objects from knowledge-base-service for pipelineId: {}",
                            objects.size(), LogSanitizer.sanitize(pipelineId));
                    return objects;
                }
            } catch (Exception e) {
                log.warn("Could not retrieve kb_objects from knowledge-base-service for pipelineId {}: {}",
                        LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            }
        }

        List<KbObjectCollection> entities = KbObjectCollection.list("pipelineId", pipelineId);
        if (!entities.isEmpty()) {
            log.info("Found {} kb_objects in local MongoDB for pipelineId: {}",
                    entities.size(), LogSanitizer.sanitize(pipelineId));
            return entities.stream()
                    .map(PathwayMapper::kbObjectCollectionToModel)
                    .toList();
        }

        return List.of();
    }

    @Override
    public Map<String, List<String>> findPubmedMapByPipelineId(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank() || knowledgeBaseServiceRepository == null) {
            return Collections.emptyMap();
        }
        Map<String, List<String>> map = new LinkedHashMap<>();
        try {
            List<KbEvent> events = knowledgeBaseServiceRepository.getEventsByPipeline(pipelineId);
            if (events != null && !events.isEmpty()) {
                for (KbEvent ev : events) {
                    List<String> pmids = ev.pubmedIds() != null ? ev.pubmedIds() : List.of();
                    if (ev.id() != null && !ev.id().isBlank()) {
                        map.put(ev.id(), pmids);
                    }
                    String f = ev.first() != null ? ev.first().trim().toLowerCase() : "";
                    String r = ev.relation() != null ? ev.relation().trim().toLowerCase() : "";
                    String s = ev.second() != null ? ev.second().trim().toLowerCase() : "";
                    if (!f.isEmpty() && !r.isEmpty() && !s.isEmpty()) {
                        map.putIfAbsent(f + "|" + r + "|" + s, pmids);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not retrieve events from knowledge-base-service for pubmed map for pipelineId {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
        }
        return map;
    }

    private static PathwayEvent toPathwayEvent(KbEvent event) {
        return PathwayEvent.builder()
                .id(event.id())
                .first(event.first())
                .relation(event.relation())
                .second(event.second())
                .pubmedIds(event.pubmedIds() != null ? event.pubmedIds() : List.of())
                .build();
    }
}
