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
package com.biopatternsg.application.services;

import com.biopatternsg.domain.model.DynamicExecutionResult;
import com.biopatternsg.domain.model.DynamicInferenceInput;
import com.biopatternsg.domain.model.PathwayEvent;

import java.util.List;

/**
 * Application service encapsulating in-memory dynamic pathway inference:
 * Prolog fact generation, SWI-Prolog event extraction, short-pattern and
 * multi-step DFS pathway assembly, grouping, and graph consolidation.
 */
public interface DynamicInferenceService {

    DynamicExecutionResult execute(DynamicInferenceInput input);

    List<PathwayEvent> summarizeKnowledgeBase(List<PathwayEvent> events);
}
