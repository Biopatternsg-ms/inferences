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

import com.biopatternsg.application.services.DynamicInferenceService;
import com.biopatternsg.application.services.KnowledgeBaseSummarizerService;
import com.biopatternsg.application.services.PathwayAssemblyService;
import com.biopatternsg.application.services.PathwayGraphConsolidationService;
import com.biopatternsg.application.services.PathwayGroupingService;
import com.biopatternsg.application.services.PathwayRoleEnricher;
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.DomainBuildContext;
import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.DynamicInferenceInput;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.domain.model.PathwayAssemblyRequest;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayGraphBuildRequest;
import com.biopatternsg.domain.model.PathwayGroupingRequest;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.domain.model.PrologDynamicExecutionRequest;
import com.biopatternsg.domain.model.PrologExtractedEvents;
import com.biopatternsg.domain.port.out.PrologExecutionPort;
import com.biopatternsg.domain.util.LogSanitizer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Default implementation of {@link DynamicInferenceService}.
 */
@Slf4j
@ApplicationScoped
public class DynamicInferenceServiceImpl implements DynamicInferenceService {

    private static final int DEFAULT_MAX_DEPTH = 5;
    private static final int DEFAULT_EXECUTION_TIMEOUT_SECONDS = 180;

    private final PrologExecutionPort prologExecutionPort;
    private final KnowledgeBaseSummarizerService knowledgeBaseSummarizerService;
    private final PathwayAssemblyService pathwayAssemblyService;
    private final PathwayGroupingService pathwayGroupingService;
    private final PathwayGraphConsolidationService pathwayGraphConsolidationService;
    private final int executionTimeoutSeconds;

    @Inject
    public DynamicInferenceServiceImpl(
            PrologExecutionPort prologExecutionPort,
            KnowledgeBaseSummarizerService knowledgeBaseSummarizerService,
            PathwayAssemblyService pathwayAssemblyService,
            PathwayGroupingService pathwayGroupingService,
            PathwayGraphConsolidationService pathwayGraphConsolidationService,
            @ConfigProperty(name = "inference.execution-timeout-seconds", defaultValue = "180") int executionTimeoutSeconds) {
        this.prologExecutionPort = prologExecutionPort;
        this.knowledgeBaseSummarizerService = knowledgeBaseSummarizerService;
        this.pathwayAssemblyService = pathwayAssemblyService;
        this.pathwayGroupingService = pathwayGroupingService;
        this.pathwayGraphConsolidationService = pathwayGraphConsolidationService;
        this.executionTimeoutSeconds = executionTimeoutSeconds > 0 ? executionTimeoutSeconds : DEFAULT_EXECUTION_TIMEOUT_SECONDS;
    }

    public DynamicInferenceServiceImpl(
            PrologExecutionPort prologExecutionPort,
            int maxPathwaysLimit,
            int executionTimeoutSeconds) {
        this(
                prologExecutionPort,
                new KnowledgeBaseSummarizerServiceImpl(),
                new PathwayAssemblyServiceImpl(maxPathwaysLimit, executionTimeoutSeconds),
                new PathwayGroupingServiceImpl(),
                new PathwayGraphConsolidationServiceImpl(),
                executionTimeoutSeconds
        );
    }

    @Override
    public DynamicExecutionResult execute(DynamicInferenceInput input) {
        validateInput(input);

        ExecutionTiming timing = createExecutionTiming(input);
        String pipelineId = resolvePipelineId(input);

        try {
            PreparedInferenceData prepared = prepareInferenceData(input);
            PrologExtractedEvents extracted = extractPrologEvents(input, prepared);
            Set<String> uniquePathways = pathwayAssemblyService.assembleUniquePathways(
                    new PathwayAssemblyRequest(pipelineId, extracted, timing.maxDepth(), timing.startTimeMs(), timing.deadlineMs()));
            return buildExecutionResult(input, prepared, new AssembledPathways(pipelineId, uniquePathways, timing));
        } catch (Throwable t) {
            throw handleExecutionError(pipelineId, timing.startTimeMs(), t);
        }
    }

    // -------------------------------------------------------------------------
    // Phase 1: Validation, Timing & Prolog Input Preparation
    // -------------------------------------------------------------------------

    private static void validateInput(DynamicInferenceInput input) {
        if (input == null) {
            throw new IllegalArgumentException("DynamicInferenceInput cannot be null");
        }
    }

    private ExecutionTiming createExecutionTiming(DynamicInferenceInput input) {
        long startTimeMs = System.currentTimeMillis();
        long deadlineMs = startTimeMs + (executionTimeoutSeconds * 1000L);
        int effectiveMaxDepth = input.getMaxDepth() > 0 ? input.getMaxDepth() : DEFAULT_MAX_DEPTH;
        return new ExecutionTiming(startTimeMs, deadlineMs, effectiveMaxDepth);
    }

    private static String resolvePipelineId(DynamicInferenceInput input) {
        return input.getPipelineId() != null ? input.getPipelineId() : "anon";
    }

    private PreparedInferenceData prepareInferenceData(DynamicInferenceInput input) {
        Map<String, String> primaryRoleMap = new LinkedHashMap<>();
        StringBuilder objectsPl = new StringBuilder();
        Set<String> allObjectNames = buildObjectsProlog(input, objectsPl, primaryRoleMap);

        List<PathwayEvent> sourceEvents = input.getEvents() != null ? input.getEvents() : List.of();
        Map<String, String> eventIdMap = new LinkedHashMap<>();
        Map<String, List<String>> eventPubmedMap = new LinkedHashMap<>();
        indexSourceEvents(sourceEvents, eventIdMap, eventPubmedMap);

        List<PathwayEvent> effectiveEvents = input.isSummarizeKb()
                ? knowledgeBaseSummarizerService.summarize(sourceEvents)
                : sourceEvents;
        String kbPl = buildKbProlog(effectiveEvents, allObjectNames, primaryRoleMap);

        appendRestrictedFacts(input, allObjectNames, objectsPl);
        boolean hasClosingFilter = appendClosingFacts(input, objectsPl);

        return new PreparedInferenceData(
                objectsPl.toString(),
                kbPl,
                hasClosingFilter,
                primaryRoleMap,
                eventIdMap,
                eventPubmedMap
        );
    }

    private Set<String> buildObjectsProlog(
            DynamicInferenceInput input,
            StringBuilder objectsPl,
            Map<String, String> primaryRoleMap) {
        objectsPl.append(":- style_check(-discontiguous).\n");
        objectsPl.append(":- dynamic protein/1, enzyme/1, ligand/1, receptor/1, transcription_factor/1, adaptor_protein/1, disease/1, restricted_obj/1, closing_obj/1.\n");
        objectsPl.append(":- discontiguous protein/1, enzyme/1, ligand/1, receptor/1, transcription_factor/1, adaptor_protein/1, disease/1, restricted_obj/1, closing_obj/1.\n\n");

        Set<String> allObjectNames = new LinkedHashSet<>();
        if (input.getObjects() == null) {
            return allObjectNames;
        }
        for (KbObject obj : input.getObjects()) {
            appendObjectPrologFacts(obj, objectsPl, new ObjectIndexTargets(allObjectNames, primaryRoleMap));
        }
        return allObjectNames;
    }

    private void appendObjectPrologFacts(
            KbObject obj,
            StringBuilder objectsPl,
            ObjectIndexTargets targets) {
        if (obj.getName() == null || obj.getName().isBlank()) {
            return;
        }
        String name = normalizeObjectName(obj.getName());
        String escapedName = escapePrologAtom(name);
        targets.allObjectNames().add(name);

        List<String> activeRoles = obj.resolveActiveRoles();
        targets.primaryRoleMap().put(name, PathwayRoleEnricher.resolvePrimaryRole(activeRoles));

        for (String role : activeRoles) {
            String pred = toPrologRolePredicate(role);
            if (pred != null && !"protein".equals(pred)) {
                objectsPl.append(pred).append("('").append(escapedName).append("').\n");
            }
        }
        objectsPl.append("protein('").append(escapedName).append("').\n");
    }

    private void indexSourceEvents(
            List<PathwayEvent> sourceEvents,
            Map<String, String> eventIdMap,
            Map<String, List<String>> eventPubmedMap) {
        for (PathwayEvent ev : sourceEvents) {
            indexSingleSourceEvent(ev, eventIdMap, eventPubmedMap);
        }
    }

    private void indexSingleSourceEvent(
            PathwayEvent ev,
            Map<String, String> eventIdMap,
            Map<String, List<String>> eventPubmedMap) {
        if (ev == null) {
            return;
        }
        String first = normalizeObjectName(ev.getFirst());
        String relation = sanitizeRelationToken(ev.getRelation());
        String normalizedRelation = knowledgeBaseSummarizerService.normalizeRelation(relation);
        String second = normalizeObjectName(ev.getSecond());
        String rawKey = first + "|" + relation + "|" + second;
        String normKey = first + "|" + normalizedRelation + "|" + second;

        if (ev.getId() != null && !ev.getId().isBlank()) {
            eventIdMap.putIfAbsent(rawKey, ev.getId());
            eventIdMap.putIfAbsent(normKey, ev.getId());
        }
        if (ev.getPubmedIds() != null && !ev.getPubmedIds().isEmpty()) {
            if (ev.getId() != null && !ev.getId().isBlank()) {
                mergePubmedIds(eventPubmedMap, ev.getId(), ev.getPubmedIds());
            }
            mergePubmedIds(eventPubmedMap, rawKey, ev.getPubmedIds());
            mergePubmedIds(eventPubmedMap, normKey, ev.getPubmedIds());
            mergePubmedIds(eventPubmedMap, first.toLowerCase() + "|" + relation + "|" + second.toLowerCase(), ev.getPubmedIds());
            mergePubmedIds(eventPubmedMap, first.toLowerCase() + "|" + normalizedRelation + "|" + second.toLowerCase(), ev.getPubmedIds());
        }
    }

    private String buildKbProlog(
            List<PathwayEvent> effectiveEvents,
            Set<String> allObjectNames,
            Map<String, String> primaryRoleMap) {
        StringBuilder kbPl = new StringBuilder();
        kbPl.append(":- style_check(-discontiguous).\n");
        kbPl.append(":- discontiguous event/3.\n\n");

        Set<String> seenEvents = new HashSet<>();
        for (PathwayEvent ev : effectiveEvents) {
            if (ev.getFirst() == null || ev.getRelation() == null || ev.getSecond() == null) {
                continue;
            }
            String first = normalizeObjectName(ev.getFirst());
            String relation = sanitizeRelationToken(ev.getRelation());
            String second = normalizeObjectName(ev.getSecond());
            allObjectNames.add(first);
            allObjectNames.add(second);
            primaryRoleMap.putIfAbsent(first, "protein");
            primaryRoleMap.putIfAbsent(second, "protein");

            if (seenEvents.add(first + "|" + relation + "|" + second)) {
                kbPl.append("event('").append(escapePrologAtom(first)).append("', ")
                        .append(relation).append(", '")
                        .append(escapePrologAtom(second)).append("').\n");
            }
        }
        return kbPl.toString();
    }

    private void appendRestrictedFacts(
            DynamicInferenceInput input,
            Set<String> allObjectNames,
            StringBuilder objectsPl) {
        List<String> restricted = input.getRestrictedObjects() != null && !input.getRestrictedObjects().isEmpty()
                ? input.getRestrictedObjects()
                : new ArrayList<>(allObjectNames);
        appendUniqueUnaryFacts(restricted, "restricted_obj", objectsPl);
    }

    private boolean appendClosingFacts(DynamicInferenceInput input, StringBuilder objectsPl) {
        if (input.getClosingObjects() == null || input.getClosingObjects().isEmpty()) {
            return false;
        }
        return appendUniqueUnaryFacts(input.getClosingObjects(), "closing_obj", objectsPl) > 0;
    }

    private int appendUniqueUnaryFacts(List<String> values, String predicateName, StringBuilder target) {
        Set<String> unique = new LinkedHashSet<>();
        for (String raw : values) {
            if (raw != null && !raw.isBlank()) {
                String trimmed = normalizeObjectName(raw);
                if (unique.add(trimmed)) {
                    target.append(predicateName).append("('").append(escapePrologAtom(trimmed)).append("').\n");
                }
            }
        }
        return unique.size();
    }

    // -------------------------------------------------------------------------
    // Phase 2: SWI-Prolog Execution
    // -------------------------------------------------------------------------

    private PrologExtractedEvents extractPrologEvents(
            DynamicInferenceInput input,
            PreparedInferenceData prepared) {
        return prologExecutionPort.executeDynamicProlog(
                new PrologDynamicExecutionRequest(
                        input,
                        prepared.objectsProlog(),
                        prepared.kbProlog(),
                        prepared.hasClosingFilter(),
                        executionTimeoutSeconds
                ));
    }

    // -------------------------------------------------------------------------
    // Phase 3: Domain Enrichment, Grouping & Consolidated Graph Construction
    // -------------------------------------------------------------------------

    private DynamicExecutionResult buildExecutionResult(
            DynamicInferenceInput input,
            PreparedInferenceData prepared,
            AssembledPathways assembled) {
        long durationMs = System.currentTimeMillis() - assembled.timing().startTimeMs();
        String pipelineId = assembled.pipelineId();

        List<BiologicalPathway> domainPathways = buildDomainPathways(
                new DomainBuildContext(pipelineId, input.getUser(), assembled.uniquePathways(),
                        prepared.eventIdMap(), prepared.eventPubmedMap(), prepared.primaryRoleMap()));

        List<GroupedPathway> groupedPathways = pathwayGroupingService.buildGroupedPathways(
                new PathwayGroupingRequest(pipelineId, input.getUser(), domainPathways,
                        prepared.primaryRoleMap(), prepared.eventPubmedMap()));

        PathwayGraph graph = pathwayGraphConsolidationService.buildConsolidatedGraph(
                new PathwayGraphBuildRequest(pipelineId, input.getUser(), domainPathways,
                        prepared.primaryRoleMap(), durationMs));

        log.info("[STEP 7/7 - GRAPH BUILT] [pipelineId={}] Dynamic inference completed in {} ms: {} pathways, {} grouped pathways, {} nodes, {} edges",
                LogSanitizer.sanitize(pipelineId), durationMs, domainPathways.size(), groupedPathways.size(),
                graph.getNodes().size(), graph.getEdges().size());

        return DynamicExecutionResult.builder()
                .pipelineId(pipelineId)
                .user(input.getUser())
                .executionTimeMs(durationMs)
                .generatedPathwaysCount(domainPathways.size())
                .pathways(domainPathways)
                .groupedPathways(groupedPathways)
                .graph(graph)
                .build();
    }

    private List<BiologicalPathway> buildDomainPathways(DomainBuildContext ctx) {
        List<BiologicalPathway> domainPathways = new ArrayList<>(ctx.uniquePathways().size());
        for (String rawPattern : ctx.uniquePathways()) {
            domainPathways.add(buildSingleDomainPathway(ctx, rawPattern));
        }
        return domainPathways;
    }

    private BiologicalPathway buildSingleDomainPathway(DomainBuildContext ctx, String rawPattern) {
        String[] segments = rawPattern.split(";");
        List<PathwayEvent> events = new ArrayList<>(segments.length);
        Set<String> pathwayObjNames = new LinkedHashSet<>();

        for (int pos = 0; pos < segments.length; pos++) {
            PathwayEvent event = buildPathwayEvent(ctx, segments[pos], pos + 1);
            events.add(event);
            pathwayObjNames.add(event.getFirst());
            pathwayObjNames.add(event.getSecond());
        }

        List<PathwayObject> objects = buildPathwayObjects(pathwayObjNames, ctx.primaryRoleMap());
        return BiologicalPathway.builder()
                .pipelineId(ctx.pipelineId())
                .user(ctx.user())
                .rawPattern(rawPattern)
                .length(events.size())
                .startObject(events.get(0).getFirst())
                .endObject(events.get(events.size() - 1).getSecond())
                .events(events)
                .objects(objects)
                .build();
    }

    private PathwayEvent buildPathwayEvent(DomainBuildContext ctx, String segment, int position) {
        String first = unquoteAtom(eventSource(segment));
        String rel = unquoteAtom(eventRelation(segment));
        String second = unquoteAtom(eventDest(segment));
        String eventKey = first + "|" + rel + "|" + second;
        String normEventKey = first + "|" + knowledgeBaseSummarizerService.normalizeRelation(rel) + "|" + second;
        String eventId = ctx.eventIdMap().getOrDefault(eventKey, ctx.eventIdMap().get(normEventKey));
        List<String> pmids = ctx.eventPubmedMap().getOrDefault(
                eventId != null ? eventId : "",
                ctx.eventPubmedMap().getOrDefault(eventKey,
                        ctx.eventPubmedMap().getOrDefault(normEventKey, List.of())));
        return PathwayEvent.builder()
                .id(eventId)
                .first(first)
                .relation(rel)
                .second(second)
                .position(position)
                .pubmedIds(pmids)
                .build();
    }

    private static List<PathwayObject> buildPathwayObjects(
            Set<String> pathwayObjNames,
            Map<String, String> primaryRoleMap) {
        List<PathwayObject> objects = new ArrayList<>(pathwayObjNames.size());
        for (String name : pathwayObjNames) {
            objects.add(new PathwayObject(name, primaryRoleMap.getOrDefault(name, "protein")));
        }
        return objects;
    }

    private RuntimeException handleExecutionError(String pipelineId, long startTimeMs, Throwable t) {
        log.error("[INFERENCE ERROR] [pipelineId={}] Failed executing dynamic inference in RAM-disk after {} ms: {}",
                LogSanitizer.sanitize(pipelineId), System.currentTimeMillis() - startTimeMs,
                LogSanitizer.sanitize(t.getMessage()), t);
        if (t instanceof Error err) {
            throw err;
        }
        if (t instanceof RuntimeException re) {
            return re;
        }
        return new RuntimeException("Dynamic inference error: " + t.getMessage(), t);
    }

    // -------------------------------------------------------------------------
    // Pure Helper Functions
    // -------------------------------------------------------------------------

    private static String eventSource(String ev) {
        int idx = ev.indexOf("',");
        return idx >= 0 ? ev.substring(0, idx + 1) : ev.split(",")[0];
    }

    private static String eventRelation(String ev) {
        int firstIdx = ev.indexOf("',");
        int lastIdx = ev.lastIndexOf(",'");
        if (firstIdx >= 0 && lastIdx > firstIdx) {
            return ev.substring(firstIdx + 2, lastIdx);
        }
        return ev.split(",")[1];
    }

    private static String eventDest(String ev) {
        int idx = ev.lastIndexOf(",'");
        return idx >= 0 ? ev.substring(idx + 1) : ev.split(",")[2];
    }

    private static String unquoteAtom(String quoted) {
        if (quoted == null) return "";
        String s = quoted.trim();
        if (s.length() >= 2 && s.startsWith("'") && s.endsWith("'")) {
            s = s.substring(1, s.length() - 1);
        }
        return s.replace("\\'", "'").replace("\\\\", "\\");
    }

    private static String normalizeObjectName(String raw) {
        if (raw == null) return "";
        return raw.trim().replace("\\'", "'").replace(";", ",");
    }

    private static String sanitizeRelationToken(String relation) {
        return relation != null ? relation.toLowerCase().trim().replace("-", "_").replace(" ", "_") : "";
    }

    private static String escapePrologAtom(String value) {
        if (value == null) return "";
        return normalizeObjectName(value).replace("\\", "\\\\").replace("'", "\\'");
    }

    private static void mergePubmedIds(Map<String, List<String>> map, String key, List<String> newIds) {
        if (key == null || key.isBlank() || newIds == null || newIds.isEmpty()) return;
        List<String> existing = map.computeIfAbsent(key, k -> new ArrayList<>());
        for (String id : newIds) {
            if (id != null && !id.isBlank() && !existing.contains(id)) {
                existing.add(id);
            }
        }
    }

    private static String toPrologRolePredicate(String role) {
        if (role == null || role.isBlank()) return null;
        String clean = sanitizeRelationToken(role);
        return switch (clean) {
            case "ligand" -> "ligand";
            case "receptor" -> "receptor";
            case "enzyme" -> "enzyme";
            case "transcription_factor", "tf" -> "transcription_factor";
            case "adaptor_protein" -> "adaptor_protein";
            case "disease" -> "disease";
            case "variant" -> "variant";
            case "gene" -> "gene";
            case "protein" -> "protein";
            default -> null;
        };
    }

    // -------------------------------------------------------------------------
    // Internal Context Records
    // -------------------------------------------------------------------------

    private record ExecutionTiming(long startTimeMs, long deadlineMs, int maxDepth) {
    }

    private record PreparedInferenceData(
            String objectsProlog,
            String kbProlog,
            boolean hasClosingFilter,
            Map<String, String> primaryRoleMap,
            Map<String, String> eventIdMap,
            Map<String, List<String>> eventPubmedMap) {
    }

    private record ObjectIndexTargets(Set<String> allObjectNames, Map<String, String> primaryRoleMap) {
    }

    private record AssembledPathways(String pipelineId, Set<String> uniquePathways, ExecutionTiming timing) {
    }
}
