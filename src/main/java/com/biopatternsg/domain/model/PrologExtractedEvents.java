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

import java.util.List;

/**
 * Domain value object holding the five categorized event lists extracted by SWI-Prolog.
 */
public record PrologExtractedEvents(
        List<String> startEvents,
        List<String> endEvents,
        List<String> intermediateEvents,
        List<String> specialEvents,
        List<String> specialEndEvents,
        long prologExecutionTimeMs
) {
    public PrologExtractedEvents {
        startEvents = startEvents != null ? startEvents : List.of();
        endEvents = endEvents != null ? endEvents : List.of();
        intermediateEvents = intermediateEvents != null ? intermediateEvents : List.of();
        specialEvents = specialEvents != null ? specialEvents : List.of();
        specialEndEvents = specialEndEvents != null ? specialEndEvents : List.of();
    }
}
