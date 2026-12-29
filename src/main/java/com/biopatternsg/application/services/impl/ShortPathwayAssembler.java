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

import com.biopatternsg.domain.model.ShortPatternContext;
import com.biopatternsg.domain.util.LogSanitizer;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Assembles short biological pathways (2-event direct links and 3-event regulatory triangles)
 * that do not require intermediate DFS traversal.
 */
@Slf4j
final class ShortPathwayAssembler {

    private static final Set<String> REGULATORY_RELATIONS = Set.of(
            "positive_correlation",
            "negative_correlation",
            "regulate",
            "cause",
            "stimulate",
            "stimulation",
            "inhibit",
            "inhibition",
            "prevent",
            "prevention"
    );

    private final int maxPathwaysLimit;

    ShortPathwayAssembler(int maxPathwaysLimit) {
        this.maxPathwaysLimit = maxPathwaysLimit;
    }

    void assemble(String pipelineId, ShortPatternContext ctx) {
        long startMs = System.currentTimeMillis();
        for (String linkObject : ctx.linkObjects()) {
            if (ctx.limitReached().get()) {
                break;
            }
            List<String> candidateStartEvents = ctx.startEventsByDestination()
                    .getOrDefault(linkObject, Collections.emptyList());
            if (!candidateStartEvents.isEmpty()) {
                collectForLink(ctx, linkObject, candidateStartEvents);
            }
        }
        log.info("[STEP 5/7 - SHORT PATTERNS] [pipelineId={}] Generated {} unique short pathways (2-3 events) in {} ms",
                LogSanitizer.sanitize(pipelineId), ctx.uniquePathways().size(), System.currentTimeMillis() - startMs);
    }

    private void collectForLink(
            ShortPatternContext ctx,
            String linkObject,
            List<String> candidateStartEvents) {
        for (String closingObject : ctx.closingObjects()) {
            if (ctx.limitReached().get()) {
                return;
            }
            if (closingObject.equals(linkObject)) {
                continue;
            }
            List<String> specialRelations = ctx.specialEventsByPair()
                    .getOrDefault(linkObject + "->" + closingObject, Collections.emptyList());
            for (String relation : specialRelations) {
                collectForSpecialEvent(ctx, candidateStartEvents, new SpecialLinkEvent(linkObject, relation, closingObject));
                if (ctx.limitReached().get()) {
                    return;
                }
            }
        }
    }

    private void collectForSpecialEvent(
            ShortPatternContext ctx,
            List<String> candidateStartEvents,
            SpecialLinkEvent special) {
        String closingSegment = special.linkObject() + "," + special.relation() + "," + special.closingObject();
        boolean twoEventValid = isTwoEventRelationValid(special.relation());

        for (String startEvent : candidateStartEvents) {
            String startSource = PathwayEventStringParser.eventSource(startEvent);
            if (special.closingObject().equals(startSource)) {
                continue;
            }
            if (twoEventValid && addPathwayOrStop(ctx.uniquePathways(), ctx.limitReached(), startEvent + ";" + closingSegment)) {
                return;
            }
            if (collectThreeEventTriangles(
                    ctx, startEvent + ";" + closingSegment, new ThreeEventTarget(startSource, special.closingObject()))) {
                return;
            }
        }
    }

    private boolean collectThreeEventTriangles(
            ShortPatternContext ctx,
            String baseTwoEventPattern,
            ThreeEventTarget target) {
        List<String> specialEndRelations = ctx.specialEndEventsByPair()
                .getOrDefault(target.startSource() + "->" + target.closingObject(), Collections.emptyList());
        for (String specialEndRelation : specialEndRelations) {
            String pattern = baseTwoEventPattern + ";" + target.startSource()
                    + "," + specialEndRelation + "," + target.closingObject();
            if (isRegulatoryRelation(specialEndRelation)
                    && addPathwayOrStop(ctx.uniquePathways(), ctx.limitReached(), pattern)) {
                return true;
            }
        }
        return false;
    }

    private boolean addPathwayOrStop(Set<String> uniquePathways, AtomicBoolean limitReached, String pathway) {
        uniquePathways.add(pathway);
        if (uniquePathways.size() >= maxPathwaysLimit) {
            limitReached.set(true);
            return true;
        }
        return false;
    }

    private static boolean isTwoEventRelationValid(String relation) {
        return "interact".equals(relation) || "bind".equals(relation) || isRegulatoryRelation(relation);
    }

    private static boolean isRegulatoryRelation(String relation) {
        return relation != null && REGULATORY_RELATIONS.contains(relation);
    }

    private record SpecialLinkEvent(String linkObject, String relation, String closingObject) {
    }

    private record ThreeEventTarget(String startSource, String closingObject) {
    }
}
