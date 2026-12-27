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

import java.util.ArrayList;
import java.util.List;

/**
 * Package-private utility for parsing raw Prolog-formatted pathway event strings ({@code 'A',rel,'B'}).
 */
final class PathwayEventStringParser {

    private PathwayEventStringParser() {
    }

    static String eventSource(String event) {
        int idx = event.indexOf("',");
        return idx >= 0 ? event.substring(0, idx + 1) : event.split(",")[0];
    }

    static String eventRelation(String event) {
        int firstIdx = event.indexOf("',");
        int lastIdx = event.lastIndexOf(",'");
        if (firstIdx >= 0 && lastIdx > firstIdx) {
            return event.substring(firstIdx + 2, lastIdx);
        }
        return event.split(",")[1];
    }

    static String eventDestination(String event) {
        int idx = event.lastIndexOf(",'");
        return idx >= 0 ? event.substring(idx + 1) : event.split(",")[2];
    }

    static List<String> extractPathwayObjects(String pattern) {
        List<String> objects = new ArrayList<>();
        for (String event : pattern.split(";")) {
            if (event.isBlank()) {
                continue;
            }
            String first = eventSource(event);
            String second = eventDestination(event);
            if (!objects.contains(first)) {
                objects.add(first);
            }
            if (!objects.contains(second)) {
                objects.add(second);
            }
        }
        return objects;
    }
}
