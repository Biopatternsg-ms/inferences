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
package com.biopatternsg.application.usecase;

import com.biopatternsg.application.services.PathwayGraphConsolidationService;
import com.biopatternsg.application.services.PathwayGroupingService;
import com.biopatternsg.application.services.PathwayRoleEnricher;
import com.biopatternsg.application.services.impl.PathwayGraphConsolidationServiceImpl;
import com.biopatternsg.application.services.impl.PathwayGroupingServiceImpl;
import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.DynamicInferenceInput;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.domain.model.KbObject;
import com.biopatternsg.domain.model.PathwayEvent;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.domain.model.PrologExtractedEvents;
import com.biopatternsg.domain.port.in.RunPipelineInference;
import com.biopatternsg.domain.port.out.PrologExecutionPort;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;
import com.biopatternsg.domain.port.out.repositories.KnowledgeBaseRepository;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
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
 * Use case for orchestrating dynamic and production pipeline pathway inference.
 */
@Slf4j
@ApplicationScoped
public class RunPipelineInferenceUseCase implements RunPipelineInference {

    private static final int DEFAULT_MAX_DEPTH = 5;
    private static final int DEFAULT_MAX_PATHWAYS = 200_000;
    private static final int DEFAULT_EXECUTION_TIMEOUT_SECONDS = 180;
    private static final long PROGRESS_LOG_INTERVAL_MS = 2000L;

    private final PrologExecutionPort prologExecutionPort;
    private final PathwayRepository pathwayRepository;
    private final KnowledgeBaseRepository knowledgeBaseRepository;
    private final InferenceRepository inferenceRepository;
    private final PathwayGroupingService pathwayGroupingService;
    private final PathwayGraphConsolidationService pathwayGraphConsolidationService;
    private final int maxPathwaysLimit;
    private final int executionTimeoutSeconds;

    @Inject
    public RunPipelineInferenceUseCase(
            PrologExecutionPort prologExecutionPort,
            PathwayRepository pathwayRepository,
            KnowledgeBaseRepository knowledgeBaseRepository,
            InferenceRepository inferenceRepository,
            PathwayGroupingService pathwayGroupingService,
            PathwayGraphConsolidationService pathwayGraphConsolidationService,
            @ConfigProperty(name = "inference.prolog.timeout-seconds", defaultValue = "30") int timeoutSeconds,
            @ConfigProperty(name = "inference.max-pathways", defaultValue = "200000") int maxPathwaysLimit,
            @ConfigProperty(name = "inference.execution-timeout-seconds", defaultValue = "180") int executionTimeoutSeconds) {
        this.prologExecutionPort = prologExecutionPort;
        this.pathwayRepository = pathwayRepository;
        this.knowledgeBaseRepository = knowledgeBaseRepository;
        this.inferenceRepository = inferenceRepository;
        this.pathwayGroupingService = pathwayGroupingService;
        this.pathwayGraphConsolidationService = pathwayGraphConsolidationService;
        this.maxPathwaysLimit = maxPathwaysLimit > 0 ? maxPathwaysLimit : DEFAULT_MAX_PATHWAYS;
        this.executionTimeoutSeconds = executionTimeoutSeconds > 0 ? executionTimeoutSeconds : DEFAULT_EXECUTION_TIMEOUT_SECONDS;
    }

    public RunPipelineInferenceUseCase(
            PrologExecutionPort prologExecutionPort,
            PathwayRepository pathwayRepository,
            KnowledgeBaseRepository knowledgeBaseRepository,
            InferenceRepository inferenceRepository,
            int maxPathwaysLimit,
            int executionTimeoutSeconds) {
        this(
                prologExecutionPort,
                pathwayRepository,
                knowledgeBaseRepository,
                inferenceRepository,
                new PathwayGroupingServiceImpl(),
                new PathwayGraphConsolidationServiceImpl(),
                30,
                maxPathwaysLimit,
                executionTimeoutSeconds
        );
    }

    @Override
    public DynamicExecutionResult runDynamicInference(DynamicInferenceInput input) {
        if (input == null) {
            throw new IllegalArgumentException("DynamicInferenceInput cannot be null");
        }
        long startTime = System.currentTimeMillis();
        long deadlineMs = startTime + (executionTimeoutSeconds * 1000L);
        String pipelineId = input.getPipelineId() != null ? input.getPipelineId() : "anon";
        int effectiveMaxDepth = input.getMaxDepth() > 0 ? input.getMaxDepth() : DEFAULT_MAX_DEPTH;

        try {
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

            PrologExtractedEvents extracted = prologExecutionPort.executeDynamicProlog(
                    input, objectsPl.toString(), kbPl, hasClosingFilter, executionTimeoutSeconds);

            Set<String> uniquePathways = buildUniquePathways(
                    pipelineId, extracted, effectiveMaxDepth, startTime, deadlineMs);

            long durationMs = System.currentTimeMillis() - startTime;
            List<BiologicalPathway> domainPathways = buildDomainPathways(
                    pipelineId, input.getUser(), uniquePathways, eventIdMap, eventPubmedMap, primaryRoleMap);

            List<GroupedPathway> groupedPathways = pathwayGroupingService.buildGroupedPathways(
                    pipelineId, input.getUser(), domainPathways, primaryRoleMap, eventPubmedMap);

            PathwayGraph graph = pathwayGraphConsolidationService.buildConsolidatedGraph(
                    pipelineId, input.getUser(), domainPathways, primaryRoleMap, durationMs);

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
        } catch (Throwable t) {
            log.error("[INFERENCE ERROR] [pipelineId={}] Failed executing dynamic inference in RAM-disk after {} ms: {}",
                    LogSanitizer.sanitize(pipelineId), System.currentTimeMillis() - startTime, LogSanitizer.sanitize(t.getMessage()), t);
            if (t instanceof Error err) {
                throw err;
            }
            if (t instanceof RuntimeException re) {
                throw re;
            }
            throw new RuntimeException("Dynamic inference error: " + t.getMessage(), t);
        }
    }

    @Override
    public DynamicExecutionResult runPipelineInference(
            String pipelineId,
            String user,
            List<String> restrictedObjects,
            List<String> closingObjects,
            boolean summarizeKb,
            Integer maxDepth) {
        if (pipelineId == null || pipelineId.isBlank()) {
            throw new IllegalArgumentException("pipelineId cannot be null or blank");
        }
        if (knowledgeBaseRepository == null || pathwayRepository == null) {
            throw new IllegalStateException("Repositories are not configured for pipeline inference");
        }
        if (inferenceRepository == null) {
            throw new IllegalStateException("InferenceRepository is not configured for pipeline inference");
        }

        Inference inference = inferenceRepository.findByPipelineId(pipelineId)
                .orElseThrow(() -> new IllegalArgumentException("No inference configuration found in inferences collection for pipelineId: " + pipelineId));

        boolean effectiveSummarizeKb = summarizeKb || Boolean.TRUE.equals(inference.getSummarizeKb());
        int configuredMaxDepth = inference.getMaxDepth() != null && inference.getMaxDepth() > 0
                ? inference.getMaxDepth()
                : DEFAULT_MAX_DEPTH;
        int effectiveMaxDepth = maxDepth != null && maxDepth > 0 ? maxDepth : configuredMaxDepth;

        List<KbObject> objects = resolveBiologicalObjects(inference, pipelineId);
        if (objects.isEmpty()) {
            throw new IllegalArgumentException("No biological objects found in knowledge base for pipelineId: " + pipelineId);
        }

        String restrictionLevel = inference.getRestrictionLevel() != null ? inference.getRestrictionLevel() : "UNRESTRICTED";
        List<String> targetObjects = restrictedObjects != null && !restrictedObjects.isEmpty()
                ? restrictedObjects
                : objects.stream().map(KbObject::getName).toList();

        List<PathwayEvent> events = knowledgeBaseRepository.findEventsByPipelineIdAndRestriction(
                pipelineId, restrictionLevel, targetObjects);
        if (events == null || events.isEmpty()) {
            throw new IllegalArgumentException("No biological events found in knowledge base for pipelineId: " + pipelineId);
        }

        List<String> effectiveClosing = closingObjects != null && !closingObjects.isEmpty()
                ? closingObjects
                : (inference.getClosingObjects() != null ? inference.getClosingObjects() : List.of());

        List<String> effectiveStartFirstRoles = resolveOrDefault(inference.getStartFirstRoles(), List.of("ligand"));
        List<String> effectiveStartSecondRoles = resolveOrDefault(inference.getStartSecondRoles(), List.of("protein"));
        List<String> effectiveIntermediateFirstRoles = resolveOrDefault(inference.getIntermediateFirstRoles(), List.of("protein"));
        List<String> effectiveIntermediateSecondRoles = resolveOrDefault(inference.getIntermediateSecondRoles(), List.of("protein"));
        List<String> effectiveEndFirstRoles = resolveOrDefault(inference.getEndFirstRoles(), List.of("protein"));
        List<String> effectiveEndSecondRoles = resolveOrDefault(inference.getEndSecondRoles(), List.of("protein"));

        log.info("[STEP 1/7 - KB LOAD] [pipelineId={}] Starting production inference: user={}, restrictionLevel={}, objects={}, events={}, closingObjects={}, summarizeKb={}, maxDepth={}, startRoles=[{}, {}], intermediateRoles=[{}, {}], endRoles=[{}, {}]",
                LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(user), LogSanitizer.sanitize(restrictionLevel),
                objects.size(), events.size(), effectiveClosing.size(), effectiveSummarizeKb, effectiveMaxDepth,
                LogSanitizer.sanitize(effectiveStartFirstRoles), LogSanitizer.sanitize(effectiveStartSecondRoles),
                LogSanitizer.sanitize(effectiveIntermediateFirstRoles), LogSanitizer.sanitize(effectiveIntermediateSecondRoles),
                LogSanitizer.sanitize(effectiveEndFirstRoles), LogSanitizer.sanitize(effectiveEndSecondRoles));

        long deletedPrevious = pathwayRepository.deleteByPipelineId(pipelineId);
        log.info("[STEP 1/7 - KB LOAD] [pipelineId={}] Cleared {} previous pathways before launching new inference",
                LogSanitizer.sanitize(pipelineId), deletedPrevious);

        DynamicInferenceInput input = DynamicInferenceInput.builder()
                .pipelineId(pipelineId)
                .user(user)
                .events(events)
                .objects(objects)
                .restrictedObjects(restrictedObjects != null ? restrictedObjects : List.of())
                .closingObjects(effectiveClosing)
                .summarizeKb(effectiveSummarizeKb)
                .maxDepth(effectiveMaxDepth)
                .startFirstRoles(effectiveStartFirstRoles)
                .startSecondRoles(effectiveStartSecondRoles)
                .intermediateFirstRoles(effectiveIntermediateFirstRoles)
                .intermediateSecondRoles(effectiveIntermediateSecondRoles)
                .endFirstRoles(effectiveEndFirstRoles)
                .endSecondRoles(effectiveEndSecondRoles)
                .build();

        DynamicExecutionResult result = runDynamicInference(input);
        persistInferenceResults(pipelineId, result);

        log.info("[INFERENCE COMPLETE] [pipelineId={}] Production pipeline inference finished successfully in {} ms (pathways={}, groups={})",
                LogSanitizer.sanitize(pipelineId), result.getExecutionTimeMs(), result.getGeneratedPathwaysCount(),
                result.getGroupedPathways() != null ? result.getGroupedPathways().size() : 0);

        return result;
    }

    private void persistInferenceResults(String pipelineId, DynamicExecutionResult result) {
        if (result.getPathways() != null && !result.getPathways().isEmpty()) {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting {} inferred pathways to MongoDB...",
                    LogSanitizer.sanitize(pipelineId), result.getPathways().size());
            pathwayRepository.savePathwaysBatch(result.getPathways());
        } else {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] 0 pathways generated; skipping batch insert",
                    LogSanitizer.sanitize(pipelineId));
        }

        if (result.getGroupedPathways() != null && !result.getGroupedPathways().isEmpty()) {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting {} consolidated grouped pathways to MongoDB...",
                    LogSanitizer.sanitize(pipelineId), result.getGroupedPathways().size());
            pathwayRepository.saveGroupedPathwaysBatch(result.getGroupedPathways());
        } else {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] 0 grouped pathways generated; skipping grouped batch insert",
                    LogSanitizer.sanitize(pipelineId));
        }

        if (result.getGraph() != null) {
            log.info("[STEP 7/7 - MONGO PERSISTENCE] [pipelineId={}] Persisting pathway graph ({} nodes, {} edges) to MongoDB...",
                    LogSanitizer.sanitize(pipelineId), result.getGraph().getNodes().size(), result.getGraph().getEdges().size());
            pathwayRepository.savePathwayGraph(result.getGraph());
        }
    }

    private static List<String> resolveOrDefault(List<String> value, List<String> fallback) {
        return value != null && !value.isEmpty() ? value : fallback;
    }

    private Set<String> buildObjectsProlog(
            DynamicInferenceInput input,
            StringBuilder objectsPl,
            Map<String, String> primaryRoleMap) {
        objectsPl.append(":- style_check(-discontiguous).\n");
        objectsPl.append(":- dynamic protein/1, enzyme/1, ligand/1, receptor/1, transcription_factor/1, adaptor_protein/1, disease/1, restricted_obj/1, closing_obj/1.\n");
        objectsPl.append(":- discontiguous protein/1, enzyme/1, ligand/1, receptor/1, transcription_factor/1, adaptor_protein/1, disease/1, restricted_obj/1, closing_obj/1.\n\n");

        Set<String> allObjectNames = new LinkedHashSet<>();
        if (input.getObjects() != null) {
            for (KbObject obj : input.getObjects()) {
                if (obj.getName() == null || obj.getName().isBlank()) {
                    continue;
                }
                String name = normalizeObjectName(obj.getName());
                String escapedName = escapePrologAtom(name);
                allObjectNames.add(name);
                primaryRoleMap.put(name, resolvePrimaryRole(obj.getRoles()));

                List<String> roles = obj.getRoles() != null ? obj.getRoles() : List.of();
                for (String r : roles) {
                    String pred = toPrologRolePredicate(r);
                    if (pred != null && !"protein".equals(pred)) {
                        objectsPl.append(pred).append("('").append(escapedName).append("').\n");
                    }
                }
                objectsPl.append("protein('").append(escapedName).append("').\n");
            }
        }
        return allObjectNames;
    }

    private void indexSourceEvents(
            List<PathwayEvent> sourceEvents,
            Map<String, String> eventIdMap,
            Map<String, List<String>> eventPubmedMap) {
        for (PathwayEvent ev : sourceEvents) {
            if (ev == null) {
                continue;
            }
            String f = normalizeObjectName(ev.getFirst());
            String r = ev.getRelation() != null ? ev.getRelation().toLowerCase().trim().replace("-", "_").replace(" ", "_") : "";
            String normR = normalizeRelation(r);
            String s = normalizeObjectName(ev.getSecond());
            String rawKey = f + "|" + r + "|" + s;
            String normKey = f + "|" + normR + "|" + s;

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
                mergePubmedIds(eventPubmedMap, f.toLowerCase() + "|" + r + "|" + s.toLowerCase(), ev.getPubmedIds());
                mergePubmedIds(eventPubmedMap, f.toLowerCase() + "|" + normR + "|" + s.toLowerCase(), ev.getPubmedIds());
            }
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
            String f = normalizeObjectName(ev.getFirst());
            String r = ev.getRelation().toLowerCase().trim().replace("-", "_").replace(" ", "_");
            String s = normalizeObjectName(ev.getSecond());
            allObjectNames.add(f);
            allObjectNames.add(s);
            primaryRoleMap.putIfAbsent(f, "protein");
            primaryRoleMap.putIfAbsent(s, "protein");

            if (seenEvents.add(f + "|" + r + "|" + s)) {
                kbPl.append("event('").append(escapePrologAtom(f)).append("', ")
                        .append(r).append(", '")
                        .append(escapePrologAtom(s)).append("').\n");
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
        Set<String> uniqueRestricted = new LinkedHashSet<>();
        for (String rObj : restricted) {
            if (rObj != null && !rObj.isBlank()) {
                String trimmed = normalizeObjectName(rObj);
                if (uniqueRestricted.add(trimmed)) {
                    objectsPl.append("restricted_obj('").append(escapePrologAtom(trimmed)).append("').\n");
                }
            }
        }
    }

    private boolean appendClosingFacts(DynamicInferenceInput input, StringBuilder objectsPl) {
        boolean hasClosingFilter = false;
        Set<String> uniqueClosing = new LinkedHashSet<>();
        if (input.getClosingObjects() != null && !input.getClosingObjects().isEmpty()) {
            for (String cObj : input.getClosingObjects()) {
                if (cObj != null && !cObj.isBlank()) {
                    String trimmed = normalizeObjectName(cObj);
                    if (uniqueClosing.add(trimmed)) {
                        objectsPl.append("closing_obj('").append(escapePrologAtom(trimmed)).append("').\n");
                        hasClosingFilter = true;
                    }
                }
            }
        }
        return hasClosingFilter;
    }

    private Set<String> buildUniquePathways(
            String pipelineId,
            PrologExtractedEvents extracted,
            int effectiveMaxDepth,
            long startTime,
            long deadlineMs) {
        List<String> listaInicio = extracted.startEvents();
        List<String> listaFin = extracted.endEvents();
        List<String> intermediosAll = extracted.intermediateEvents();
        List<String> eventoEspecialAll = extracted.specialEvents();
        List<String> finalEspecialAll = extracted.specialEndEvents();

        Map<String, List<String>> iniciosByDest = new LinkedHashMap<>();
        List<String> objEnlace = new ArrayList<>();
        Set<String> objEnlaceSeen = new HashSet<>();
        for (String ev : listaInicio) {
            String dest = eventDest(ev);
            iniciosByDest.computeIfAbsent(dest, k -> new ArrayList<>()).add(ev);
            if (objEnlaceSeen.add(dest)) {
                objEnlace.add(dest);
            }
        }

        Map<String, List<String>> finalesBySrc = new LinkedHashMap<>();
        List<String> objCierre = new ArrayList<>();
        Set<String> objCSet = new LinkedHashSet<>();
        Set<String> ftSet = new LinkedHashSet<>();
        for (String ev : listaFin) {
            String s = eventSource(ev);
            String d = eventDest(ev);
            finalesBySrc.computeIfAbsent(s, k -> new ArrayList<>()).add(ev);
            ftSet.add(s);
            if (objCSet.add(d)) {
                objCierre.add(d);
            }
        }

        Map<String, List<String>> intermediosMap = new LinkedHashMap<>();
        for (String ev : intermediosAll) {
            intermediosMap.computeIfAbsent(eventSource(ev), k -> new ArrayList<>()).add(ev);
        }

        Map<String, List<String>> eventoEspecialMap = indexSpecialEvents(eventoEspecialAll);
        Map<String, List<String>> finalEspecialMap = indexSpecialEvents(finalEspecialAll);

        log.info("[STEP 4/7 - EVENTS EXTRACTED] [pipelineId={}] inicios={}, finales={}, intermedios={}, eventoEspecial={}, finalEspecial={} | linkObjects={}, ftSources={}, closingTargets={}",
                LogSanitizer.sanitize(pipelineId), listaInicio.size(), listaFin.size(), intermediosAll.size(),
                eventoEspecialAll.size(), finalEspecialAll.size(), objEnlace.size(), ftSet.size(), objCierre.size());

        Set<String> uniquePathways = new LinkedHashSet<>();
        AtomicBoolean limitReached = new AtomicBoolean(false);

        long shortStart = System.currentTimeMillis();
        collectShortPatterns(objEnlace, objCierre, iniciosByDest, eventoEspecialMap, finalEspecialMap,
                uniquePathways, limitReached);
        log.info("[STEP 5/7 - SHORT PATTERNS] [pipelineId={}] Generated {} unique short pathways (2-3 events) in {} ms",
                LogSanitizer.sanitize(pipelineId), uniquePathways.size(), System.currentTimeMillis() - shortStart);

        long lastLogTime = System.currentTimeMillis();
        AtomicLong dfsVisitedNodes = new AtomicLong(0L);
        log.info("[STEP 6/7 - DFS MULTI-STEP] [pipelineId={}] Starting multi-step DFS across {} link objects (effectiveMaxDepth={}, maxPathwaysLimit={}, timeout={}s)",
                LogSanitizer.sanitize(pipelineId), objEnlace.size(), effectiveMaxDepth, maxPathwaysLimit, executionTimeoutSeconds);

        for (int idx = 0; idx < objEnlace.size(); idx++) {
            if (limitReached.get() || System.currentTimeMillis() > deadlineMs) {
                limitReached.set(true);
                break;
            }
            intermediosDFSOptimized(new HashSet<>(), objEnlace.get(idx), "", 0, effectiveMaxDepth,
                    objCierre, intermediosMap, ftSet, iniciosByDest, finalesBySrc, objCSet,
                    uniquePathways, deadlineMs, limitReached, dfsVisitedNodes);

            long now = System.currentTimeMillis();
            if (now - lastLogTime >= PROGRESS_LOG_INTERVAL_MS || idx == objEnlace.size() - 1) {
                lastLogTime = now;
                int pct = objEnlace.isEmpty() ? 100 : (int) ((idx + 1) * 100L / objEnlace.size());
                log.info("[STEP 6/7 - DFS PROGRESS] [pipelineId={}] Link object {}/{} ({}%) | uniquePathways={} | dfsNodesVisited={} | elapsed={} ms",
                        LogSanitizer.sanitize(pipelineId), idx + 1, objEnlace.size(), pct, uniquePathways.size(),
                        dfsVisitedNodes.get(), now - startTime);
            }
        }

        if (limitReached.get()) {
            log.warn("[STEP 6/7 - DFS LIMIT REACHED] [pipelineId={}] Search stopped safely at {} unique pathways (maxLimit={}, timeout={}s, elapsed={} ms)",
                    LogSanitizer.sanitize(pipelineId), uniquePathways.size(), maxPathwaysLimit, executionTimeoutSeconds,
                    System.currentTimeMillis() - startTime);
        }
        return uniquePathways;
    }

    private static Map<String, List<String>> indexSpecialEvents(List<String> events) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String ev : events) {
            String key = eventSource(ev) + "->" + eventDest(ev);
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(eventRelation(ev));
        }
        return map;
    }

    private void collectShortPatterns(
            List<String> objEnlace,
            List<String> objCierre,
            Map<String, List<String>> iniciosByDest,
            Map<String, List<String>> eventoEspecialMap,
            Map<String, List<String>> finalEspecialMap,
            Set<String> uniquePathways,
            AtomicBoolean limitReached) {
        for (String e : objEnlace) {
            if (limitReached.get()) break;
            List<String> candidateInicios = iniciosByDest.getOrDefault(e, Collections.emptyList());
            if (candidateInicios.isEmpty()) continue;

            for (String f : objCierre) {
                if (limitReached.get()) break;
                for (String evento : eventoEspecialMap.getOrDefault(e + "->" + f, Collections.emptyList())) {
                    String fin = e + "," + evento + "," + f;
                    String classified = classifyEvent(evento);
                    boolean isTwoEventValid = "interact".equals(evento) || "bind".equals(evento)
                            || "regulate".equals(classified) || "inhibit".equals(classified);

                    for (String inEv : candidateInicios) {
                        String inSrc = eventSource(inEv);
                        if (isTwoEventValid && !f.equals(inSrc)) {
                            uniquePathways.add(inEv + ";" + fin);
                            if (uniquePathways.size() >= maxPathwaysLimit) {
                                limitReached.set(true);
                                return;
                            }
                        }
                        for (String fe : finalEspecialMap.getOrDefault(inSrc + "->" + f, Collections.emptyList())) {
                            String feClassified = classifyEvent(fe);
                            if ("regulate".equals(feClassified) || "inhibit".equals(feClassified)) {
                                uniquePathways.add(inEv + ";" + fin + ";" + inSrc + "," + fe + "," + f);
                                if (uniquePathways.size() >= maxPathwaysLimit) {
                                    limitReached.set(true);
                                    return;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void intermediosDFSOptimized(
            Set<String> visitedInPath,
            String objini,
            String patron,
            int currentDepth,
            int maxAllowedDepth,
            List<String> objCierre,
            Map<String, List<String>> intermediosMap,
            Set<String> ftSet,
            Map<String, List<String>> iniciosByDest,
            Map<String, List<String>> finalesBySrc,
            Set<String> objCSet,
            Set<String> uniquePathways,
            long deadlineMs,
            AtomicBoolean limitReached,
            AtomicLong dfsVisitedNodes) {
        if (limitReached.get()) return;
        long visitedCount = dfsVisitedNodes.incrementAndGet();
        if ((visitedCount & 0x3FFL) == 0L && System.currentTimeMillis() > deadlineMs) {
            limitReached.set(true);
            return;
        }
        if (uniquePathways.size() >= maxPathwaysLimit) {
            limitReached.set(true);
            return;
        }

        visitedInPath.add(objini);
        for (String even : intermediosMap.getOrDefault(objini, Collections.emptyList())) {
            if (limitReached.get()) break;
            String dest = eventDest(even);
            if (visitedInPath.contains(dest) || !hasRemainingClosingObject(objCierre, visitedInPath, dest)) {
                continue;
            }
            String nextPatron = patron + ";" + even;
            if (ftSet.contains(dest)) {
                visitedInPath.add(dest);
                encadenarPatronOptimized(nextPatron, visitedInPath, iniciosByDest, finalesBySrc,
                        objCSet, uniquePathways, limitReached);
                visitedInPath.remove(dest);
                if (limitReached.get()) break;
            }
            if (currentDepth < maxAllowedDepth) {
                intermediosDFSOptimized(visitedInPath, dest, nextPatron, currentDepth + 1, maxAllowedDepth,
                        objCierre, intermediosMap, ftSet, iniciosByDest, finalesBySrc, objCSet,
                        uniquePathways, deadlineMs, limitReached, dfsVisitedNodes);
            }
        }
        visitedInPath.remove(objini);
    }

    private static boolean hasRemainingClosingObject(List<String> objCierre, Set<String> visitedInPath, String currentDest) {
        if (objCierre.isEmpty()) return false;
        if (objCierre.size() > visitedInPath.size() + 1) return true;
        for (String c : objCierre) {
            if (!c.equals(currentDest) && !visitedInPath.contains(c)) return true;
        }
        return false;
    }

    private void encadenarPatronOptimized(
            String patron,
            Set<String> visitedInPath,
            Map<String, List<String>> iniciosByDest,
            Map<String, List<String>> finalesBySrc,
            Set<String> objCSet,
            Set<String> uniquePathways,
            AtomicBoolean limitReached) {
        int firstSemi = patron.indexOf(';', 1);
        String firstEv = firstSemi > 0 ? patron.substring(1, firstSemi) : patron.substring(1);
        String primero = eventSource(firstEv);
        int lastSemi = patron.lastIndexOf(';');
        String lastEv = lastSemi >= 0 ? patron.substring(lastSemi + 1) : patron;
        String ultimo = eventDest(lastEv);

        List<String> candidateInicios = iniciosByDest.getOrDefault(primero, Collections.emptyList());
        List<String> candidateFinales = finalesBySrc.getOrDefault(ultimo, Collections.emptyList());
        if (candidateInicios.isEmpty() || candidateFinales.isEmpty()) return;

        Set<String> patronesSeen = new LinkedHashSet<>();
        for (String objin : candidateInicios) {
            if (!visitedInPath.contains(eventSource(objin))) {
                patronesSeen.add(objin + patron);
            }
        }
        for (String p : patronesSeen) {
            for (String fin : candidateFinales) {
                String patronF = p + ";" + fin;
                List<String> objs = listObjectsPatron(patronF);
                if (objCSet.contains(objs.get(objs.size() - 1))) {
                    uniquePathways.add(patronF);
                    if (uniquePathways.size() >= maxPathwaysLimit) {
                        limitReached.set(true);
                        return;
                    }
                }
            }
        }
    }

    private List<BiologicalPathway> buildDomainPathways(
            String pipelineId,
            String user,
            Set<String> uniquePathways,
            Map<String, String> eventIdMap,
            Map<String, List<String>> eventPubmedMap,
            Map<String, String> primaryRoleMap) {
        List<BiologicalPathway> domainPathways = new ArrayList<>(uniquePathways.size());
        for (String p : uniquePathways) {
            String[] segments = p.split(";");
            List<PathwayEvent> evList = new ArrayList<>(segments.length);
            Set<String> pathwayObjNames = new LinkedHashSet<>();

            for (int pos = 0; pos < segments.length; pos++) {
                String seg = segments[pos];
                String first = unquoteAtom(eventSource(seg));
                String rel = unquoteAtom(eventRelation(seg));
                String second = unquoteAtom(eventDest(seg));
                String eventKey = first + "|" + rel + "|" + second;
                String normEventKey = first + "|" + normalizeRelation(rel) + "|" + second;
                String eventId = eventIdMap.getOrDefault(eventKey, eventIdMap.get(normEventKey));
                List<String> pmids = eventPubmedMap.getOrDefault(eventId != null ? eventId : "",
                        eventPubmedMap.getOrDefault(eventKey, eventPubmedMap.getOrDefault(normEventKey, List.of())));
                evList.add(PathwayEvent.builder()
                        .id(eventId)
                        .first(first)
                        .relation(rel)
                        .second(second)
                        .position(pos + 1)
                        .pubmedIds(pmids)
                        .build());
                pathwayObjNames.add(first);
                pathwayObjNames.add(second);
            }

            List<PathwayObject> objList = new ArrayList<>(pathwayObjNames.size());
            for (String name : pathwayObjNames) {
                objList.add(new PathwayObject(name, primaryRoleMap.getOrDefault(name, "protein")));
            }

            domainPathways.add(BiologicalPathway.builder()
                    .pipelineId(pipelineId)
                    .user(user)
                    .rawPattern(p)
                    .length(evList.size())
                    .startObject(evList.get(0).getFirst())
                    .endObject(evList.get(evList.size() - 1).getSecond())
                    .events(evList)
                    .objects(objList)
                    .build());
        }
        return domainPathways;
    }

    private List<KbObject> resolveBiologicalObjects(Inference inference, String pipelineId) {
        Map<String, List<String>> rolesMap = inference.getRoles();
        if (rolesMap == null || rolesMap.isEmpty()) {
            throw new IllegalArgumentException("No biological objects with roles found in inferences collection for pipelineId: " + pipelineId);
        }
        log.info("Loaded {} biological objects with roles strictly from inferences collection for pipelineId: {}",
                rolesMap.size(), LogSanitizer.sanitize(pipelineId));
        return rolesMap.entrySet().stream()
                .filter(e -> e.getKey() != null && !e.getKey().isBlank())
                .map(e -> KbObject.builder()
                        .pipelineId(pipelineId)
                        .name(e.getKey().trim())
                        .roles(e.getValue() != null ? e.getValue() : List.of())
                        .build())
                .toList();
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

    public static String resolvePrimaryRole(List<String> roles) {
        return PathwayRoleEnricher.resolvePrimaryRole(roles);
    }

    public static String toPrologRolePredicate(String role) {
        if (role == null || role.isBlank()) return null;
        String clean = role.toLowerCase().trim().replace("-", "_").replace(" ", "_");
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

    public static String buildStartRoleDisjunction(List<String> roles, String varName, String defaultPredicate) {
        List<String> predicates = new ArrayList<>();
        if (roles != null) {
            for (String r : roles) {
                String pred = toPrologRolePredicate(r);
                if (pred != null && !predicates.contains(pred)) {
                    predicates.add(pred);
                }
            }
        }
        if (predicates.isEmpty()) {
            predicates.add(defaultPredicate);
        }
        if (predicates.size() == 1) {
            return predicates.get(0) + "(" + varName + ")";
        }
        return "(" + String.join(" ; ", predicates.stream().map(p -> p + "(" + varName + ")").toList()) + ")";
    }

    public static List<PathwayEvent> summarizeKnowledgeBase(List<PathwayEvent> events) {
        if (events == null) return Collections.emptyList();
        Map<String, PathwayEvent> uniqueEvents = new LinkedHashMap<>();
        for (PathwayEvent ev : events) {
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
            } else if (ev.getPubmedIds() != null && !ev.getPubmedIds().isEmpty()) {
                for (String pmid : ev.getPubmedIds()) {
                    if (!existing.getPubmedIds().contains(pmid)) {
                        existing.getPubmedIds().add(pmid);
                    }
                }
            }
        }
        return new ArrayList<>(uniqueEvents.values());
    }

    public static String normalizeRelation(String rel) {
        if (rel == null) return "association";
        String r = rel.toLowerCase().trim().replace("-", "_").replace(" ", "_");
        return switch (r) {
            case "cause", "induce", "stimulate", "stimulation", "activate",
                 "up_regulate", "promote", "enhance", "increase" -> "positive_correlation";
            case "inhibit", "inhibition", "suppress", "down_regulate", "repress",
                 "block", "decrease", "prevent", "prevention", "reduce" -> "negative_correlation";
            case "interact", "complex", "colocalize" -> "bind";
            default -> r;
        };
    }
}
