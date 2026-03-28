/*
 * Copyright 2024 EPAM Systems.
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

import com.epam.digital.data.platform.bpmgateway.bphistory.annotation.HttpSecurityContext;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.CountResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.DetailedErrorResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.RuntimeProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.bphistory.util.RequestParamHelper;
import com.epam.digital.data.platform.model.core.dto.SecurityContext;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeAnySystemRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(description = "Business processes history management at runtime Rest API", name = "process-history-service-runtime-api")
@RestController
@RequestMapping("/api/runtime/process-instances")
@PreAuthorizeAnySystemRole
@RequiredArgsConstructor
public class ProcessRuntimeController {

  private final HistoryProcessService service;
  private final HistoryProcessMapper mapper;

  private final RequestParamHelper requestParamHelper;
  private final JwtInfoProvider jwtInfoProvider;

  @Operation(
      summary = "Get a list of historical data of processes in an unfinished state",
      description = """
          ### Endpoint assignment:
          This endpoint is used to retrieve a list of historical data of processes that are in an incomplete state based on specified filtering criteria, including offset, constraint, and sorting parameters. Incomplete processes are defined as processes that are currently running and have not yet been completed.""",
      parameters = {
          @Parameter(
              name = "X-Access-Token",
              description = "User access token",
              in = ParameterIn.HEADER,
              schema = @Schema(type = "string")
          ),
          @Parameter(
              name = "offset",
              description = "Record offset",
              in = ParameterIn.QUERY,
              required = true,
              schema = @Schema(type = "integer", defaultValue = "0")
          ),
          @Parameter(
              name = "limit",
              description = "Maximum number of records to return",
              in = ParameterIn.QUERY,
              required = true,
              schema = @Schema(type = "integer", defaultValue = "10")
          ),
          @Parameter(
              name = "sort",
              description = "Field and order for sorting the records. Example: asc(<field>) / desc(<field>)",
              in = ParameterIn.QUERY,
              required = true,
              schema = @Schema(type = "string", defaultValue = "desc(endTime)")
          )
      },
      responses = {
          @ApiResponse(
              responseCode = "200",
              description = "OK. List of historical process data successfully retrieved.",
              content = @Content(
                  mediaType = MediaType.APPLICATION_JSON_VALUE,
                  array = @ArraySchema(schema = @Schema(implementation = RuntimeProcessResponse.class)),
                  examples = @ExampleObject(
                      value = """
                          [
                              {
                                "processInstanceId":  "1234",
                                "superProcessInstanceId": "5678",
                                "processDefinitionId": "91011",
                                "processDefinitionKey": "myProcess",
                                "processDefinitionName": "My Process",
                                "businessKey": "1234-5678",
                                "startTime": "2021-01-01T00:00:00Z",
                                "startUserId": "john.doe",
                                "status": {
                                  "code": "InProgress",
                                  "title": "In Progress"
                                }
                              }
                          ]"""
                  )
              )
          ),
          @ApiResponse(
              responseCode = "400",
              description = "Bad Request. Invalid excerpt type or incorrect request parameters.",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized. Missing or invalid access token or digital signature.",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal Server Error. Server error while processing the request.",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                  schema = @Schema(implementation = DetailedErrorResponse.class))
          ),
      }
  )
  @GetMapping
  public ResponseEntity<List<RuntimeProcessResponse>> getProcesses(
      @RequestParam(defaultValue = "10") int limit,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "desc(endTime)") String sort,
      @HttpSecurityContext SecurityContext securityContext) {
    var jwtClaims = jwtInfoProvider.getUserClaims(securityContext.getAccessToken());
    var page = requestParamHelper.getPageRequestSortedByStatusAndStartTime(limit, offset, sort);

    var foundProcesses = service.getUncompletedHistoryProcesses(
        jwtClaims.getPreferredUsername(), page);
    var responseBody = mapper.toRuntimeModelList(foundProcesses,
        jwtInfoProvider.getUserSystemRole(jwtClaims));

    return ResponseEntity.ok(responseBody);
  }

  @Operation(
      summary = "Get the count of unfinished process instances",
      description = "Returns a count of unfinished process instances based on specified filtering criteria. Unfinished processes refer to those processes that are currently executing and have not yet completed.",
      parameters = @Parameter(
          name = "X-Access-Token",
          description = "User access token",
          in = ParameterIn.HEADER,
          schema = @Schema(type = "string")
      ),
      responses = {
          @ApiResponse(
              responseCode = "200",
              description = "OK. Count of unfinished process instances successfully retrieved.",
              content = @Content(
                  mediaType = MediaType.APPLICATION_JSON_VALUE,
                  schema = @Schema(type = "integer"),
                  examples = @ExampleObject(
                      value = """
                          {
                              "count": 10
                          }"""
                  )
              )
          ),
          @ApiResponse(
              responseCode = "400",
              description = "Bad Request. Invalid request parameters.",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized. Missing or invalid access token or digital signature.",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal Server Error. Server error while processing the request.",
              content = @Content(
                  mediaType = MediaType.APPLICATION_JSON_VALUE,
                  schema = @Schema(implementation = DetailedErrorResponse.class)
              )
          )
      }
  )
  @GetMapping("/count")
  public ResponseEntity<CountResponse> count(@HttpSecurityContext SecurityContext securityContext) {
    var jwtClaims = jwtInfoProvider.getUserClaims(securityContext.getAccessToken());

    var count = service.countUncompletedHistoryProcesses(jwtClaims.getPreferredUsername());

    return ResponseEntity.ok(CountResponse.builder().count(count).build());
  }
}
