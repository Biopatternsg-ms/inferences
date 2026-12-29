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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathwayAssemblyServiceImplTest {

    @Test
    @DisplayName("Should assemble short 2-event and multi-step DFS pathways without cycles")
    void shouldAssembleShortAndMultiStepPathways() {
        PathwayAssemblyService service = new PathwayAssemblyServiceImpl(100, 30);
        long now = System.currentTimeMillis();

        PrologExtractedEvents extracted = new PrologExtractedEvents(
                List.of("'IFNA1',association,'IRF7'"),
                List.of("'IRF7',bind,'IRF3'", "'STAT1',inhibit,'IRF3'"),
                List.of("'IRF7',association,'STAT1'", "'STAT1',association,'IRF7'"),
                List.of("'IRF7',bind,'IRF3'"),
                List.of(),
                5L
        );

        Set<String> pathways = service.assembleUniquePathways(
                new PathwayAssemblyRequest("pipe-1", extracted, 5, now, now + 30_000L));

        assertEquals(2, pathways.size());
        assertTrue(pathways.contains("'IFNA1',association,'IRF7';'IRF7',bind,'IRF3'"));
        assertTrue(pathways.contains("'IFNA1',association,'IRF7';'IRF7',association,'STAT1';'STAT1',inhibit,'IRF3'"));
    }

    @Test
    @DisplayName("Should enforce maxPathwaysLimit safely")
    void shouldEnforceMaxPathwaysLimit() {
        PathwayAssemblyService service = new PathwayAssemblyServiceImpl(1, 30);
        long now = System.currentTimeMillis();

        PrologExtractedEvents extracted = new PrologExtractedEvents(
                List.of("'L1',association,'P1'"),
                List.of("'P1',bind,'T1'", "'P1',inhibit,'T2'"),
                List.of(),
                List.of("'P1',bind,'T1'", "'P1',inhibit,'T2'"),
                List.of(),
                5L
        );

        Set<String> pathways = service.assembleUniquePathways(
                new PathwayAssemblyRequest("pipe-cap", extracted, 5, now, now + 30_000L));

        assertEquals(1, pathways.size());
    }

    @Test
    @DisplayName("Should assemble 2-event and 3-event short pathways for positive_correlation and negative_correlation while skipping self-loops")
    void shouldAssembleRegulatoryShortPathwaysAndSkipSelfLoops() {
        PathwayAssemblyService service = new PathwayAssemblyServiceImpl(100, 30);
        long now = System.currentTimeMillis();

        PrologExtractedEvents extracted = new PrologExtractedEvents(
                List.of("'OXYSTEROLS',association,'NR1H2'", "'OXYSTEROLS',association,'CYP7A1'"),
                List.of("'NR1H2',positive_correlation,'CYP7A1'"),
                List.of(),
                List.of("'NR1H2',positive_correlation,'CYP7A1'", "'CYP7A1',positive_correlation,'CYP7A1'"),
                List.of("'OXYSTEROLS',positive_correlation,'CYP7A1'", "'OXYSTEROLS',negative_correlation,'CYP7A1'"),
                5L
        );

        Set<String> pathways = service.assembleUniquePathways(
                new PathwayAssemblyRequest("pipe-reg", extracted, 5, now, now + 30_000L));

        assertEquals(3, pathways.size());
        assertTrue(pathways.contains("'OXYSTEROLS',association,'NR1H2';'NR1H2',positive_correlation,'CYP7A1'"));
        assertTrue(pathways.contains("'OXYSTEROLS',association,'NR1H2';'NR1H2',positive_correlation,'CYP7A1';'OXYSTEROLS',positive_correlation,'CYP7A1'"));
        assertTrue(pathways.contains("'OXYSTEROLS',association,'NR1H2';'NR1H2',positive_correlation,'CYP7A1';'OXYSTEROLS',negative_correlation,'CYP7A1'"));
    }
}
