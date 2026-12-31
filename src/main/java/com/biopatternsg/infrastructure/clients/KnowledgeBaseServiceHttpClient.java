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
package com.biopatternsg.infrastructure.clients;

import com.biopatternsg.infrastructure.dtos.AlignedResultDTO;
import com.biopatternsg.infrastructure.dtos.KbConfigDTO;
import com.biopatternsg.infrastructure.dtos.KbEventDTO;
import com.biopatternsg.infrastructure.dtos.KbEventsByRestrictionRequestDTO;
import com.biopatternsg.infrastructure.dtos.KbObjectDTO;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.util.List;

@RegisterRestClient(configKey = "knowledge-base-service-api")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface KnowledgeBaseServiceHttpClient {

    @GET
    @Path("/knowledge-base/kb-config/{pipelineId}")
    KbConfigDTO getKbConfig(
            @PathParam("pipelineId") String pipelineId
    );

    @GET
    @Path("/knowledge-base/aligned-results/{pipelineId}")
    AlignedResultDTO getAlignedResults(
            @PathParam("pipelineId") String pipelineId
    );

    @POST
    @Path("/knowledge-base/kb-events/{pipelineId}/by-restriction")
    List<KbEventDTO> getKbEventsByRestriction(
            @PathParam("pipelineId") String pipelineId,
            KbEventsByRestrictionRequestDTO request
    );

    @GET
    @Path("/knowledge-base/biological-objects/{pipelineId}")
    List<KbObjectDTO> getBiologicalObjects(
            @PathParam("pipelineId") String pipelineId
    );
}
