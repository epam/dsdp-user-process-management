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

import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.controller.swagger.OpenApiConfig;
import com.epam.digital.data.platform.bpmgateway.exception.ApplicationNotFoundException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskNotExistsException;
import com.epam.digital.data.platform.bpmgateway.mapper.DigitalServiceMapper;
import com.epam.digital.data.platform.bpmgateway.model.ApplicationResponse;
import com.epam.digital.data.platform.bpmgateway.remote.SignatureFileValidationRemoteService;
import com.epam.digital.data.platform.bpmgateway.model.StepResponse;
import com.epam.digital.data.platform.bpmgateway.service.ProcessDefinitionService;
import com.epam.digital.data.platform.bpmgateway.service.UserTaskManagementService;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeAnySystemRole;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.epam.digital.data.platform.storage.form.model.ApplicationStepInfo;
import com.epam.digital.data.platform.storage.form.service.ApplicationContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@RequiredArgsConstructor
@RestController
@PreAuthorizeAnySystemRole
@RequestMapping("/user-process-management/api/v1alpha")
@Tag(description = "Digital service management Rest API", name = "Digital Service")
@Slf4j
public class DigitalServiceController {

  private final ProcessDefinitionService processDefinitionService;
  private final HistoryProcessService historyProcessService;
  private final UserTaskManagementService userTaskManagementService;
  private final DigitalServiceMapper mapper;
  private final ApplicationContextService applicationContextService;
  private final SignatureFileValidationRemoteService signatureFileValidationRemoteService;

  @Value("${complete-step-wait-time:0}")
  private final Long waitTime;

  private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(100);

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
      @RequestHeader HttpHeaders httpHeaders) {
    log.info("Creating application for service: {}", id);

    var userMetadata = mapper.toUserMetadata(httpHeaders);
    var application = processDefinitionService.startProcessInstanceWithForm(id, formDataDto, userMetadata);
    delay();
    var steps = getSteps(application.getId());

    var result = mapper.toApplicationResponse(application, steps.values());
    log.info("Successfully created application for service: {} with {} steps",
        id, result.application().steps().size());
    return result;
  }

  @GetMapping("/applications/{applicationId}")
  @Operation(
      security = @SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME),
      summary = "Get application",
      description = "### Endpoint purpose:\n" +
          "This endpoint allows to get started application info by id.",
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
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  public ApplicationResponse getApplication(@PathVariable String applicationId) {
    log.info("Get application info: {}", applicationId);

    var application = historyProcessService.getHistoryProcessById(applicationId);
    if (application == null) {
      throw new ApplicationNotFoundException(applicationId);
    }
    var steps = getSteps(applicationId);

    var result = mapper.toApplicationResponse(application, steps.values());
    log.info("Successfully get application: {} with {} remaining steps",
        applicationId, result.application().steps().size());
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
      Authentication authentication) {
    log.info("Submitting step {} in application {}", stepId, applicationId);

    validateSignatureFile(applicationId, stepId, formDataDto, authentication);

    var userMetadata = mapper.toUserMetadata(httpHeaders);
    userTaskManagementService.completeTaskById(stepId, formDataDto, userMetadata);

    delay();

    var application = historyProcessService.getHistoryProcessById(applicationId);
    var steps = getSteps(applicationId);

    var result = mapper.toApplicationResponse(application, steps.values());
    log.info("Successfully submitted step: {} with {} remaining steps",
        stepId, result.application().steps().size());
    return result;
  }

  private void delay() {
    var future = scheduler.schedule(() -> {
    }, waitTime, TimeUnit.MILLISECONDS);
    try {
      future.get();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (ExecutionException e) {
      log.error("Error while application", e);
    }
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

    log.info("Getting step info {} in application {}", stepId, applicationId);

    Optional<ApplicationStepInfo> step = applicationContextService.steps().get(applicationId, stepId);
    var result = step
        .map(mapper::toStepResponse)
        .orElseGet(() -> getStepFromUserTask(applicationId, stepId, authentication));

    log.info("Successfully retrieved step info: {}", stepId);
    return result;
  }

  private Map<String, Object> getSteps(String applicationId) {
    return applicationContextService.steps().getAll(applicationId);
  }

  private StepResponse getStepFromUserTask(String applicationId, String stepId, Authentication authentication) {
    var task = userTaskManagementService.getTaskById(stepId, authentication);

    if (task == null || task.getTaskDefinitionKey() == null) {
      throw new UserTaskNotExistsException(stepId, "Step not found");
    }

    String taskDefinitionKey = task.getTaskDefinitionKey();

    return applicationContextService.steps()
        .get(applicationId, taskDefinitionKey)
        .map(step -> mapper.toStepResponse((ApplicationStepInfo) step))
        .orElseThrow(() -> new UserTaskNotExistsException(taskDefinitionKey, "Step not found"));
  }

  private void validateSignatureFile(String applicationId, String stepId, FormDataDto formDataDto,
                                     Authentication authentication) {
    if (formDataDto.getData() != null && StringUtils.isNotBlank(
        (String) formDataDto.getData().get("_action_code"))) {
      return;
    }
    if (!isSignatureUploadStep(applicationId, stepId, authentication)) {
      return;
    }

    if (log.isDebugEnabled()) {
      log.debug("Step is signature_upload type, validating signature file");
    }

    var signatureFileId = extractSignatureFileId(formDataDto);
    signatureFileValidationRemoteService.validateSignatureFile(signatureFileId);
  }

  private boolean isSignatureUploadStep(String applicationId, String stepId,
                                        Authentication authentication) {
    Optional<ApplicationStepInfo> step =
        applicationContextService.steps().get(applicationId, stepId);
    if (step.isPresent()) {
      return ApplicationStepInfo.StepType.SIGNATURE_UPLOAD.equals(step.get().type());
    }

    var task = userTaskManagementService.getTaskById(stepId, authentication);
    return task.isESign();
  }

  private String extractSignatureFileId(FormDataDto formDataDto) {
    var data = formDataDto.getData();
    if (data == null || !data.containsKey("signatureFile")) {
      log.error("Missing signatureFile in form data");
      throw new IllegalArgumentException("Missing signatureFile in form data");
    }

    var signatureFile = data.get("signatureFile");
    if (!(signatureFile instanceof List)) {
      log.error("signatureFile must be a list");
      throw new IllegalArgumentException("signatureFile must be a list");
    }

    var signatureFiles = (List<Map<String, Object>>) signatureFile;
    if (signatureFiles.isEmpty()) {
      log.error("signatureFile list is empty");
      throw new IllegalArgumentException("signatureFile list is empty");
    }

    var firstFile = signatureFiles.get(0);
    if (!firstFile.containsKey("id")) {
      log.error("Missing id in signatureFile");
      throw new IllegalArgumentException("Missing id in signatureFile");
    }

    return (String) firstFile.get("id");
  }
}
