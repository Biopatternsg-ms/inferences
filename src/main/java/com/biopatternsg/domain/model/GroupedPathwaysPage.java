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

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString
@EqualsAndHashCode
public class GroupedPathwaysPage {
    private String pipelineId;
    private long totalRawPathways;
    private long totalGroups;
    private List<Integer> availableLengths;
    private List<String> availableStartObjects;
    private List<String> availableEndObjects;
    private int page;
    private int size;
    private List<GroupedPathway> groups;

    /**
     * Returns {@code true} when this page contains no raw pathways, no grouped pathways,
     * and no available filter lengths.
     */
    public boolean isEmpty() {
        return totalRawPathways == 0
                && totalGroups == 0
                && (availableLengths == null || availableLengths.isEmpty())
                && (groups == null || groups.isEmpty());
    }
}
