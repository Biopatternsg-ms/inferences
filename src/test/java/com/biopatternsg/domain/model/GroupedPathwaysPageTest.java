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
package com.biopatternsg.domain.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupedPathwaysPageTest {

    @Test
    void isEmptyShouldReturnTrueWhenAllCountsAndCollectionsAreEmpty() {
        GroupedPathwaysPage emptyNullCollections = GroupedPathwaysPage.builder()
                .pipelineId("p-1")
                .totalRawPathways(0)
                .totalGroups(0)
                .build();
        GroupedPathwaysPage emptyLists = GroupedPathwaysPage.builder()
                .pipelineId("p-1")
                .totalRawPathways(0)
                .totalGroups(0)
                .availableLengths(List.of())
                .groups(List.of())
                .build();

        assertTrue(emptyNullCollections.isEmpty());
        assertTrue(emptyLists.isEmpty());
    }

    @Test
    void isEmptyShouldReturnFalseWhenAnyDataExists() {
        assertFalse(GroupedPathwaysPage.builder().totalRawPathways(1).build().isEmpty());
        assertFalse(GroupedPathwaysPage.builder().totalGroups(1).build().isEmpty());
        assertFalse(GroupedPathwaysPage.builder().availableLengths(List.of(2)).build().isEmpty());
        assertFalse(GroupedPathwaysPage.builder().groups(List.of(GroupedPathway.builder().groupId("A->B").build())).build().isEmpty());
    }
}
