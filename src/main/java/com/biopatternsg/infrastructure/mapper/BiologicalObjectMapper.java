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
package com.biopatternsg.infrastructure.mapper;

import com.biopatternsg.domain.model.BiologicalObject;
import com.biopatternsg.infrastructure.dtos.BiologicalObjectDTO;

/**
 * Stateless pure utility mapper for {@link BiologicalObject} domain records.
 */
public final class BiologicalObjectMapper {

    private BiologicalObjectMapper() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static BiologicalObjectDTO modelToResponse(BiologicalObject domain) {
        if (domain == null) {
            return null;
        }
        return new BiologicalObjectDTO(
                domain.name(),
                domain.synonyms(),
                domain.biotypes(),
                domain.meshRoles(),
                domain.roles()
        );
    }
}
