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

import com.biopatternsg.application.services.PathwayGroupingService;
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.GroupedPathwayObject;
import com.biopatternsg.domain.model.GroupedPathwayStep;
import com.biopatternsg.domain.model.GroupedPathwayStepEvent;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayObject;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class PathwayGroupingServiceImpl implements PathwayGroupingService {

    @Override
    public List<GroupedPathway> buildGroupedPathways(
            String pipelineId,
            String user,
            List<BiologicalPathway> pathways,
            Map<String, String> roleOverrides,
            Map<String, List<String>> eventPubmedMap) {
        if (pathways == null || pathways.isEmpty()) {
            return List.of();
        }

        Map<String, GroupedPathway> groupsMap = new LinkedHashMap<>();
        Instant createdAt = Instant.now();

        for (BiologicalPathway pathway : pathways) {
            if (pathway == null || pathway.getEvents() == null || pathway.getEvents().isEmpty()) {
                continue;
            }
            List<PathwayEvent> events = pathway.getEvents();
            Map<String, String> pathwayObjectRoles = extractObjectRoles(pathway);

            int length = events.size();
            StringBuilder keyBuilder = new StringBuilder().append(length).append("|");
            List<String> orderedObjectNames = new ArrayList<>(length + 1);
            boolean isContiguousChain = buildGroupKeyAndOrderedObjects(events, length, keyBuilder, orderedObjectNames);

            String groupKey = keyBuilder.toString();
            String groupId = isContiguousChain
                    ? String.join("->", orderedObjectNames)
                    : keyBuilder.substring(keyBuilder.indexOf("|") + 1);

            GroupedPathway group = groupsMap.computeIfAbsent(groupKey,
                    k -> initializeGroup(pipelineId, user, groupId, length, orderedObjectNames,
                            events, pathwayObjectRoles, roleOverrides, createdAt));

            accumulatePathwayIntoGroup(group, events, roleOverrides, eventPubmedMap);
        }

        return new ArrayList<>(groupsMap.values());
    }

    private static Map<String, String> extractObjectRoles(BiologicalPathway pathway) {
        Map<String, String> pathwayObjectRoles = new LinkedHashMap<>();
        if (pathway.getObjects() != null) {
            for (PathwayObject po : pathway.getObjects()) {
                if (po != null && po.getName() != null && po.getRole() != null && !po.getRole().isBlank()) {
                    pathwayObjectRoles.put(po.getName(), po.getRole());
                }
            }
        }
        return pathwayObjectRoles;
    }

    private static boolean buildGroupKeyAndOrderedObjects(
            List<PathwayEvent> events,
            int length,
            StringBuilder keyBuilder,
            List<String> orderedObjectNames) {
        boolean isContiguousChain = true;
        for (int i = 0; i < length; i++) {
            PathwayEvent ev = events.get(i);
            String first = ev.getFirst() != null ? ev.getFirst() : "";
            String second = ev.getSecond() != null ? ev.getSecond() : "";
            if (i > 0) {
                keyBuilder.append(";");
                String prevSecond = events.get(i - 1).getSecond() != null ? events.get(i - 1).getSecond() : "";
                if (!first.equals(prevSecond)) {
                    isContiguousChain = false;
                }
            }
            keyBuilder.append(first).append("->").append(second);

            if (i == 0 || !first.equals(orderedObjectNames.get(orderedObjectNames.size() - 1))) {
                orderedObjectNames.add(first);
            }
            orderedObjectNames.add(second);
        }
        return isContiguousChain;
    }

    private static GroupedPathway initializeGroup(
            String pipelineId,
            String user,
            String groupId,
            int length,
            List<String> orderedObjectNames,
            List<PathwayEvent> events,
            Map<String, String> pathwayObjectRoles,
            Map<String, String> roleOverrides,
            Instant createdAt) {
        List<GroupedPathwayObject> objects = new ArrayList<>(orderedObjectNames.size());
        for (int i = 0; i < orderedObjectNames.size(); i++) {
            String name = orderedObjectNames.get(i);
            String role = (roleOverrides != null && roleOverrides.containsKey(name))
                    ? roleOverrides.get(name)
                    : pathwayObjectRoles.getOrDefault(name, "protein");
            objects.add(GroupedPathwayObject.builder()
                    .name(name)
                    .role(role)
                    .position(i + 1)
                    .build());
        }

        List<GroupedPathwayStep> steps = new ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            PathwayEvent ev = events.get(i);
            steps.add(GroupedPathwayStep.builder()
                    .position(i + 1)
                    .first(ev.getFirst())
                    .second(ev.getSecond())
                    .relations(new ArrayList<>())
                    .events(new ArrayList<>())
                    .build());
        }

        return GroupedPathway.builder()
                .pipelineId(pipelineId)
                .user(user)
                .groupId(groupId)
                .length(length)
                .startObject(events.get(0).getFirst())
                .endObject(events.get(length - 1).getSecond())
                .pathwaysCount(0)
                .objects(objects)
                .relations(new ArrayList<>())
                .steps(steps)
                .relationCombinations(new ArrayList<>())
                .eventIdCombinations(new ArrayList<>())
                .createdAt(createdAt)
                .build();
    }

    private static void accumulatePathwayIntoGroup(
            GroupedPathway group,
            List<PathwayEvent> events,
            Map<String, String> roleOverrides,
            Map<String, List<String>> eventPubmedMap) {
        group.setPathwaysCount(group.getPathwaysCount() + 1);

        for (GroupedPathwayObject obj : group.getObjects()) {
            if (roleOverrides != null && roleOverrides.containsKey(obj.getName())) {
                obj.setRole(roleOverrides.get(obj.getName()));
            }
        }

        int length = events.size();
        List<String> combination = new ArrayList<>(length);
        List<String> eventIdCombination = new ArrayList<>(length);

        for (int i = 0; i < length; i++) {
            PathwayEvent ev = events.get(i);
            String rel = ev.getRelation();
            String evId = ev.getId() != null ? ev.getId() : "";
            GroupedPathwayStep step = group.getSteps().get(i);

            if (rel != null && !rel.isBlank()) {
                if (!group.getRelations().contains(rel)) {
                    group.getRelations().add(rel);
                }
                if (!step.getRelations().contains(rel)) {
                    step.getRelations().add(rel);
                }
                List<String> pmids = resolvePubmedIds(ev, evId, rel, step, eventPubmedMap);
                mergeStepEvent(step, evId, rel, pmids);
                combination.add(rel);
            } else {
                combination.add("");
            }
            eventIdCombination.add(evId);
        }

        if (!group.getRelationCombinations().contains(combination)) {
            group.getRelationCombinations().add(combination);
        }
        if (!group.getEventIdCombinations().contains(eventIdCombination)) {
            group.getEventIdCombinations().add(eventIdCombination);
        }
    }

    private static List<String> resolvePubmedIds(
            PathwayEvent ev,
            String evId,
            String rel,
            GroupedPathwayStep step,
            Map<String, List<String>> eventPubmedMap) {
        if (ev.getPubmedIds() != null && !ev.getPubmedIds().isEmpty()) {
            return ev.getPubmedIds();
        }
        if (eventPubmedMap == null) {
            return List.of();
        }
        String compositeKey = (step.getFirst() != null ? step.getFirst().trim().toLowerCase() : "")
                + "|" + rel.trim().toLowerCase()
                + "|" + (step.getSecond() != null ? step.getSecond().trim().toLowerCase() : "");
        return eventPubmedMap.getOrDefault(evId, eventPubmedMap.getOrDefault(compositeKey, List.of()));
    }

    private static void mergeStepEvent(
            GroupedPathwayStep step,
            String evId,
            String rel,
            List<String> pmids) {
        GroupedPathwayStepEvent existingEvent = null;
        for (GroupedPathwayStepEvent se : step.getEvents()) {
            if (rel.equals(se.getRelation())) {
                existingEvent = se;
                break;
            }
        }
        if (existingEvent == null) {
            step.getEvents().add(GroupedPathwayStepEvent.builder()
                    .id(evId)
                    .relation(rel)
                    .pubmedIds(pmids != null ? new ArrayList<>(pmids) : new ArrayList<>())
                    .build());
            return;
        }
        if ((existingEvent.getId() == null || existingEvent.getId().isBlank()) && !evId.isBlank()) {
            existingEvent.setId(evId);
        }
        if (pmids != null) {
            for (String pmid : pmids) {
                if (!existingEvent.getPubmedIds().contains(pmid)) {
                    existingEvent.getPubmedIds().add(pmid);
                }
            }
        }
    }
}
