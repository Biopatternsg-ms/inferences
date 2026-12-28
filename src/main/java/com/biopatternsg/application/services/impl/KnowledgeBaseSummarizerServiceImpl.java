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
package com.biopatternsg.application.services.impl;

import com.biopatternsg.application.services.KnowledgeBaseSummarizerService;
import com.biopatternsg.domain.model.PathwayEvent;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Default implementation of {@link KnowledgeBaseSummarizerService}.
 */
@ApplicationScoped
public class KnowledgeBaseSummarizerServiceImpl implements KnowledgeBaseSummarizerService {

    @Override
    public List<PathwayEvent> summarize(List<PathwayEvent> events) {
        if (events == null) {
            return Collections.emptyList();
        }
        Map<String, PathwayEvent> uniqueEvents = new LinkedHashMap<>();
        for (PathwayEvent event : events) {
            mergeSummarizedEvent(uniqueEvents, event);
        }
        return new ArrayList<>(uniqueEvents.values());
    }

    @Override
    public String normalizeRelation(String relation) {
        if (relation == null) {
            return "association";
        }
        String clean = relation.toLowerCase().trim().replace("-", "_").replace(" ", "_");
        return switch (clean) {
            case "cause", "induce", "stimulate", "stimulation", "activate",
                 "up_regulate", "promote", "enhance", "increase" -> "positive_correlation";
            case "inhibit", "inhibition", "suppress", "down_regulate", "repress",
                 "block", "decrease", "prevent", "prevention", "reduce" -> "negative_correlation";
            case "interact", "complex", "colocalize" -> "bind";
            default -> clean;
        };
    }

    private void mergeSummarizedEvent(Map<String, PathwayEvent> uniqueEvents, PathwayEvent event) {
        if (event == null) {
            return;
        }
        String normalizedRel = normalizeRelation(event.getRelation());
        String key = event.getFirst() + "|" + normalizedRel + "|" + event.getSecond();
        PathwayEvent existing = uniqueEvents.get(key);
        if (existing == null) {
            uniqueEvents.put(key, PathwayEvent.builder()
                    .id(event.getId())
                    .first(event.getFirst())
                    .relation(normalizedRel)
                    .second(event.getSecond())
                    .pubmedIds(event.getPubmedIds() != null ? new ArrayList<>(event.getPubmedIds()) : new ArrayList<>())
                    .build());
            return;
        }
        appendUniquePubmedIds(existing.getPubmedIds(), event.getPubmedIds());
    }

    private static void appendUniquePubmedIds(List<String> target, List<String> incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return;
        }
        for (String pmid : incoming) {
            if (!target.contains(pmid)) {
                target.add(pmid);
            }
        }
    }
}
