/*
 * Copyright 2025-2026 EPAM Systems.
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

import com.epam.digital.data.platform.bpmgateway.controller.swagger.OpenApiConfig;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.mapper.DigitalServiceMapper;
import com.epam.digital.data.platform.bpmgateway.model.ApplicationResponse;
import com.epam.digital.data.platform.bpmgateway.model.StepResponse;
import com.epam.digital.data.platform.bpmgateway.service.ApplicationStepService;
import com.epam.digital.data.platform.bpmgateway.service.ProcessDefinitionService;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeAnySystemRole;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
@PreAuthorizeAnySystemRole
@RequestMapping("/user-process-management/api/v1alpha")
@Tag(description = "Digital service management Rest API", name = "Digital Service")
@Slf4j
public class DigitalServiceController {

  private final ApplicationStepService applicationStepService;
  private final ProcessDefinitionService processDefinitionService;
  private final HistoryProcessService historyProcessService;
  private final JwtSecurityContextUtils jwtSecurityContextUtils;
  private final DigitalServiceMapper mapper;

  @PostMapping("/services/{id}/applications")
  @Operation(
      security = @SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME),
      summary = "Create application for digital service",
      description = "### Endpoint purpose:\n" +
          "This endpoint allows to create application for digital service by service id.",
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
          content = @Content(
              schema = @Schema(implementation = FormDataDto.class),
              examples = {
                  @ExampleObject(value = """
                      {
                        "data": {
                          "licenseType": "B",
                          "age": 34
                        }
                      }""")
              }
          )
      ),
      responses = {
          @ApiResponse(
              description = "Application successfully created",
              responseCode = "201",
              content = @Content(schema = @Schema(implementation = ApplicationResponse.class),
                  mediaType = MediaType.APPLICATION_JSON_VALUE,
                  examples = {
                      @ExampleObject(value = """
                          {
                            "application": {
                              "id": "d81fd894-6842-11ee-b71c-0a580a811836",
                              "status": "completed",
                              "steps": [
                                {
                                  "id": "d81fd894-6842-11ee-b71c-0a580a811837",
                                  "type": "form_submission"
                                },
                                {
                                  "id": "d81fd894-6842-11ee-b71c-0a580a811838",
                                  "type": "asan_imza"
                                }
                              ]
                            }
                          }""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  @ResponseStatus(HttpStatus.CREATED)
  public ApplicationResponse createApplicationForService(
      @PathVariable String id,
      @RequestBody FormDataDto formDataDto,
      @RequestHeader HttpHeaders httpHeaders,
      @Parameter(hidden = true)
      @RequestParam(required = false, defaultValue = "false") boolean skipPolling) {
    var userMetadata = mapper.toUserMetadata(httpHeaders);
    var application = processDefinitionService.startProcessInstanceWithForm(id, formDataDto, userMetadata);
    var steps = application.isEnded() || skipPolling
        ? applicationStepService.getSteps(application.getId())
        : applicationStepService.pollForPendingSteps(application.getId(), null);

    var result = mapper.toApplicationResponse(application, steps.values());
    log.info("Application created: id={}, steps={}", result.application().id(), result.application().steps().size());
    return result;
  }

  @GetMapping("/applications/{applicationId}")
  @Operation(
      security = @SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME),
      summary = "Get application",
      description = """
          ### Endpoint purpose:
          This endpoint allows to get started application info by id.
          
          By default, if the application is not yet completed, the endpoint polls until a pending step becomes \
          available or the polling window expires (configured via `complete-step-max-delay`, defaults to 10 s). \
          Pass `skipPolling=true` to skip polling and return the current steps snapshot immediately.""",
      parameters = {
          @Parameter(
              name = "skipPolling",
              description = "When `true`, the endpoint returns the current steps snapshot immediately "
                  + "without waiting for a pending step to appear. Defaults to `false`.",
              example = "false"
          )
      },
      responses = {
          @ApiResponse(
              description = "Application successfully get",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = ApplicationResponse.class),
                  mediaType = MediaType.APPLICATION_JSON_VALUE,
                  examples = {
                      @ExampleObject(value = """
                          {
                            "application": {
                              "id": "d81fd894-6842-11ee-b71c-0a580a811836",
                              "status": "completed",
                              "steps": [
                                {
                                  "id": "d81fd894-6842-11ee-b71c-0a580a811838",
                                  "type": "asan_imza"
                                }
                              ]
                            }
                          }""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "404",
              description = "Not Found - application or step not found",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  public ApplicationResponse getApplication(
      @PathVariable String applicationId,
      @Parameter(hidden = true)
      @RequestParam(required = false, defaultValue = "false") boolean skipPolling) {
    var userId = jwtSecurityContextUtils.getUserName()
      .orElseThrow(() -> new JwtParsingException("Keycloak user id not found in JWT"));

    var application = historyProcessService.getProcessByIdAndStartUserId(applicationId, userId);
    var status = mapper.toApplicationStatus(application);

    var steps = ApplicationResponse.Application.Status.COMPLETED.equals(status) || skipPolling
        ? applicationStepService.getSteps(applicationId)
        : applicationStepService.pollForPendingSteps(applicationId, null);

    var result = mapper.toApplicationResponse(application, steps.values());
    log.info("Application retrieved: id={}, status={}, steps={}",
      applicationId,
        result.application().status(), result.application().steps().size());
    return result;
  }

  @PostMapping("/applications/{applicationId}/steps/{stepId}/submit")
  @Operation(
      security = @SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME),
      summary = "Submit step for digital service",
      description = "### Endpoint purpose:\n" +
          "This endpoint allows to submit application step for digital service by id.",
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
          content = @Content(
              schema = @Schema(implementation = FormDataDto.class),
              examples = {
                  @ExampleObject(value = """
                      {
                        "data": {
                          "licenseType": "B",
                          "age": 34
                        }
                      }""")
              }
          )
      ),
      responses = {
          @ApiResponse(
              description = "Step successfully submitted and application status updated",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = ApplicationResponse.class),
                  mediaType = MediaType.APPLICATION_JSON_VALUE,
                  examples = {
                      @ExampleObject(value = """
                          {
                            "application": {
                              "id": "d81fd894-6842-11ee-b71c-0a580a811836",
                              "status": "completed",
                              "steps": [
                                {
                                  "id": "d81fd894-6842-11ee-b71c-0a580a811838",
                                  "type": "asan_imza"
                                }
                              ]
                            }
                          }""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  public ApplicationResponse submitStepForService(
      @PathVariable String applicationId,
      @PathVariable String stepId,
      @RequestBody FormDataDto formDataDto,
      @RequestHeader HttpHeaders httpHeaders,
      Authentication authentication,
      @Parameter(hidden = true)
      @RequestParam(required = false, defaultValue = "false") boolean skipPolling) {
    var userMetadata = mapper.toUserMetadata(authentication, httpHeaders.getAcceptLanguageAsLocales());
    var userId = jwtSecurityContextUtils.getUserName()
      .orElseThrow(() -> new JwtParsingException("Keycloak user id not found in JWT"));
    historyProcessService.verifyProcessOwnership(applicationId, userId);

    var completedStep = applicationStepService.submitStep(applicationId, stepId, formDataDto, userMetadata);

    var steps = completedStep.isEnded() || skipPolling
        ? applicationStepService.getSteps(applicationId)
        : applicationStepService.pollForPendingSteps(applicationId, completedStep);

    var result = mapper.toApplicationResponse(completedStep, steps.values());
    log.info("Step submitted: stepId={}, applicationStatus={}, pendingSteps={}", stepId, result.application().status(),
        result.application().steps().size());
    return result;
  }

  @GetMapping("/applications/{applicationId}/steps/{stepId}")
  @Operation(
      security = @SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME),
      summary = "Get step info from digital service",
      description = "### Endpoint purpose:\n" +
          "This endpoint allows to get application step info for digital service by id.",
      responses = {
          @ApiResponse(
              description = "Step information successfully retrieved",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = StepResponse.class),
                  mediaType = MediaType.APPLICATION_JSON_VALUE,
                  examples = {
                      @ExampleObject(value = """
                          {
                            "id": "d81fd894-6842-11ee-b71c-0a580a811836",
                            "status": "completed",
                            "type": "form-submission",
                            "form": {
                              "key": "my-user-task-form",
                              "evalContext": {},
                              "data": {
                                "myField": "myValue",
                                "submit": true
                              }
                            }
                          }""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "404",
              description = "Not Found - application or step not found",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  public StepResponse getStepInfo(
      @PathVariable String applicationId,
      @PathVariable String stepId,
      Authentication authentication) {
    var userMetadata = mapper.toUserMetadata(authentication, null);
    var userId = jwtSecurityContextUtils.getUserName()
      .orElseThrow(() -> new JwtParsingException("Keycloak user id not found in JWT"));
    historyProcessService.verifyProcessOwnership(applicationId, userId);

    var step =applicationStepService.getStepById(applicationId, stepId, userMetadata);
    var result = mapper.toStepResponse(step);
    log.info("Step info retrieved: stepId={}, type={}, status={}", stepId, result.type(), result.status());
    return result;
  }
}
