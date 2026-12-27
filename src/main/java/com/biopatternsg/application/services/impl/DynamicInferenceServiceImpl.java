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
    private final PathwayGroupingService pathwayGroupingService;
    private final PathwayGraphConsolidationService pathwayGraphConsolidationService;
    private final int maxPathwaysLimit;
    private final int executionTimeoutSeconds;

    @Inject
    public DynamicInferenceServiceImpl(
            PrologExecutionPort prologExecutionPort,
            PathwayGroupingService pathwayGroupingService,
            PathwayGraphConsolidationService pathwayGraphConsolidationService,
            @ConfigProperty(name = "inference.max-pathways", defaultValue = "200000") int maxPathwaysLimit,
            @ConfigProperty(name = "inference.execution-timeout-seconds", defaultValue = "180") int executionTimeoutSeconds) {
        this.prologExecutionPort = prologExecutionPort;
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

    @Override
    public List<PathwayEvent> summarizeKnowledgeBase(List<PathwayEvent> events) {
        if (events == null) {
            return Collections.emptyList();
        }
        Map<String, PathwayEvent> uniqueEvents = new LinkedHashMap<>();
        for (PathwayEvent ev : events) {
            mergeSummarizedEvent(uniqueEvents, ev);
        }
        return new ArrayList<>(uniqueEvents.values());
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
                ? summarizeKnowledgeBase(sourceEvents)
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
        String normalizedRelation = normalizeRelation(relation);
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
                indexed.objCierre(), indexed.intermediosMap(), indexed.ftSet(),
                indexed.iniciosByDest(), indexed.finalesBySrc(), indexed.objCSet(),
                uniquePathways, limitReached, new AtomicLong(0L));

        runMultiStepDfs(ctx, indexed.objEnlace());
        return uniquePathways;
    }

    private IndexedExtractedEvents indexExtractedEvents(PrologExtractedEvents extracted) {
        Map<String, List<String>> iniciosByDest = new LinkedHashMap<>();
        List<String> objEnlace = new ArrayList<>();
        indexStartEvents(extracted.startEvents(), iniciosByDest, objEnlace);

        Map<String, List<String>> finalesBySrc = new LinkedHashMap<>();
        List<String> objCierre = new ArrayList<>();
        Set<String> objCSet = new LinkedHashSet<>();
        Set<String> ftSet = new LinkedHashSet<>();
        indexEndEvents(extracted.endEvents(), finalesBySrc, new EndIndexTargets(objCierre, objCSet, ftSet));

        Map<String, List<String>> intermediosMap = indexIntermediateEvents(extracted.intermediateEvents());
        Map<String, List<String>> eventoEspecialMap = indexSpecialEvents(extracted.specialEvents());
        Map<String, List<String>> finalEspecialMap = indexSpecialEvents(extracted.specialEndEvents());

        return new IndexedExtractedEvents(
                iniciosByDest, objEnlace, finalesBySrc, objCierre, objCSet, ftSet,
                intermediosMap, eventoEspecialMap, finalEspecialMap
        );
    }

    private static void indexStartEvents(
            List<String> startEvents,
            Map<String, List<String>> iniciosByDest,
            List<String> objEnlace) {
        Set<String> objEnlaceSeen = new HashSet<>();
        for (String ev : startEvents) {
            String dest = eventDest(ev);
            iniciosByDest.computeIfAbsent(dest, k -> new ArrayList<>()).add(ev);
            if (objEnlaceSeen.add(dest)) {
                objEnlace.add(dest);
            }
        }
    }

    private static void indexEndEvents(
            List<String> endEvents,
            Map<String, List<String>> finalesBySrc,
            EndIndexTargets targets) {
        for (String ev : endEvents) {
            String src = eventSource(ev);
            String dest = eventDest(ev);
            finalesBySrc.computeIfAbsent(src, k -> new ArrayList<>()).add(ev);
            targets.ftSet().add(src);
            if (targets.objCSet().add(dest)) {
                targets.objCierre().add(dest);
            }
        }
    }

    private static Map<String, List<String>> indexIntermediateEvents(List<String> intermediateEvents) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String ev : intermediateEvents) {
            map.computeIfAbsent(eventSource(ev), k -> new ArrayList<>()).add(ev);
        }
        return map;
    }

    private static Map<String, List<String>> indexSpecialEvents(List<String> events) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String ev : events) {
            String key = eventSource(ev) + "->" + eventDest(ev);
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(eventRelation(ev));
        }
        return map;
    }

    private void logExtractedEventsSummary(
            String pipelineId,
            PrologExtractedEvents extracted,
            IndexedExtractedEvents indexed) {
        log.info("[STEP 4/7 - EVENTS EXTRACTED] [pipelineId={}] inicios={}, finales={}, intermedios={}, eventoEspecial={}, finalEspecial={} | linkObjects={}, ftSources={}, closingTargets={}",
                LogSanitizer.sanitize(pipelineId), extracted.startEvents().size(), extracted.endEvents().size(),
                extracted.intermediateEvents().size(), extracted.specialEvents().size(), extracted.specialEndEvents().size(),
                indexed.objEnlace().size(), indexed.ftSet().size(), indexed.objCierre().size());
    }

    private void runShortPatternAssembly(
            String pipelineId,
            IndexedExtractedEvents indexed,
            AssemblyAccumulators acc) {
        long shortStart = System.currentTimeMillis();
        ShortPatternContext shortCtx = new ShortPatternContext(
                indexed.objEnlace(), indexed.objCierre(), indexed.iniciosByDest(),
                indexed.eventoEspecialMap(), indexed.finalEspecialMap(),
                acc.uniquePathways(), acc.limitReached());
        collectShortPatterns(shortCtx);
        log.info("[STEP 5/7 - SHORT PATTERNS] [pipelineId={}] Generated {} unique short pathways (2-3 events) in {} ms",
                LogSanitizer.sanitize(pipelineId), acc.uniquePathways().size(), System.currentTimeMillis() - shortStart);
    }

    private void collectShortPatterns(ShortPatternContext ctx) {
        for (String linkObj : ctx.objEnlace()) {
            if (ctx.limitReached().get()) {
                return;
            }
            List<String> candidateInicios = ctx.iniciosByDest().getOrDefault(linkObj, Collections.emptyList());
            if (candidateInicios.isEmpty()) {
                continue;
            }
            collectShortPatternsForLink(ctx, linkObj, candidateInicios);
        }
    }

    private void collectShortPatternsForLink(
            ShortPatternContext ctx,
            String linkObj,
            List<String> candidateInicios) {
        for (String closingObj : ctx.objCierre()) {
            if (ctx.limitReached().get()) {
                return;
            }
            List<String> specialRels = ctx.eventoEspecialMap().getOrDefault(linkObj + "->" + closingObj, Collections.emptyList());
            for (String rel : specialRels) {
                collectShortPatternsForSpecialEvent(ctx, candidateInicios, new SpecialLinkEvent(linkObj, rel, closingObj));
                if (ctx.limitReached().get()) {
                    return;
                }
            }
        }
    }

    private void collectShortPatternsForSpecialEvent(
            ShortPatternContext ctx,
            List<String> candidateInicios,
            SpecialLinkEvent special) {
        String fin = special.linkObj() + "," + special.relation() + "," + special.closingObj();
        boolean twoEventValid = isTwoEventRelationValid(special.relation());

        for (String inEv : candidateInicios) {
            String inSrc = eventSource(inEv);
            if (twoEventValid && !special.closingObj().equals(inSrc)) {
                if (addPathwayOrStop(ctx.uniquePathways(), ctx.limitReached(), inEv + ";" + fin)) {
                    return;
                }
            }
            if (collectThreeEventShortPatterns(ctx, inEv + ";" + fin, new ThreeEventTarget(inSrc, special.closingObj()))) {
                return;
            }
        }
    }

    private boolean collectThreeEventShortPatterns(
            ShortPatternContext ctx,
            String baseTwoEventPattern,
            ThreeEventTarget target) {
        List<String> finalSpecials = ctx.finalEspecialMap()
                .getOrDefault(target.startSource() + "->" + target.closingObj(), Collections.emptyList());
        for (String fe : finalSpecials) {
            if (isRegulatoryRelation(fe)) {
                String pattern = baseTwoEventPattern + ";" + target.startSource() + "," + fe + "," + target.closingObj();
                if (addPathwayOrStop(ctx.uniquePathways(), ctx.limitReached(), pattern)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void runMultiStepDfs(TraversalContext ctx, List<String> objEnlace) {
        long lastLogTime = System.currentTimeMillis();
        log.info("[STEP 6/7 - DFS MULTI-STEP] [pipelineId={}] Starting multi-step DFS across {} link objects (effectiveMaxDepth={}, maxPathwaysLimit={}, timeout={}s)",
                LogSanitizer.sanitize(ctx.pipelineId()), objEnlace.size(), ctx.maxAllowedDepth(), maxPathwaysLimit, executionTimeoutSeconds);

        for (int idx = 0; idx < objEnlace.size(); idx++) {
            if (ctx.limitReached().get() || System.currentTimeMillis() > ctx.deadlineMs()) {
                ctx.limitReached().set(true);
                break;
            }
            intermediosDFSOptimized(ctx, new HashSet<>(), new DfsNodeState(objEnlace.get(idx), "", 0));
            lastLogTime = logDfsProgressIfNeeded(ctx, new DfsProgressSnapshot(idx, objEnlace.size(), lastLogTime));
        }

        if (ctx.limitReached().get()) {
            log.warn("[STEP 6/7 - DFS LIMIT REACHED] [pipelineId={}] Search stopped safely at {} unique pathways (maxLimit={}, timeout={}s, elapsed={} ms)",
                    LogSanitizer.sanitize(ctx.pipelineId()), ctx.uniquePathways().size(), maxPathwaysLimit,
                    executionTimeoutSeconds, System.currentTimeMillis() - ctx.startTime());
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
                ctx.uniquePathways().size(), ctx.dfsVisitedNodes().get(), now - ctx.startTime());
        return now;
    }

    private void intermediosDFSOptimized(
            TraversalContext ctx,
            Set<String> visitedInPath,
            DfsNodeState state) {
        if (isDfsBudgetExhausted(ctx)) {
            return;
        }

        visitedInPath.add(state.objini());
        for (String even : ctx.intermediosMap().getOrDefault(state.objini(), Collections.emptyList())) {
            if (ctx.limitReached().get()) {
                break;
            }
            String dest = eventDest(even);
            if (visitedInPath.contains(dest) || !hasRemainingClosingObject(ctx.objCierre(), visitedInPath, dest)) {
                continue;
            }
            String nextPatron = state.patron() + ";" + even;
            if (ctx.ftSet().contains(dest)) {
                visitedInPath.add(dest);
                encadenarPatronOptimized(ctx, visitedInPath, nextPatron);
                visitedInPath.remove(dest);
                if (ctx.limitReached().get()) {
                    break;
                }
            }
            if (state.currentDepth() < ctx.maxAllowedDepth()) {
                intermediosDFSOptimized(ctx, visitedInPath, new DfsNodeState(dest, nextPatron, state.currentDepth() + 1));
            }
        }
        visitedInPath.remove(state.objini());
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

    private void encadenarPatronOptimized(
            TraversalContext ctx,
            Set<String> visitedInPath,
            String patron) {
        String primero = extractFirstSource(patron);
        String ultimo = extractLastDest(patron);

        List<String> candidateInicios = ctx.iniciosByDest().getOrDefault(primero, Collections.emptyList());
        List<String> candidateFinales = ctx.finalesBySrc().getOrDefault(ultimo, Collections.emptyList());
        if (candidateInicios.isEmpty() || candidateFinales.isEmpty()) {
            return;
        }

        Set<String> patronesConInicio = prependValidStartEvents(candidateInicios, visitedInPath, patron);
        appendValidEndEvents(ctx, patronesConInicio, candidateFinales);
    }

    private static Set<String> prependValidStartEvents(
            List<String> candidateInicios,
            Set<String> visitedInPath,
            String patron) {
        Set<String> patronesSeen = new LinkedHashSet<>();
        for (String objin : candidateInicios) {
            if (!visitedInPath.contains(eventSource(objin))) {
                patronesSeen.add(objin + patron);
            }
        }
        return patronesSeen;
    }

    private void appendValidEndEvents(
            TraversalContext ctx,
            Set<String> patronesConInicio,
            List<String> candidateFinales) {
        for (String pattern : patronesConInicio) {
            for (String fin : candidateFinales) {
                String fullPattern = pattern + ";" + fin;
                List<String> objs = listObjectsPatron(fullPattern);
                if (ctx.objCSet().contains(objs.get(objs.size() - 1))) {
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

    private static PathwayEvent buildPathwayEvent(DomainBuildContext ctx, String segment, int position) {
        String first = unquoteAtom(eventSource(segment));
        String rel = unquoteAtom(eventRelation(segment));
        String second = unquoteAtom(eventDest(segment));
        String eventKey = first + "|" + rel + "|" + second;
        String normEventKey = first + "|" + normalizeRelation(rel) + "|" + second;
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

    private static void mergeSummarizedEvent(Map<String, PathwayEvent> uniqueEvents, PathwayEvent ev) {
        String normalizedRel = normalizeRelation(ev.getRelation());
        String key = ev.getFirst() + "|" + normalizedRel + "|" + ev.getSecond();
        PathwayEvent existing = uniqueEvents.get(key);
        if (existing == null) {
            uniqueEvents.put(key, PathwayEvent.builder()
                    .id(ev.getId())
                    .first(ev.getFirst())
                    .relation(normalizedRel)
                    .second(ev.getSecond())
                    .pubmedIds(ev.getPubmedIds() != null ? new ArrayList<>(ev.getPubmedIds()) : new ArrayList<>())
                    .build());
            return;
        }
        if (ev.getPubmedIds() != null && !ev.getPubmedIds().isEmpty()) {
            for (String pmid : ev.getPubmedIds()) {
                if (!existing.getPubmedIds().contains(pmid)) {
                    existing.getPubmedIds().add(pmid);
                }
            }
        }
    }

    private static boolean hasRemainingClosingObject(List<String> objCierre, Set<String> visitedInPath, String currentDest) {
        if (objCierre.isEmpty()) return false;
        if (objCierre.size() > visitedInPath.size() + 1) return true;
        for (String c : objCierre) {
            if (!c.equals(currentDest) && !visitedInPath.contains(c)) return true;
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

    private static String extractFirstSource(String patron) {
        int firstSemi = patron.indexOf(';', 1);
        String firstEv = firstSemi > 0 ? patron.substring(1, firstSemi) : patron.substring(1);
        return eventSource(firstEv);
    }

    private static String extractLastDest(String patron) {
        int lastSemi = patron.lastIndexOf(';');
        String lastEv = lastSemi >= 0 ? patron.substring(lastSemi + 1) : patron;
        return eventDest(lastEv);
    }

    private static List<String> listObjectsPatron(String patron) {
        List<String> res = new ArrayList<>();
        for (String ev : patron.split(";")) {
            if (ev.isBlank()) continue;
            String first = eventSource(ev);
            String second = eventDest(ev);
            if (!res.contains(first)) res.add(first);
            if (!res.contains(second)) res.add(second);
        }
        return res;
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

    private static String normalizeRelation(String rel) {
        if (rel == null) return "association";
        String r = sanitizeRelationToken(rel);
        return switch (r) {
            case "cause", "induce", "stimulate", "stimulation", "activate",
                 "up_regulate", "promote", "enhance", "increase" -> "positive_correlation";
            case "inhibit", "inhibition", "suppress", "down_regulate", "repress",
                 "block", "decrease", "prevent", "prevention", "reduce" -> "negative_correlation";
            case "interact", "complex", "colocalize" -> "bind";
            default -> r;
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
            Map<String, List<String>> iniciosByDest,
            List<String> objEnlace,
            Map<String, List<String>> finalesBySrc,
            List<String> objCierre,
            Set<String> objCSet,
            Set<String> ftSet,
            Map<String, List<String>> intermediosMap,
            Map<String, List<String>> eventoEspecialMap,
            Map<String, List<String>> finalEspecialMap) {
    }

    private record EndIndexTargets(List<String> objCierre, Set<String> objCSet, Set<String> ftSet) {
    }

    private record AssemblyAccumulators(Set<String> uniquePathways, AtomicBoolean limitReached) {
    }

    private record SpecialLinkEvent(String linkObj, String relation, String closingObj) {
    }

    private record ThreeEventTarget(String startSource, String closingObj) {
    }

    private record DfsProgressSnapshot(int index, int total, long lastLogTimeMs) {
    }

    private record AssembledPathways(String pipelineId, Set<String> uniquePathways, ExecutionTiming timing) {
    }
}
