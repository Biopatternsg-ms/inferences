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

import com.biopatternsg.domain.model.DfsNodeState;
import com.biopatternsg.domain.model.TraversalContext;
import com.biopatternsg.domain.util.LogSanitizer;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Assembles multi-step biological pathways by running bounded DFS over intermediate events
 * and chaining compatible start and end events without cycles.
 */
@Slf4j
final class MultiStepDfsPathwayAssembler {

    private static final long PROGRESS_LOG_INTERVAL_MS = 2000L;

    private final int maxPathwaysLimit;
    private final int executionTimeoutSeconds;

    MultiStepDfsPathwayAssembler(int maxPathwaysLimit, int executionTimeoutSeconds) {
        this.maxPathwaysLimit = maxPathwaysLimit;
        this.executionTimeoutSeconds = executionTimeoutSeconds;
    }

    void assemble(TraversalContext ctx, List<String> linkObjects) {
        long lastLogTimeMs = System.currentTimeMillis();
        log.info("[STEP 6/7 - DFS MULTI-STEP] [pipelineId={}] Starting multi-step DFS across {} link objects (effectiveMaxDepth={}, maxPathwaysLimit={}, timeout={}s)",
                LogSanitizer.sanitize(ctx.pipelineId()), linkObjects.size(), ctx.maxAllowedDepth(), maxPathwaysLimit, executionTimeoutSeconds);

        for (int idx = 0; idx < linkObjects.size(); idx++) {
            if (ctx.limitReached().get() || System.currentTimeMillis() > ctx.deadlineMs()) {
                ctx.limitReached().set(true);
                break;
            }
            exploreIntermediatePathsDfs(ctx, new HashSet<>(), new DfsNodeState(linkObjects.get(idx), "", 0));
            lastLogTimeMs = logProgressIfNeeded(ctx, new DfsProgressSnapshot(idx, linkObjects.size(), lastLogTimeMs));
        }

        if (ctx.limitReached().get()) {
            log.warn("[STEP 6/7 - DFS LIMIT REACHED] [pipelineId={}] Search stopped safely at {} unique pathways (maxLimit={}, timeout={}s, elapsed={} ms)",
                    LogSanitizer.sanitize(ctx.pipelineId()), ctx.uniquePathways().size(), maxPathwaysLimit,
                    executionTimeoutSeconds, System.currentTimeMillis() - ctx.startTimeMs());
        }
    }

    private long logProgressIfNeeded(TraversalContext ctx, DfsProgressSnapshot snapshot) {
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
        List<String> outgoingEvents = ctx.intermediateEventsBySource()
                .getOrDefault(state.currentNode(), Collections.emptyList());
        for (int i = 0; i < outgoingEvents.size() && !ctx.limitReached().get(); i++) {
            exploreIntermediateEvent(ctx, visitedInPath, new EdgeExploration(state, outgoingEvents.get(i)));
        }
        visitedInPath.remove(state.currentNode());
    }

    private void exploreIntermediateEvent(
            TraversalContext ctx,
            Set<String> visitedInPath,
            EdgeExploration exploration) {
        DfsNodeState state = exploration.state();
        String intermediateEvent = exploration.intermediateEvent();
        String destination = PathwayEventStringParser.eventDestination(intermediateEvent);
        if (visitedInPath.contains(destination)
                || !hasRemainingClosingObject(ctx.closingObjects(), visitedInPath, destination)) {
            return;
        }
        String nextPattern = state.currentPattern() + ";" + intermediateEvent;
        if (ctx.endEventSources().contains(destination)) {
            visitedInPath.add(destination);
            chainCompletedPathway(ctx, visitedInPath, nextPattern);
            visitedInPath.remove(destination);
        }
        if (!ctx.limitReached().get() && state.currentDepth() < ctx.maxAllowedDepth()) {
            exploreIntermediatePathsDfs(
                    ctx, visitedInPath, new DfsNodeState(destination, nextPattern, state.currentDepth() + 1));
        }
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
        String lastIntermediateDest = extractLastDestination(intermediatePattern);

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
            if (!visitedInPath.contains(PathwayEventStringParser.eventSource(startEvent))) {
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
                List<String> objects = PathwayEventStringParser.extractPathwayObjects(fullPattern);
                if (ctx.closingObjectSet().contains(objects.get(objects.size() - 1))
                        && addPathwayOrStop(ctx.uniquePathways(), ctx.limitReached(), fullPattern)) {
                    return;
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

    private static String extractFirstSource(String pattern) {
        int firstSemi = pattern.indexOf(';', 1);
        String firstEvent = firstSemi > 0 ? pattern.substring(1, firstSemi) : pattern.substring(1);
        return PathwayEventStringParser.eventSource(firstEvent);
    }

    private static String extractLastDestination(String pattern) {
        int lastSemi = pattern.lastIndexOf(';');
        String lastEvent = lastSemi >= 0 ? pattern.substring(lastSemi + 1) : pattern;
        return PathwayEventStringParser.eventDestination(lastEvent);
    }

    private record DfsProgressSnapshot(int index, int total, long lastLogTimeMs) {
    }

    private record EdgeExploration(DfsNodeState state, String intermediateEvent) {
    }
}
