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

import com.biopatternsg.application.services.PathwayAssemblyService;
import com.biopatternsg.domain.model.PathwayAssemblyRequest;
import com.biopatternsg.domain.model.PrologExtractedEvents;
import com.biopatternsg.domain.model.ShortPatternContext;
import com.biopatternsg.domain.model.TraversalContext;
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
 * Default implementation of {@link PathwayAssemblyService}.
 * Indexes Prolog-extracted events once and coordinates {@link ShortPathwayAssembler}
 * and {@link MultiStepDfsPathwayAssembler}.
 */
@Slf4j
@ApplicationScoped
public class PathwayAssemblyServiceImpl implements PathwayAssemblyService {

    private static final int DEFAULT_MAX_PATHWAYS = 200_000;
    private static final int DEFAULT_EXECUTION_TIMEOUT_SECONDS = 180;

    private final ShortPathwayAssembler shortPathwayAssembler;
    private final MultiStepDfsPathwayAssembler multiStepDfsPathwayAssembler;

    @Inject
    public PathwayAssemblyServiceImpl(
            @ConfigProperty(name = "inference.max-pathways", defaultValue = "200000") int maxPathwaysLimit,
            @ConfigProperty(name = "inference.execution-timeout-seconds", defaultValue = "180") int executionTimeoutSeconds) {
        int effectiveLimit = maxPathwaysLimit > 0 ? maxPathwaysLimit : DEFAULT_MAX_PATHWAYS;
        int effectiveTimeout = executionTimeoutSeconds > 0 ? executionTimeoutSeconds : DEFAULT_EXECUTION_TIMEOUT_SECONDS;
        this.shortPathwayAssembler = new ShortPathwayAssembler(effectiveLimit);
        this.multiStepDfsPathwayAssembler = new MultiStepDfsPathwayAssembler(effectiveLimit, effectiveTimeout);
    }

    public PathwayAssemblyServiceImpl() {
        this(DEFAULT_MAX_PATHWAYS, DEFAULT_EXECUTION_TIMEOUT_SECONDS);
    }

    @Override
    public Set<String> assembleUniquePathways(PathwayAssemblyRequest request) {
        if (request == null || request.extractedEvents() == null) {
            return Collections.emptySet();
        }
        String pipelineId = request.pipelineId() != null ? request.pipelineId() : "anon";
        PrologExtractedEvents extracted = request.extractedEvents();

        IndexedExtractedEvents indexed = indexExtractedEvents(extracted);
        logExtractedEventsSummary(pipelineId, extracted, indexed);

        Set<String> uniquePathways = new LinkedHashSet<>();
        AtomicBoolean limitReached = new AtomicBoolean(false);

        ShortPatternContext shortCtx = new ShortPatternContext(
                indexed.linkObjects(), indexed.closingObjects(), indexed.startEventsByDestination(),
                indexed.specialEventsByPair(), indexed.specialEndEventsByPair(),
                uniquePathways, limitReached);

        shortPathwayAssembler.assemble(pipelineId, shortCtx);

        TraversalContext traversalCtx = new TraversalContext(
                pipelineId, request.maxDepth(), request.startTimeMs(), request.deadlineMs(),
                indexed.closingObjects(), indexed.intermediateEventsBySource(), indexed.endEventSources(),
                indexed.startEventsByDestination(), indexed.endEventsBySource(), indexed.closingObjectSet(),
                uniquePathways, limitReached, new AtomicLong(0L));

        multiStepDfsPathwayAssembler.assemble(traversalCtx, indexed.linkObjects());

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
            String destination = PathwayEventStringParser.eventDestination(event);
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
            String source = PathwayEventStringParser.eventSource(event);
            String destination = PathwayEventStringParser.eventDestination(event);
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
            map.computeIfAbsent(PathwayEventStringParser.eventSource(event), k -> new ArrayList<>()).add(event);
        }
        return map;
    }

    private static Map<String, List<String>> indexSpecialEvents(List<String> events) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String event : events) {
            String pairKey = PathwayEventStringParser.eventSource(event) + "->" + PathwayEventStringParser.eventDestination(event);
            map.computeIfAbsent(pairKey, k -> new ArrayList<>()).add(PathwayEventStringParser.eventRelation(event));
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
}
