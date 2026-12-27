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
import com.biopatternsg.application.services.PathwayGraphConsolidationService;
import com.biopatternsg.application.services.PathwayGroupingService;
import com.biopatternsg.application.services.PathwayRoleEnricher;
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.DfsNodeState;
import com.biopatternsg.domain.model.DomainBuildContext;
import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.DynamicInferenceInput;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayGraphBuildRequest;
import com.biopatternsg.domain.model.PathwayGroupingRequest;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.domain.model.PrologDynamicExecutionRequest;
import com.biopatternsg.domain.model.PrologExtractedEvents;
import com.biopatternsg.domain.model.ShortPatternContext;
import com.biopatternsg.domain.model.TraversalContext;
import com.biopatternsg.domain.port.out.PrologExecutionPort;
import com.biopatternsg.domain.util.LogSanitizer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Default implementation of {@link DynamicInferenceService}.
 */
@Slf4j
@ApplicationScoped
public class DynamicInferenceServiceImpl implements DynamicInferenceService {

    private static final int DEFAULT_MAX_DEPTH = 5;
    private static final int DEFAULT_MAX_PATHWAYS = 200_000;
    private static final int DEFAULT_EXECUTION_TIMEOUT_SECONDS = 180;
    private static final long PROGRESS_LOG_INTERVAL_MS = 2000L;

    private final PrologExecutionPort prologExecutionPort;
    private final KnowledgeBaseSummarizerService knowledgeBaseSummarizerService;
    private final PathwayGroupingService pathwayGroupingService;
    private final PathwayGraphConsolidationService pathwayGraphConsolidationService;
    private final int maxPathwaysLimit;
    private final int executionTimeoutSeconds;

    @Inject
    public DynamicInferenceServiceImpl(
            PrologExecutionPort prologExecutionPort,
            KnowledgeBaseSummarizerService knowledgeBaseSummarizerService,
            PathwayGroupingService pathwayGroupingService,
            PathwayGraphConsolidationService pathwayGraphConsolidationService,
            @ConfigProperty(name = "inference.max-pathways", defaultValue = "200000") int maxPathwaysLimit,
            @ConfigProperty(name = "inference.execution-timeout-seconds", defaultValue = "180") int executionTimeoutSeconds) {
        this.prologExecutionPort = prologExecutionPort;
        this.knowledgeBaseSummarizerService = knowledgeBaseSummarizerService;
        this.pathwayGroupingService = pathwayGroupingService;
        this.pathwayGraphConsolidationService = pathwayGraphConsolidationService;
        this.maxPathwaysLimit = maxPathwaysLimit > 0 ? maxPathwaysLimit : DEFAULT_MAX_PATHWAYS;
        this.executionTimeoutSeconds = executionTimeoutSeconds > 0 ? executionTimeoutSeconds : DEFAULT_EXECUTION_TIMEOUT_SECONDS;
    }

    public DynamicInferenceServiceImpl(
            PrologExecutionPort prologExecutionPort,
            int maxPathwaysLimit,
            int executionTimeoutSeconds) {
        this(
                prologExecutionPort,
                new KnowledgeBaseSummarizerServiceImpl(),
                new PathwayGroupingServiceImpl(),
                new PathwayGraphConsolidationServiceImpl(),
                maxPathwaysLimit,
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
            Set<String> uniquePathways = assembleUniquePathways(pipelineId, extracted, timing);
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
    // Phase 3: Pathway Assembly (Indexing, Short Patterns & Multi-Step DFS)
    // -------------------------------------------------------------------------

    private Set<String> assembleUniquePathways(
            String pipelineId,
            PrologExtractedEvents extracted,
            ExecutionTiming timing) {
        IndexedExtractedEvents indexed = indexExtractedEvents(extracted);
        logExtractedEventsSummary(pipelineId, extracted, indexed);

        Set<String> uniquePathways = new LinkedHashSet<>();
        AtomicBoolean limitReached = new AtomicBoolean(false);

        runShortPatternAssembly(pipelineId, indexed, new AssemblyAccumulators(uniquePathways, limitReached));

        TraversalContext ctx = new TraversalContext(
                pipelineId, timing.maxDepth(), timing.startTimeMs(), timing.deadlineMs(),
                indexed.closingObjects(), indexed.intermediateEventsBySource(), indexed.endEventSources(),
                indexed.startEventsByDestination(), indexed.endEventsBySource(), indexed.closingObjectSet(),
                uniquePathways, limitReached, new AtomicLong(0L));

        runMultiStepDfs(ctx, indexed.linkObjects());
        return uniquePathways;
    }

    private IndexedExtractedEvents indexExtractedEvents(PrologExtractedEvents extracted) {
        Map<String, List<String>> startEventsByDestination = new LinkedHashMap<>();
        List<String> linkObjects = new ArrayList<>();
        indexStartEvents(extracted.startEvents(), startEventsByDestination, linkObjects);

        Map<String, List<String>> endEventsBySource = new LinkedHashMap<>();
        List<String> closingObjects = new ArrayList<>();
        Set<String> closingObjectSet = new LinkedHashSet<>();
        Set<String> endEventSources = new LinkedHashSet<>();
        indexEndEvents(extracted.endEvents(), endEventsBySource,
                new EndIndexTargets(closingObjects, closingObjectSet, endEventSources));

        Map<String, List<String>> intermediateEventsBySource = indexIntermediateEvents(extracted.intermediateEvents());
        Map<String, List<String>> specialEventsByPair = indexSpecialEvents(extracted.specialEvents());
        Map<String, List<String>> specialEndEventsByPair = indexSpecialEvents(extracted.specialEndEvents());

        return new IndexedExtractedEvents(
                startEventsByDestination, linkObjects, endEventsBySource, closingObjects,
                closingObjectSet, endEventSources, intermediateEventsBySource,
                specialEventsByPair, specialEndEventsByPair
        );
    }

    private static void indexStartEvents(
            List<String> startEvents,
            Map<String, List<String>> startEventsByDestination,
            List<String> linkObjects) {
        Set<String> seenLinkObjects = new HashSet<>();
        for (String event : startEvents) {
            String destination = eventDest(event);
            startEventsByDestination.computeIfAbsent(destination, k -> new ArrayList<>()).add(event);
            if (seenLinkObjects.add(destination)) {
                linkObjects.add(destination);
            }
        }
    }

    private static void indexEndEvents(
            List<String> endEvents,
            Map<String, List<String>> endEventsBySource,
            EndIndexTargets targets) {
        for (String event : endEvents) {
            String source = eventSource(event);
            String destination = eventDest(event);
            endEventsBySource.computeIfAbsent(source, k -> new ArrayList<>()).add(event);
            targets.endEventSources().add(source);
            if (targets.closingObjectSet().add(destination)) {
                targets.closingObjects().add(destination);
            }
        }
    }

    private static Map<String, List<String>> indexIntermediateEvents(List<String> intermediateEvents) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String event : intermediateEvents) {
            map.computeIfAbsent(eventSource(event), k -> new ArrayList<>()).add(event);
        }
        return map;
    }

    private static Map<String, List<String>> indexSpecialEvents(List<String> events) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String event : events) {
            String pairKey = eventSource(event) + "->" + eventDest(event);
            map.computeIfAbsent(pairKey, k -> new ArrayList<>()).add(eventRelation(event));
        }
        return map;
    }

    private void logExtractedEventsSummary(
            String pipelineId,
            PrologExtractedEvents extracted,
            IndexedExtractedEvents indexed) {
        log.info("[STEP 4/7 - EVENTS EXTRACTED] [pipelineId={}] startEvents={}, endEvents={}, intermediateEvents={}, specialEvents={}, specialEndEvents={} | linkObjects={}, endEventSources={}, closingTargets={}",
                LogSanitizer.sanitize(pipelineId), extracted.startEvents().size(), extracted.endEvents().size(),
                extracted.intermediateEvents().size(), extracted.specialEvents().size(), extracted.specialEndEvents().size(),
                indexed.linkObjects().size(), indexed.endEventSources().size(), indexed.closingObjects().size());
    }

    private void runShortPatternAssembly(
            String pipelineId,
            IndexedExtractedEvents indexed,
            AssemblyAccumulators acc) {
        long shortStartMs = System.currentTimeMillis();
        ShortPatternContext shortCtx = new ShortPatternContext(
                indexed.linkObjects(), indexed.closingObjects(), indexed.startEventsByDestination(),
                indexed.specialEventsByPair(), indexed.specialEndEventsByPair(),
                acc.uniquePathways(), acc.limitReached());
        collectShortPatterns(shortCtx);
        log.info("[STEP 5/7 - SHORT PATTERNS] [pipelineId={}] Generated {} unique short pathways (2-3 events) in {} ms",
                LogSanitizer.sanitize(pipelineId), acc.uniquePathways().size(), System.currentTimeMillis() - shortStartMs);
    }

    private void collectShortPatterns(ShortPatternContext ctx) {
        for (String linkObject : ctx.linkObjects()) {
            if (ctx.limitReached().get()) {
                return;
            }
            List<String> candidateStartEvents = ctx.startEventsByDestination()
                    .getOrDefault(linkObject, Collections.emptyList());
            if (candidateStartEvents.isEmpty()) {
                continue;
            }
            collectShortPatternsForLink(ctx, linkObject, candidateStartEvents);
        }
    }

    private void collectShortPatternsForLink(
            ShortPatternContext ctx,
            String linkObject,
            List<String> candidateStartEvents) {
        for (String closingObject : ctx.closingObjects()) {
            if (ctx.limitReached().get()) {
                return;
            }
            List<String> specialRelations = ctx.specialEventsByPair()
                    .getOrDefault(linkObject + "->" + closingObject, Collections.emptyList());
            for (String relation : specialRelations) {
                collectShortPatternsForSpecialEvent(
                        ctx, candidateStartEvents, new SpecialLinkEvent(linkObject, relation, closingObject));
                if (ctx.limitReached().get()) {
                    return;
                }
            }
        }
    }

    private void collectShortPatternsForSpecialEvent(
            ShortPatternContext ctx,
            List<String> candidateStartEvents,
            SpecialLinkEvent special) {
        String closingSegment = special.linkObject() + "," + special.relation() + "," + special.closingObject();
        boolean twoEventValid = isTwoEventRelationValid(special.relation());

        for (String startEvent : candidateStartEvents) {
            String startSource = eventSource(startEvent);
            if (twoEventValid && !special.closingObject().equals(startSource)) {
                if (addPathwayOrStop(ctx.uniquePathways(), ctx.limitReached(), startEvent + ";" + closingSegment)) {
                    return;
                }
            }
            if (collectThreeEventShortPatterns(
                    ctx, startEvent + ";" + closingSegment, new ThreeEventTarget(startSource, special.closingObject()))) {
                return;
            }
        }
    }

    private boolean collectThreeEventShortPatterns(
            ShortPatternContext ctx,
            String baseTwoEventPattern,
            ThreeEventTarget target) {
        List<String> specialEndRelations = ctx.specialEndEventsByPair()
                .getOrDefault(target.startSource() + "->" + target.closingObject(), Collections.emptyList());
        for (String specialEndRelation : specialEndRelations) {
            if (isRegulatoryRelation(specialEndRelation)) {
                String pattern = baseTwoEventPattern + ";" + target.startSource()
                        + "," + specialEndRelation + "," + target.closingObject();
                if (addPathwayOrStop(ctx.uniquePathways(), ctx.limitReached(), pattern)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void runMultiStepDfs(TraversalContext ctx, List<String> linkObjects) {
        long lastLogTimeMs = System.currentTimeMillis();
        log.info("[STEP 6/7 - DFS MULTI-STEP] [pipelineId={}] Starting multi-step DFS across {} link objects (effectiveMaxDepth={}, maxPathwaysLimit={}, timeout={}s)",
                LogSanitizer.sanitize(ctx.pipelineId()), linkObjects.size(), ctx.maxAllowedDepth(), maxPathwaysLimit, executionTimeoutSeconds);

        for (int idx = 0; idx < linkObjects.size(); idx++) {
            if (ctx.limitReached().get() || System.currentTimeMillis() > ctx.deadlineMs()) {
                ctx.limitReached().set(true);
                break;
            }
            exploreIntermediatePathsDfs(ctx, new HashSet<>(), new DfsNodeState(linkObjects.get(idx), "", 0));
            lastLogTimeMs = logDfsProgressIfNeeded(ctx, new DfsProgressSnapshot(idx, linkObjects.size(), lastLogTimeMs));
        }

        if (ctx.limitReached().get()) {
            log.warn("[STEP 6/7 - DFS LIMIT REACHED] [pipelineId={}] Search stopped safely at {} unique pathways (maxLimit={}, timeout={}s, elapsed={} ms)",
                    LogSanitizer.sanitize(ctx.pipelineId()), ctx.uniquePathways().size(), maxPathwaysLimit,
                    executionTimeoutSeconds, System.currentTimeMillis() - ctx.startTimeMs());
        }
    }

    private long logDfsProgressIfNeeded(TraversalContext ctx, DfsProgressSnapshot snapshot) {
        long now = System.currentTimeMillis();
        if (now - snapshot.lastLogTimeMs() < PROGRESS_LOG_INTERVAL_MS && snapshot.index() < snapshot.total() - 1) {
            return snapshot.lastLogTimeMs();
        }
        int pct = snapshot.total() == 0 ? 100 : (int) ((snapshot.index() + 1) * 100L / snapshot.total());
        log.info("[STEP 6/7 - DFS PROGRESS] [pipelineId={}] Link object {}/{} ({}%) | uniquePathways={} | dfsNodesVisited={} | elapsed={} ms",
                LogSanitizer.sanitize(ctx.pipelineId()), snapshot.index() + 1, snapshot.total(), pct,
                ctx.uniquePathways().size(), ctx.dfsVisitedNodes().get(), now - ctx.startTimeMs());
        return now;
    }

    private void exploreIntermediatePathsDfs(
            TraversalContext ctx,
            Set<String> visitedInPath,
            DfsNodeState state) {
        if (isDfsBudgetExhausted(ctx)) {
            return;
        }

        visitedInPath.add(state.currentNode());
        for (String intermediateEvent : ctx.intermediateEventsBySource().getOrDefault(state.currentNode(), Collections.emptyList())) {
            if (ctx.limitReached().get()) {
                break;
            }
            String destination = eventDest(intermediateEvent);
            if (visitedInPath.contains(destination)
                    || !hasRemainingClosingObject(ctx.closingObjects(), visitedInPath, destination)) {
                continue;
            }
            String nextPattern = state.currentPattern() + ";" + intermediateEvent;
            if (ctx.endEventSources().contains(destination)) {
                visitedInPath.add(destination);
                chainCompletedPathway(ctx, visitedInPath, nextPattern);
                visitedInPath.remove(destination);
                if (ctx.limitReached().get()) {
                    break;
                }
            }
            if (state.currentDepth() < ctx.maxAllowedDepth()) {
                exploreIntermediatePathsDfs(
                        ctx, visitedInPath, new DfsNodeState(destination, nextPattern, state.currentDepth() + 1));
            }
        }
        visitedInPath.remove(state.currentNode());
    }

    private boolean isDfsBudgetExhausted(TraversalContext ctx) {
        if (ctx.limitReached().get()) {
            return true;
        }
        long visitedCount = ctx.dfsVisitedNodes().incrementAndGet();
        if ((visitedCount & 0x3FFL) == 0L && System.currentTimeMillis() > ctx.deadlineMs()) {
            ctx.limitReached().set(true);
            return true;
        }
        if (ctx.uniquePathways().size() >= maxPathwaysLimit) {
            ctx.limitReached().set(true);
            return true;
        }
        return false;
    }

    private void chainCompletedPathway(
            TraversalContext ctx,
            Set<String> visitedInPath,
            String intermediatePattern) {
        String firstIntermediateSource = extractFirstSource(intermediatePattern);
        String lastIntermediateDest = extractLastDest(intermediatePattern);

        List<String> candidateStartEvents = ctx.startEventsByDestination()
                .getOrDefault(firstIntermediateSource, Collections.emptyList());
        List<String> candidateEndEvents = ctx.endEventsBySource()
                .getOrDefault(lastIntermediateDest, Collections.emptyList());
        if (candidateStartEvents.isEmpty() || candidateEndEvents.isEmpty()) {
            return;
        }

        Set<String> patternsWithStart = prependValidStartEvents(
                candidateStartEvents, visitedInPath, intermediatePattern);
        appendValidEndEvents(ctx, patternsWithStart, candidateEndEvents);
    }

    private static Set<String> prependValidStartEvents(
            List<String> candidateStartEvents,
            Set<String> visitedInPath,
            String intermediatePattern) {
        Set<String> patternsWithStart = new LinkedHashSet<>();
        for (String startEvent : candidateStartEvents) {
            if (!visitedInPath.contains(eventSource(startEvent))) {
                patternsWithStart.add(startEvent + intermediatePattern);
            }
        }
        return patternsWithStart;
    }

    private void appendValidEndEvents(
            TraversalContext ctx,
            Set<String> patternsWithStart,
            List<String> candidateEndEvents) {
        for (String pattern : patternsWithStart) {
            for (String endEvent : candidateEndEvents) {
                String fullPattern = pattern + ";" + endEvent;
                List<String> objects = extractPathwayObjects(fullPattern);
                if (ctx.closingObjectSet().contains(objects.get(objects.size() - 1))) {
                    if (addPathwayOrStop(ctx.uniquePathways(), ctx.limitReached(), fullPattern)) {
                        return;
                    }
                }
            }
        }
    }

    private boolean addPathwayOrStop(Set<String> uniquePathways, AtomicBoolean limitReached, String pathway) {
        uniquePathways.add(pathway);
        if (uniquePathways.size() >= maxPathwaysLimit) {
            limitReached.set(true);
            return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Phase 4: Domain Enrichment, Grouping & Consolidated Graph Construction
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

    private static boolean hasRemainingClosingObject(
            List<String> closingObjects,
            Set<String> visitedInPath,
            String currentDestination) {
        if (closingObjects.isEmpty()) return false;
        if (closingObjects.size() > visitedInPath.size() + 1) return true;
        for (String closingObject : closingObjects) {
            if (!closingObject.equals(currentDestination) && !visitedInPath.contains(closingObject)) return true;
        }
        return false;
    }

    private static boolean isTwoEventRelationValid(String relation) {
        return "interact".equals(relation) || "bind".equals(relation) || isRegulatoryRelation(relation);
    }

    private static boolean isRegulatoryRelation(String relation) {
        String classified = classifyEvent(relation);
        return "regulate".equals(classified) || "inhibit".equals(classified);
    }

    private static String extractFirstSource(String pattern) {
        int firstSemi = pattern.indexOf(';', 1);
        String firstEvent = firstSemi > 0 ? pattern.substring(1, firstSemi) : pattern.substring(1);
        return eventSource(firstEvent);
    }

    private static String extractLastDest(String pattern) {
        int lastSemi = pattern.lastIndexOf(';');
        String lastEvent = lastSemi >= 0 ? pattern.substring(lastSemi + 1) : pattern;
        return eventDest(lastEvent);
    }

    private static List<String> extractPathwayObjects(String pattern) {
        List<String> objects = new ArrayList<>();
        for (String event : pattern.split(";")) {
            if (event.isBlank()) continue;
            String first = eventSource(event);
            String second = eventDest(event);
            if (!objects.contains(first)) objects.add(first);
            if (!objects.contains(second)) objects.add(second);
        }
        return objects;
    }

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

    private static String classifyEvent(String rel) {
        if ("cause".equals(rel) || "positive_correlation".equals(rel)) return "positive_correlation";
        if ("inhibition".equals(rel) || "negative_correlation".equals(rel)) return "negative_correlation";
        return rel;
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

    private record IndexedExtractedEvents(
            Map<String, List<String>> startEventsByDestination,
            List<String> linkObjects,
            Map<String, List<String>> endEventsBySource,
            List<String> closingObjects,
            Set<String> closingObjectSet,
            Set<String> endEventSources,
            Map<String, List<String>> intermediateEventsBySource,
            Map<String, List<String>> specialEventsByPair,
            Map<String, List<String>> specialEndEventsByPair) {
    }

    private record EndIndexTargets(List<String> closingObjects, Set<String> closingObjectSet, Set<String> endEventSources) {
    }

    private record AssemblyAccumulators(Set<String> uniquePathways, AtomicBoolean limitReached) {
    }

    private record SpecialLinkEvent(String linkObject, String relation, String closingObject) {
    }

    private record ThreeEventTarget(String startSource, String closingObject) {
    }

    private record DfsProgressSnapshot(int index, int total, long lastLogTimeMs) {
    }

    private record AssembledPathways(String pipelineId, Set<String> uniquePathways, ExecutionTiming timing) {
    }
}
