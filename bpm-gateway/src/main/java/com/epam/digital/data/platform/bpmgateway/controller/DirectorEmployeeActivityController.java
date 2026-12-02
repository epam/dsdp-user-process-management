/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.bpmgateway.controller;

import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.HistoryProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.RuntimeProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.util.RequestParamHelper;
import com.epam.digital.data.platform.bpmgateway.controller.swagger.OpenApiConfig;
import com.epam.digital.data.platform.bpmgateway.service.DirectorEmployeeActivityService;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeAnySystemRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller that allows a director (legalRepresentative=true) to view
 * the process execution history of a delegated employee.
 *
 * <p>Authorization flow per request:
 * <ol>
 *   <li>Validate {@code legalRepresentative=true} in JWT; reject with 403 otherwise.</li>
 *   <li>Fetch the delegation record from bp-settings-service by delegation UUID.</li>
 *   <li>Resolve the employee's Keycloak username from {@code employeePin} and the director's JWT claims.</li>
 *   <li>Return a paginated list of all process activity entries for that employee.</li>
 * </ol>
 */
@SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME)
@Slf4j
@RequiredArgsConstructor
@RestController
@PreAuthorizeAnySystemRole
@RequestMapping("/user-process-management/api/delegations")
@Tag(description = "Director employee activity log Rest API", name = "director-employee-activity-api")
public class DirectorEmployeeActivityController {

  private final RequestParamHelper requestParamHelper;
  private final DirectorEmployeeActivityService directorEmployeeActivityService;

  @Operation(
      summary = "Get completed process instances for a delegated employee",
      description = """
          Returns a paginated list of completed (historical) process instances \
          started by the delegated employee, filtered to the employee's delegated service IDs. \
          Only accessible to users with legalRepresentative=true.""",
      parameters = {
          @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
              description = "Director's access token (JWT)", required = true,
              schema = @Schema(type = "string")),
          @Parameter(in = ParameterIn.PATH, name = "id",
              description = "Delegation UUID", required = true,
              schema = @Schema(type = "string", format = "uuid")),
          @Parameter(in = ParameterIn.QUERY, name = "limit",
              description = "Maximum number of records to return",
              schema = @Schema(type = "integer", defaultValue = "10")),
          @Parameter(in = ParameterIn.QUERY, name = "offset",
              description = "Number of records to skip",
              schema = @Schema(type = "integer", defaultValue = "0")),
          @Parameter(in = ParameterIn.QUERY, name = "sort",
              description = "Sort expression, e.g. desc(endTime)",
              schema = @Schema(type = "string", defaultValue = "desc(endTime)"))
      }
  )
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Paginated list of completed process instances",
          content = @Content(schema = @Schema(implementation = HistoryProcessResponse.class))),
      @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
          content = @Content),
      @ApiResponse(responseCode = "404", description = "Delegation not found",
          content = @Content),
      @ApiResponse(responseCode = "500", description = "Internal server error",
          content = @Content)
  })
  @GetMapping("/{id}/history-instances")
  public ResponseEntity<List<HistoryProcessResponse>> getEmployeeHistoryInstances(
      @PathVariable UUID id,
      @RequestParam(defaultValue = "10") int limit,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "desc(endTime)") String sort) {

    var page = requestParamHelper.getPageRequestSortedByStatusAndStartTime(limit, offset, sort);

    var response = directorEmployeeActivityService.getEmployeeHistoryInstances(id, page);

    return ResponseEntity.ok(response);
  }

  @Operation(
      summary = "Get active process instances for a delegated employee",
      description = """
          Returns a paginated list of active (runtime) process instances \
          started by the delegated employee. \
          Only accessible to users with legalRepresentative=true.""",
      parameters = {
          @Parameter(in = ParameterIn.HEADER, name = "X-Access-Token",
              description = "Director's access token (JWT)", required = true,
              schema = @Schema(type = "string")),
          @Parameter(in = ParameterIn.PATH, name = "id",
              description = "Delegation UUID", required = true,
              schema = @Schema(type = "string", format = "uuid")),
          @Parameter(in = ParameterIn.QUERY, name = "limit",
              description = "Maximum number of records to return",
              schema = @Schema(type = "integer", defaultValue = "10")),
          @Parameter(in = ParameterIn.QUERY, name = "offset",
              description = "Number of records to skip",
              schema = @Schema(type = "integer", defaultValue = "0")),
          @Parameter(in = ParameterIn.QUERY, name = "sort",
              description = "Sort expression, e.g. desc(startTime)",
              schema = @Schema(type = "string", defaultValue = "desc(startTime)"))
      }
  )
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Paginated list of active process instances",
          content = @Content(schema = @Schema(implementation = RuntimeProcessResponse.class))),
      @ApiResponse(responseCode = "403", description = "Caller does not have legalRepresentative role",
          content = @Content),
      @ApiResponse(responseCode = "404", description = "Delegation not found",
          content = @Content),
      @ApiResponse(responseCode = "500", description = "Internal server error",
          content = @Content)
  })
  @GetMapping("/{id}/runtime-instances")
  public ResponseEntity<List<RuntimeProcessResponse>> getEmployeeRuntimeInstances(
      @PathVariable UUID id,
      @RequestParam(defaultValue = "10") int limit,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "desc(endTime)") String sort) {

    var page = requestParamHelper.getPageRequestSortedByStatusAndStartTime(limit, offset, sort);

    var response = directorEmployeeActivityService.getEmployeeRuntimeInstances(id, page);

    return ResponseEntity.ok(response);
  }
}
