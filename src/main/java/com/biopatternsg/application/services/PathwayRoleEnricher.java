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

import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.GroupedPathwayObject;
import com.biopatternsg.domain.model.Inference;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.model.PathwayObject;
import com.biopatternsg.domain.port.out.repositories.InferenceRepository;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Shared stateless helper for resolving configured biological object roles and enriching query results.
 */
public final class PathwayRoleEnricher {

    private PathwayRoleEnricher() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static Map<String, String> resolveConfiguredRoleMap(
            String pipelineId,
            InferenceRepository inferenceRepository) {
        if (pipelineId == null || pipelineId.isBlank() || inferenceRepository == null) {
            return Collections.emptyMap();
        }
        Optional<Inference> inferenceOpt = inferenceRepository.findByPipelineId(pipelineId);
        if (inferenceOpt.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, List<String>> roles = inferenceOpt.get().getRoles();
        if (roles == null || roles.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> roleMap = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : roles.entrySet()) {
            String name = entry.getKey();
            List<String> roleList = entry.getValue();
            if (name != null && !name.isBlank() && roleList != null && !roleList.isEmpty()) {
                roleMap.put(name, resolvePrimaryRole(roleList));
            }
        }
        return roleMap;
    }

    public static void enrichPathwayObjectsRoles(List<BiologicalPathway> pathways, Map<String, String> roleMap) {
        if (pathways == null || pathways.isEmpty() || roleMap == null || roleMap.isEmpty()) {
            return;
        }
        for (BiologicalPathway pathway : pathways) {
            if (pathway == null || pathway.getObjects() == null) {
                continue;
            }
            for (PathwayObject obj : pathway.getObjects()) {
                if (obj == null || obj.getName() == null) {
                    continue;
                }
                String role = roleMap.get(obj.getName());
                if (role != null) {
                    obj.setRole(role);
                }
            }
        }
    }

    public static void enrichGroupedPathwayObjectsRoles(List<GroupedPathway> groups, Map<String, String> roleMap) {
        if (groups == null || groups.isEmpty() || roleMap == null || roleMap.isEmpty()) {
            return;
        }
        for (GroupedPathway group : groups) {
            if (group == null || group.getObjects() == null) {
                continue;
            }
            for (GroupedPathwayObject obj : group.getObjects()) {
                if (obj == null || obj.getName() == null) {
                    continue;
                }
                String role = roleMap.get(obj.getName());
                if (role != null) {
                    obj.setRole(role);
                }
            }
        }
    }

    public static void enrichGraphNodesRoles(PathwayGraph graph, Map<String, String> roleMap) {
        if (graph == null || graph.getNodes() == null || roleMap == null || roleMap.isEmpty()) {
            return;
        }
        for (PathwayObject node : graph.getNodes()) {
            if (node == null || node.getName() == null) {
                continue;
            }
            String role = roleMap.get(node.getName());
            if (role != null) {
                node.setRole(role);
            }
        }
    }

    public static String resolvePrimaryRole(List<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return "protein";
        }
        List<String> lower = roles.stream().map(String::toLowerCase).toList();
        if (lower.contains("enzyme")) return "enzyme";
        if (lower.contains("ligand")) return "ligand";
        if (lower.contains("receptor")) return "receptor";
        if (lower.contains("transcription_factor") || lower.contains("tf")) return "transcription_factor";
        if (lower.contains("adaptor_protein")) return "adaptor_protein";
        if (lower.contains("disease")) return "disease";
        if (lower.contains("variant")) return "variant";
        return "protein";
    }
}
