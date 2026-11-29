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

import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.GroupedPathwayObject;
import com.biopatternsg.domain.model.GroupedPathwayStep;
import com.biopatternsg.domain.model.GroupedPathwayStepEvent;
import com.biopatternsg.domain.model.GroupedPathwaysPage;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.infrastructure.dtos.GroupedPathwayDTO;
import com.biopatternsg.infrastructure.dtos.GroupedPathwayObjectDTO;
import com.biopatternsg.infrastructure.dtos.GroupedPathwayStepDTO;
import com.biopatternsg.infrastructure.dtos.GroupedPathwayStepEventDTO;
import com.biopatternsg.infrastructure.dtos.GroupedPathwaysResponseDTO;
import com.biopatternsg.infrastructure.mongo.GroupedPathwayCollection;
import com.biopatternsg.infrastructure.mongo.GroupedPathwayObjectDocument;
import com.biopatternsg.infrastructure.mongo.GroupedPathwayStepDocument;
import com.biopatternsg.infrastructure.mongo.GroupedPathwayStepEventDocument;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Stateless pure utility mapper for {@link GroupedPathway}, {@link GroupedPathwaysPage},
 * and pathway grouping aggregations.
 */
public final class GroupedPathwayMapper {

    private GroupedPathwayMapper() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static GroupedPathwayCollection modelToCollection(GroupedPathway model) {
        if (model == null) {
            return null;
        }
        GroupedPathwayCollection entity = new GroupedPathwayCollection();
        if (model.getId() != null && ObjectId.isValid(model.getId())) {
            entity.id = new ObjectId(model.getId());
        }
        entity.setPipelineId(model.getPipelineId());
        entity.setUser(model.getUser());
        entity.setGroupId(model.getGroupId());
        entity.setLength(model.getLength());
        entity.setStartObject(model.getStartObject());
        entity.setEndObject(model.getEndObject());
        entity.setPathwaysCount(model.getPathwaysCount());
        entity.setRelations(model.getRelations() != null ? new ArrayList<>(model.getRelations()) : new ArrayList<>());
        entity.setRelationCombinations(model.getRelationCombinations() != null ? new ArrayList<>(model.getRelationCombinations()) : new ArrayList<>());
        entity.setEventIdCombinations(model.getEventIdCombinations() != null ? new ArrayList<>(model.getEventIdCombinations()) : new ArrayList<>());
        entity.setFavorite(model.isFavorite());
        entity.setObjects(model.getObjects() != null
                ? model.getObjects().stream().map(GroupedPathwayMapper::groupedObjectToDocument).toList()
                : new ArrayList<>());
        entity.setSteps(model.getSteps() != null
                ? model.getSteps().stream().map(GroupedPathwayMapper::groupedStepToDocument).toList()
                : new ArrayList<>());
        entity.setCreatedAt(model.getCreatedAt() != null ? model.getCreatedAt() : Instant.now());
        return entity;
    }

    public static List<GroupedPathwayCollection> modelToCollectionList(List<GroupedPathway> models) {
        if (models == null || models.isEmpty()) {
            return List.of();
        }
        return models.stream().map(GroupedPathwayMapper::modelToCollection).toList();
    }

    public static GroupedPathway collectionToModel(GroupedPathwayCollection entity) {
        if (entity == null) {
            return null;
        }
        List<GroupedPathwayObject> objects = entity.getObjects() != null
                ? entity.getObjects().stream().map(GroupedPathwayMapper::documentToGroupedObject).toList()
                : new ArrayList<>();

        List<GroupedPathwayStep> steps = entity.getSteps() != null
                ? entity.getSteps().stream().map(GroupedPathwayMapper::documentToGroupedStep).toList()
                : new ArrayList<>();

        return GroupedPathway.builder()
                .id(entity.id != null ? entity.id.toHexString() : null)
                .pipelineId(entity.getPipelineId())
                .user(entity.getUser())
                .groupId(entity.getGroupId())
                .length(entity.getLength() != null ? entity.getLength() : 0)
                .startObject(entity.getStartObject())
                .endObject(entity.getEndObject())
                .pathwaysCount(entity.getPathwaysCount() != null ? entity.getPathwaysCount() : 0)
                .objects(objects)
                .relations(entity.getRelations() != null ? new ArrayList<>(entity.getRelations()) : new ArrayList<>())
                .steps(steps)
                .relationCombinations(entity.getRelationCombinations() != null ? new ArrayList<>(entity.getRelationCombinations()) : new ArrayList<>())
                .eventIdCombinations(entity.getEventIdCombinations() != null ? new ArrayList<>(entity.getEventIdCombinations()) : new ArrayList<>())
                .favorite(entity.getFavorite() != null && entity.getFavorite())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    public static List<GroupedPathway> collectionToModelList(List<GroupedPathwayCollection> entities) {
        if (entities == null || entities.isEmpty()) {
            return List.of();
        }
        return entities.stream().map(GroupedPathwayMapper::collectionToModel).toList();
    }

    public static GroupedPathwayObjectDocument groupedObjectToDocument(GroupedPathwayObject obj) {
        if (obj == null) {
            return null;
        }
        return GroupedPathwayObjectDocument.builder()
                .name(obj.getName())
                .role(obj.getRole())
                .position(obj.getPosition())
                .build();
    }

    public static GroupedPathwayObject documentToGroupedObject(GroupedPathwayObjectDocument doc) {
        if (doc == null) {
            return null;
        }
        return GroupedPathwayObject.builder()
                .name(doc.getName())
                .role(doc.getRole())
                .position(doc.getPosition() != null ? doc.getPosition() : 0)
                .build();
    }

    public static GroupedPathwayStepDocument groupedStepToDocument(GroupedPathwayStep step) {
        if (step == null) {
            return null;
        }
        List<GroupedPathwayStepEventDocument> events = step.getEvents() != null
                ? step.getEvents().stream().map(GroupedPathwayMapper::groupedStepEventToDocument).toList()
                : new ArrayList<>();
        return GroupedPathwayStepDocument.builder()
                .position(step.getPosition())
                .first(step.getFirst())
                .second(step.getSecond())
                .relations(step.getRelations() != null ? new ArrayList<>(step.getRelations()) : new ArrayList<>())
                .events(events)
                .build();
    }

    public static GroupedPathwayStep documentToGroupedStep(GroupedPathwayStepDocument doc) {
        if (doc == null) {
            return null;
        }
        List<GroupedPathwayStepEvent> events = doc.getEvents() != null
                ? doc.getEvents().stream().map(GroupedPathwayMapper::documentToGroupedStepEvent).toList()
                : new ArrayList<>();
        return GroupedPathwayStep.builder()
                .position(doc.getPosition() != null ? doc.getPosition() : 0)
                .first(doc.getFirst())
                .second(doc.getSecond())
                .relations(doc.getRelations() != null ? new ArrayList<>(doc.getRelations()) : new ArrayList<>())
                .events(events)
                .build();
    }

    public static GroupedPathwayStepEventDocument groupedStepEventToDocument(GroupedPathwayStepEvent ev) {
        if (ev == null) {
            return null;
        }
        return GroupedPathwayStepEventDocument.builder()
                .id(ev.getId())
                .relation(ev.getRelation())
                .pubmedIds(ev.getPubmedIds() != null ? new ArrayList<>(ev.getPubmedIds()) : new ArrayList<>())
                .build();
    }

    public static GroupedPathwayStepEvent documentToGroupedStepEvent(GroupedPathwayStepEventDocument doc) {
        if (doc == null) {
            return null;
        }
        return GroupedPathwayStepEvent.builder()
                .id(doc.getId())
                .relation(doc.getRelation())
                .pubmedIds(doc.getPubmedIds() != null ? new ArrayList<>(doc.getPubmedIds()) : new ArrayList<>())
                .build();
    }

    public static GroupedPathwayDTO modelToResponse(GroupedPathway model) {
        if (model == null) {
            return null;
        }
        List<GroupedPathwayObjectDTO> objectsDTO = model.getObjects() != null
                ? model.getObjects().stream().map(GroupedPathwayMapper::objectModelToResponse).toList()
                : new ArrayList<>();

        List<GroupedPathwayStepDTO> stepsDTO = model.getSteps() != null
                ? model.getSteps().stream().map(GroupedPathwayMapper::stepModelToResponse).toList()
                : new ArrayList<>();

        return GroupedPathwayDTO.builder()
                .groupId(model.getGroupId())
                .length(model.getLength())
                .startObject(model.getStartObject())
                .endObject(model.getEndObject())
                .pathwaysCount(model.getPathwaysCount())
                .objects(objectsDTO)
                .relations(model.getRelations() != null ? new ArrayList<>(model.getRelations()) : new ArrayList<>())
                .steps(stepsDTO)
                .relationCombinations(model.getRelationCombinations() != null ? new ArrayList<>(model.getRelationCombinations()) : new ArrayList<>())
                .eventIdCombinations(model.getEventIdCombinations() != null ? new ArrayList<>(model.getEventIdCombinations()) : new ArrayList<>())
                .favorite(model.isFavorite())
                .build();
    }

    public static List<GroupedPathwayDTO> modelToResponseList(List<GroupedPathway> models) {
        if (models == null || models.isEmpty()) {
            return List.of();
        }
        return models.stream().map(GroupedPathwayMapper::modelToResponse).toList();
    }

    public static GroupedPathwaysResponseDTO modelToResponse(GroupedPathwaysPage pageModel) {
        if (pageModel == null) {
            return null;
        }
        List<GroupedPathwayDTO> groupDTOs = pageModel.getGroups() != null
                ? pageModel.getGroups().stream().map(GroupedPathwayMapper::modelToResponse).toList()
                : new ArrayList<>();

        List<Integer> lengths = pageModel.getAvailableLengths() != null
                ? new ArrayList<>(pageModel.getAvailableLengths())
                : new ArrayList<>();

        List<String> startObjects = pageModel.getAvailableStartObjects() != null
                ? new ArrayList<>(pageModel.getAvailableStartObjects())
                : new ArrayList<>();
        List<String> endObjects = pageModel.getAvailableEndObjects() != null
                ? new ArrayList<>(pageModel.getAvailableEndObjects())
                : new ArrayList<>();

        return GroupedPathwaysResponseDTO.builder()
                .pipelineId(pageModel.getPipelineId())
                .totalRawPathways(pageModel.getTotalRawPathways())
                .totalGroups((int) pageModel.getTotalGroups())
                .availableLengths(lengths)
                .availableStartObjects(startObjects)
                .availableEndObjects(endObjects)
                .page(pageModel.getPage())
                .size(pageModel.getSize())
                .groups(groupDTOs)
                .build();
    }

    /**
     * Groups biological pathways that share the exact same length and the exact same
     * ordered sequence of objects across every transition step, consolidating all
     * relations per step and across the group.
     */
    public static List<GroupedPathwayDTO> groupPathways(
            List<BiologicalPathway> pathways,
            Map<String, String> roleOverrides) {
        return groupPathways(pathways, roleOverrides, Collections.emptyMap());
    }

    public static List<GroupedPathwayDTO> groupPathways(
            List<BiologicalPathway> pathways,
            Map<String, String> roleOverrides,
            Map<String, List<String>> eventPubmedMap) {
        if (pathways == null || pathways.isEmpty()) {
            return List.of();
        }

        Map<String, GroupAccumulator> groupsMap = new LinkedHashMap<>();

        for (BiologicalPathway pathway : pathways) {
            if (pathway == null) {
                continue;
            }
            List<PathwayEvent> events = extractOrderedEvents(pathway);
            if (events.isEmpty()) {
                continue;
            }

            Map<String, String> pathwayObjectRoles = extractObjectRoles(pathway);
            int length = events.size();
            StringBuilder keyBuilder = new StringBuilder();
            keyBuilder.append(length).append("|");

            List<String> orderedObjectNames = new ArrayList<>(length + 1);
            boolean isContiguousChain = buildGroupKeyAndObjects(events, length, keyBuilder, orderedObjectNames);

            String groupKey = keyBuilder.toString();
            String groupId = isContiguousChain
                    ? String.join("->", orderedObjectNames)
                    : keyBuilder.substring(keyBuilder.indexOf("|") + 1);

            GroupAccumulator acc = groupsMap.computeIfAbsent(groupKey,
                    k -> new GroupAccumulator(groupId, length, orderedObjectNames, events, eventPubmedMap));

            acc.addPathway(events, pathwayObjectRoles, roleOverrides);
        }

        List<GroupedPathwayDTO> result = new ArrayList<>(groupsMap.size());
        for (GroupAccumulator acc : groupsMap.values()) {
            result.add(acc.toDTO());
        }
        return result;
    }

    public static GroupedPathwaysResponseDTO toGroupedPathwaysResponseDTO(
            String pipelineId,
            List<BiologicalPathway> pathways,
            Map<String, String> roleOverrides,
            int page,
            int size) {
        return toGroupedPathwaysResponseDTO(pipelineId, pathways, roleOverrides, Collections.emptyMap(), page, size);
    }

    public static GroupedPathwaysResponseDTO toGroupedPathwaysResponseDTO(
            String pipelineId,
            List<BiologicalPathway> pathways,
            Map<String, String> roleOverrides,
            Map<String, List<String>> eventPubmedMap,
            int page,
            int size) {
        List<BiologicalPathway> safePathways = pathways != null ? pathways : List.of();
        Map<String, List<String>> safePubmedMap = eventPubmedMap != null ? eventPubmedMap : Collections.emptyMap();
        List<GroupedPathwayDTO> allGroups = groupPathways(safePathways, roleOverrides, safePubmedMap);

        Set<Integer> distinctLengths = new TreeSet<>();
        Set<String> distinctStartObjects = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> distinctEndObjects = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (GroupedPathwayDTO g : allGroups) {
            if (g.getLength() != null) {
                distinctLengths.add(g.getLength());
            }
            if (g.getStartObject() != null) {
                distinctStartObjects.add(g.getStartObject());
            }
            if (g.getEndObject() != null) {
                distinctEndObjects.add(g.getEndObject());
            }
        }

        List<GroupedPathwayDTO> pagedGroups = paginateGroups(allGroups, page, size);

        return GroupedPathwaysResponseDTO.builder()
                .pipelineId(pipelineId)
                .totalRawPathways((long) safePathways.size())
                .totalGroups(allGroups.size())
                .availableLengths(new ArrayList<>(distinctLengths))
                .availableStartObjects(new ArrayList<>(distinctStartObjects))
                .availableEndObjects(new ArrayList<>(distinctEndObjects))
                .page(Math.max(page, 0))
                .size(size)
                .groups(pagedGroups)
                .build();
    }

    private static GroupedPathwayObjectDTO objectModelToResponse(GroupedPathwayObject obj) {
        return GroupedPathwayObjectDTO.builder()
                .name(obj.getName())
                .role(obj.getRole())
                .position(obj.getPosition())
                .build();
    }

    private static GroupedPathwayStepDTO stepModelToResponse(GroupedPathwayStep step) {
        List<GroupedPathwayStepEventDTO> eventDTOs = step.getEvents() != null
                ? step.getEvents().stream().map(GroupedPathwayMapper::stepEventModelToResponse).toList()
                : new ArrayList<>();
        return GroupedPathwayStepDTO.builder()
                .position(step.getPosition())
                .first(step.getFirst())
                .second(step.getSecond())
                .relations(step.getRelations() != null ? new ArrayList<>(step.getRelations()) : new ArrayList<>())
                .events(eventDTOs)
                .build();
    }

    private static GroupedPathwayStepEventDTO stepEventModelToResponse(GroupedPathwayStepEvent ev) {
        return GroupedPathwayStepEventDTO.builder()
                .id(ev.getId())
                .relation(ev.getRelation())
                .pubmedIds(ev.getPubmedIds() != null ? new ArrayList<>(ev.getPubmedIds()) : new ArrayList<>())
                .build();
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

    private static boolean buildGroupKeyAndObjects(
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

    private static List<GroupedPathwayDTO> paginateGroups(List<GroupedPathwayDTO> allGroups, int page, int size) {
        if (page < 0 || size <= 0) {
            return allGroups;
        }
        int totalGroups = allGroups.size();
        int fromIndex = page * size;
        if (fromIndex >= totalGroups) {
            return List.of();
        }
        return allGroups.subList(fromIndex, Math.min(fromIndex + size, totalGroups));
    }

    private static List<PathwayEvent> extractOrderedEvents(BiologicalPathway pathway) {
        if (pathway.getEvents() != null && !pathway.getEvents().isEmpty()) {
            return pathway.getEvents();
        }
        String raw = pathway.getRawPattern();
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        String[] segments = raw.split(";");
        List<PathwayEvent> parsed = new ArrayList<>(segments.length);
        int pos = 1;
        for (String seg : segments) {
            if (seg == null || seg.isBlank()) {
                continue;
            }
            String[] parts = seg.split(",");
            if (parts.length >= 3) {
                parsed.add(PathwayEvent.builder()
                        .first(stripQuotes(parts[0].trim()))
                        .relation(stripQuotes(parts[1].trim()))
                        .second(stripQuotes(parts[2].trim()))
                        .position(pos++)
                        .build());
            }
        }
        return parsed;
    }

    private static String stripQuotes(String value) {
        if (value == null) {
            return "";
        }
        if (value.length() >= 2 && value.startsWith("'") && value.endsWith("'")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static final class GroupAccumulator {
        private final String groupId;
        private final int length;
        private final String startObject;
        private final String endObject;
        private final List<String> orderedObjectNames;
        private final Map<String, List<String>> eventPubmedMap;
        private final Map<String, String> objectRoles = new LinkedHashMap<>();
        private final Set<String> allRelations = new LinkedHashSet<>();
        private final List<StepAccumulator> stepAccumulators;
        private final Set<List<String>> relationCombinations = new LinkedHashSet<>();
        private final Set<List<String>> eventIdCombinations = new LinkedHashSet<>();
        private int pathwaysCount = 0;

        private GroupAccumulator(
                String groupId,
                int length,
                List<String> orderedObjectNames,
                List<PathwayEvent> templateEvents,
                Map<String, List<String>> eventPubmedMap) {
            this.groupId = groupId;
            this.length = length;
            this.orderedObjectNames = orderedObjectNames;
            this.eventPubmedMap = eventPubmedMap != null ? eventPubmedMap : Collections.emptyMap();
            this.startObject = templateEvents.get(0).getFirst();
            this.endObject = templateEvents.get(templateEvents.size() - 1).getSecond();
            this.stepAccumulators = new ArrayList<>(length);
            for (int i = 0; i < length; i++) {
                PathwayEvent ev = templateEvents.get(i);
                this.stepAccumulators.add(new StepAccumulator(i + 1, ev.getFirst(), ev.getSecond()));
            }
        }

        private void addPathway(
                List<PathwayEvent> events,
                Map<String, String> pathwayObjectRoles,
                Map<String, String> roleOverrides) {
            this.pathwaysCount++;

            for (String objName : orderedObjectNames) {
                if (roleOverrides != null && roleOverrides.containsKey(objName)) {
                    objectRoles.put(objName, roleOverrides.get(objName));
                } else if (!objectRoles.containsKey(objName)) {
                    objectRoles.put(objName, pathwayObjectRoles.getOrDefault(objName, "protein"));
                }
            }

            List<String> combination = new ArrayList<>(events.size());
            List<String> eventIdCombination = new ArrayList<>(events.size());

            for (int i = 0; i < events.size(); i++) {
                PathwayEvent ev = events.get(i);
                String rel = ev.getRelation();
                String evId = ev.getId() != null ? ev.getId() : "";
                if (rel != null && !rel.isBlank()) {
                    allRelations.add(rel);
                    StepAccumulator stepAcc = stepAccumulators.get(i);
                    List<String> pmids = ev.getPubmedIds() != null && !ev.getPubmedIds().isEmpty()
                            ? ev.getPubmedIds()
                            : eventPubmedMap.getOrDefault(evId,
                                    eventPubmedMap.getOrDefault(
                                            (stepAcc.first != null ? stepAcc.first.trim().toLowerCase() : "") + "|" +
                                                    rel.trim().toLowerCase() + "|" +
                                                    (stepAcc.second != null ? stepAcc.second.trim().toLowerCase() : ""),
                                            List.of()
                                    )
                            );
                    stepAcc.addEvent(rel, evId, pmids);
                    combination.add(rel);
                    eventIdCombination.add(evId);
                } else {
                    combination.add("");
                    eventIdCombination.add(evId);
                }
            }
            relationCombinations.add(combination);
            eventIdCombinations.add(eventIdCombination);
        }

        private GroupedPathwayDTO toDTO() {
            List<GroupedPathwayObjectDTO> objectsDTO = new ArrayList<>(orderedObjectNames.size());
            for (int i = 0; i < orderedObjectNames.size(); i++) {
                String name = orderedObjectNames.get(i);
                objectsDTO.add(GroupedPathwayObjectDTO.builder()
                        .name(name)
                        .role(objectRoles.getOrDefault(name, "protein"))
                        .position(i + 1)
                        .build());
            }

            List<GroupedPathwayStepDTO> stepsDTO = new ArrayList<>(stepAccumulators.size());
            for (StepAccumulator stepAcc : stepAccumulators) {
                stepsDTO.add(GroupedPathwayStepDTO.builder()
                        .position(stepAcc.position)
                        .first(stepAcc.first)
                        .second(stepAcc.second)
                        .relations(new ArrayList<>(stepAcc.relations))
                        .events(new ArrayList<>(stepAcc.eventsByRelation.values()))
                        .build());
            }

            return GroupedPathwayDTO.builder()
                    .groupId(groupId)
                    .length(length)
                    .startObject(startObject)
                    .endObject(endObject)
                    .pathwaysCount(pathwaysCount)
                    .objects(objectsDTO)
                    .relations(new ArrayList<>(allRelations))
                    .steps(stepsDTO)
                    .relationCombinations(new ArrayList<>(relationCombinations))
                    .eventIdCombinations(new ArrayList<>(eventIdCombinations))
                    .build();
        }
    }

    private static final class StepAccumulator {
        private final int position;
        private final String first;
        private final String second;
        private final Set<String> relations = new LinkedHashSet<>();
        private final Map<String, GroupedPathwayStepEventDTO> eventsByRelation = new LinkedHashMap<>();

        private StepAccumulator(int position, String first, String second) {
            this.position = position;
            this.first = first;
            this.second = second;
        }

        private void addEvent(String relation, String eventId, List<String> pubmedIds) {
            if (relation != null && !relation.isBlank()) {
                relations.add(relation);
                GroupedPathwayStepEventDTO existing = eventsByRelation.get(relation);
                if (existing == null) {
                    eventsByRelation.put(relation, GroupedPathwayStepEventDTO.builder()
                            .id(eventId)
                            .relation(relation)
                            .pubmedIds(pubmedIds != null ? new ArrayList<>(pubmedIds) : new ArrayList<>())
                            .build());
                } else {
                    if ((existing.getId() == null || existing.getId().isBlank()) && eventId != null && !eventId.isBlank()) {
                        existing.setId(eventId);
                    }
                    if (pubmedIds != null && !pubmedIds.isEmpty()) {
                        for (String pmid : pubmedIds) {
                            if (!existing.getPubmedIds().contains(pmid)) {
                                existing.getPubmedIds().add(pmid);
                            }
                        }
                    }
                }
            }
        }
    }
}
