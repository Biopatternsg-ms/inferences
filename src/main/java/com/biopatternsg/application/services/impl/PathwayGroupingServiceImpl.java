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
import com.biopatternsg.domain.model.PathwayGroupingRequest;
import com.biopatternsg.domain.model.PathwayObject;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class PathwayGroupingServiceImpl implements PathwayGroupingService {

    private record GroupKeyMetadata(String groupKey, String groupId, List<String> orderedObjectNames) {
    }

    private record GroupInitContext(
            String pipelineId,
            String user,
            String groupId,
            List<String> orderedObjectNames,
            List<PathwayEvent> events,
            Map<String, String> pathwayObjectRoles,
            Map<String, String> roleOverrides,
            Instant createdAt
    ) {
    }

    private record StepEventContext(
            GroupedPathwayStep step,
            String eventId,
            String relation,
            List<String> pubmedIds
    ) {
    }

    @Override
    public List<GroupedPathway> buildGroupedPathways(PathwayGroupingRequest request) {
        if (request == null || request.pathways().isEmpty()) {
            return List.of();
        }

        Map<String, GroupedPathway> groupsMap = new LinkedHashMap<>();
        Instant createdAt = Instant.now();

        for (BiologicalPathway pathway : request.pathways()) {
            if (pathway == null || pathway.getEvents() == null || pathway.getEvents().isEmpty()) {
                continue;
            }
            List<PathwayEvent> events = pathway.getEvents();
            Map<String, String> pathwayObjectRoles = extractObjectRoles(pathway);
            GroupKeyMetadata meta = buildGroupKeyAndOrderedObjects(events);

            GroupInitContext initCtx = new GroupInitContext(
                    request.pipelineId(), request.user(), meta.groupId(),
                    meta.orderedObjectNames(), events, pathwayObjectRoles,
                    request.roleOverrides(), createdAt);

            GroupedPathway group = groupsMap.computeIfAbsent(meta.groupKey(), k -> initializeGroup(initCtx));
            accumulatePathwayIntoGroup(group, events, request);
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

    private static GroupKeyMetadata buildGroupKeyAndOrderedObjects(List<PathwayEvent> events) {
        int length = events.size();
        StringBuilder keyBuilder = new StringBuilder().append(length).append("|");
        List<String> orderedObjectNames = new ArrayList<>(length + 1);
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

        String groupKey = keyBuilder.toString();
        String groupId = isContiguousChain
                ? String.join("->", orderedObjectNames)
                : keyBuilder.substring(keyBuilder.indexOf("|") + 1);
        return new GroupKeyMetadata(groupKey, groupId, orderedObjectNames);
    }

    private static GroupedPathway initializeGroup(GroupInitContext ctx) {
        int length = ctx.events().size();
        List<GroupedPathwayObject> objects = new ArrayList<>(ctx.orderedObjectNames().size());
        for (int i = 0; i < ctx.orderedObjectNames().size(); i++) {
            String name = ctx.orderedObjectNames().get(i);
            String role = ctx.roleOverrides().containsKey(name)
                    ? ctx.roleOverrides().get(name)
                    : ctx.pathwayObjectRoles().getOrDefault(name, "protein");
            objects.add(GroupedPathwayObject.builder()
                    .name(name)
                    .role(role)
                    .position(i + 1)
                    .build());
        }

        List<GroupedPathwayStep> steps = new ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            PathwayEvent ev = ctx.events().get(i);
            steps.add(GroupedPathwayStep.builder()
                    .position(i + 1)
                    .first(ev.getFirst())
                    .second(ev.getSecond())
                    .relations(new ArrayList<>())
                    .events(new ArrayList<>())
                    .build());
        }

        return GroupedPathway.builder()
                .pipelineId(ctx.pipelineId())
                .user(ctx.user())
                .groupId(ctx.groupId())
                .length(length)
                .startObject(ctx.events().get(0).getFirst())
                .endObject(ctx.events().get(length - 1).getSecond())
                .pathwaysCount(0)
                .objects(objects)
                .relations(new ArrayList<>())
                .steps(steps)
                .relationCombinations(new ArrayList<>())
                .eventIdCombinations(new ArrayList<>())
                .createdAt(ctx.createdAt())
                .build();
    }

    private static void accumulatePathwayIntoGroup(
            GroupedPathway group,
            List<PathwayEvent> events,
            PathwayGroupingRequest request) {
        group.setPathwaysCount(group.getPathwaysCount() + 1);

        for (GroupedPathwayObject obj : group.getObjects()) {
            if (request.roleOverrides().containsKey(obj.getName())) {
                obj.setRole(request.roleOverrides().get(obj.getName()));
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
                List<String> pmids = resolvePubmedIds(ev, step, request.eventPubmedMap());
                mergeStepEvent(new StepEventContext(step, evId, rel, pmids));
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
            GroupedPathwayStep step,
            Map<String, List<String>> eventPubmedMap) {
        if (ev.getPubmedIds() != null && !ev.getPubmedIds().isEmpty()) {
            return ev.getPubmedIds();
        }
        if (eventPubmedMap == null || eventPubmedMap.isEmpty()) {
            return List.of();
        }
        String evId = ev.getId() != null ? ev.getId() : "";
        String rel = ev.getRelation() != null ? ev.getRelation().trim().toLowerCase() : "";
        String compositeKey = (step.getFirst() != null ? step.getFirst().trim().toLowerCase() : "")
                + "|" + rel
                + "|" + (step.getSecond() != null ? step.getSecond().trim().toLowerCase() : "");
        return eventPubmedMap.getOrDefault(evId, eventPubmedMap.getOrDefault(compositeKey, List.of()));
    }

    private static void mergeStepEvent(StepEventContext ctx) {
        GroupedPathwayStepEvent existingEvent = null;
        for (GroupedPathwayStepEvent se : ctx.step().getEvents()) {
            if (ctx.relation().equals(se.getRelation())) {
                existingEvent = se;
                break;
            }
        }
        if (existingEvent == null) {
            ctx.step().getEvents().add(GroupedPathwayStepEvent.builder()
                    .id(ctx.eventId())
                    .relation(ctx.relation())
                    .pubmedIds(ctx.pubmedIds() != null ? new ArrayList<>(ctx.pubmedIds()) : new ArrayList<>())
                    .build());
            return;
        }
        if ((existingEvent.getId() == null || existingEvent.getId().isBlank()) && !ctx.eventId().isBlank()) {
            existingEvent.setId(ctx.eventId());
        }
        if (ctx.pubmedIds() != null) {
            for (String pmid : ctx.pubmedIds()) {
                if (!existingEvent.getPubmedIds().contains(pmid)) {
                    existingEvent.getPubmedIds().add(pmid);
                }
            }
        }
    }
}
