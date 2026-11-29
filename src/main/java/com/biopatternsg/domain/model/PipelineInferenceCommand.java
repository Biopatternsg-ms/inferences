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
 * Immutable command encapsulating inputs for production pipeline pathway inference.
 */
public record PipelineInferenceCommand(
        String pipelineId,
        String user,
        List<String> restrictedObjects,
        List<String> closingObjects,
        boolean summarizeKb,
        Integer maxDepth
) {
    public PipelineInferenceCommand {
        restrictedObjects = restrictedObjects != null ? List.copyOf(restrictedObjects) : List.of();
        closingObjects = closingObjects != null ? List.copyOf(closingObjects) : List.of();
    }
}
