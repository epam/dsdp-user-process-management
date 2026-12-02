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

import com.epam.digital.data.platform.bpmgateway.audit.annotation.AuditableController;
import com.epam.digital.data.platform.bpmgateway.audit.model.AuditAction;
import com.epam.digital.data.platform.bpmgateway.controller.swagger.PageableAsQueryParam;
import com.epam.digital.data.platform.bpmgateway.mapper.RestControllerMapper;
import com.epam.digital.data.platform.bpmgateway.model.request.Pageable;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.CountResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskLightweightResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskWithDataResponse;
import com.epam.digital.data.platform.bpmgateway.service.UserTaskManagementService;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ValidationErrorDto;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeAnySystemRole;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeCitizen;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeOfficer;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/user-task-management/api")
@PreAuthorizeAnySystemRole
@Tag(description = "User task management Rest API", name = "user-task-management-api")
public class UserTaskController {

  private final UserTaskManagementService userTaskManagementService;
  private final RestControllerMapper mapper;

  @GetMapping("/task")
  @Operation(summary = "Retrieve all tasks",
      description = """
          ### Endpoint purpose:
          This endpoint allows users to retrieve a list of tasks associated with a specified process instance or user. Users can optionally filter tasks by providing a process instance ID. Pagination is supported via the pageable parameter. The endpoint returns a list of UserTaskResponse objects, each representing a retrieved task.""",
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      responses = {
          @ApiResponse(
              description = "List of user tasks",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = UserTaskResponse.class),
                  examples = {
                      @ExampleObject(value = """
                          [
                              {
                                  "id": "0b52527c-62ae-11ee-be57-0a580a810416",
                                  "taskDefinitionKey": "UserTask_AddStatus",
                                  "name": "my task name",
                                  "assignee": "user",
                                  "created": "2023-10-04T12:03:34.884Z",
                                  "description": "some description",
                                  "processDefinitionName": "my process name",
                                  "processInstanceId": "fd3187f5-62ad-11ee-be57-0a580a810415",
                                  "processDefinitionId": "Process_160gicr:14:b8fa558e-62aa-11ee-be57-0a580a810416",
                                  "formKey": null,
                                  "suspended": false,
                                  "businessKey": null
                              }]""")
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
  @PageableAsQueryParam
  public List<UserTaskResponse> getTasks(@RequestParam(required = false) String processInstanceId,
      @Parameter(hidden = true) Pageable pageable, Authentication authentication) {
    var result = userTaskManagementService.getTasks(processInstanceId, pageable, authentication);
    log.info("Retrieved {} tasks for process instance: {}", result.size(), processInstanceId);
    return result;
  }

  @GetMapping("/task/lightweight")
  @Operation(summary = "Retrieve all tasks",
      description = """
          ### Endpoint purpose:
          This endpoint allows users to retrieve a lightweight list of tasks associated with a specified process instance or user. Users can optionally filter tasks by providing a root process instance ID. The endpoint returns a list of lightweight user tasks. This lightweight version of the task list provides essential task details for efficient display purposes.""",
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      responses = {
          @ApiResponse(
              description = "List of user lightweight tasks",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = UserTaskLightweightResponse.class),
                  examples = {
                      @ExampleObject(value = """
                          [
                              {
                                  "id": "0b52527c-62ae-11ee-be57-0a580a810416",
                                  "assignee": "user",
                              },
                              {
                                  "id": "0b52527c-62ae-11ee-be57-0a580a2132312",
                                  "assignee": "user",
                              }
                          ]""")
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
      })
  @PageableAsQueryParam
  public List<UserTaskLightweightResponse> getLightweightTasks(
      @RequestParam(required = false) String rootProcessInstanceId,
      @Parameter(hidden = true) Pageable pageable, Authentication authentication) {
    var result = userTaskManagementService.getLightweightTasks(rootProcessInstanceId, pageable,
        authentication);
    log.info("Retrieved {} lightweight tasks for root process instance: {}", result.size(), rootProcessInstanceId);
    return result;
  }

  @GetMapping("/task/{id}")
  @Operation(summary = "Get task by id",
      description = """
          ### Endpoint purpose:
          This endpoint allows users to retrieve detailed information about a specific task by providing its unique identifier (ID). The task details include information such as task status, assignee, due date, and other relevant data.""",
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      responses = {
          @ApiResponse(
              description = "Returns detailed task information",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = UserTaskWithDataResponse.class),
                  examples = {
                      @ExampleObject(value = """
                          {
                              "id": "97839db1-62b2-11ee-be57-0a580a810415",
                              "taskDefinitionKey": "UserTask_SignSuccessfulStatusActivity",
                              "name": "Sign data",
                              "assignee": "user",
                              "created": "2023-10-04T12:36:08.075Z",
                              "description": null,
                              "processInstanceId": "81ae5334-62b2-11ee-be57-0a580a810415",
                              "rootProcessInstanceId": "81ae5334-62b2-11ee-be57-0a580a810415",
                              "processDefinitionId": "Process_160gicr:15:4ef94837-62b0-11ee-be57-0a580a810415",
                              "processDefinitionName": "my-process",
                              "formKey": "my-user-task-form",
                              "suspended": false,
                              "formVariables": {},
                              "signatureValidationPack": [],
                              "data": {
                                  "myField": "myValue",
                                  "submit": true
                              },
                              "eSign": true,
                              "payment": false
                          }""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              responseCode = "404",
              description = "Not found",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))
          ),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      })
  public UserTaskWithDataResponse getTaskById(@PathVariable("id") String taskId,
      Authentication authentication) {
    var result = userTaskManagementService.getTaskById(taskId, authentication);
    log.info("Task retrieved: id={}, name={}, assignee={}, formKey={}", result.getId(), result.getName(), result.getAssignee(), result.getFormKey());
    return result;
  }

  @GetMapping("/task/count")
  @Operation(summary = "Retrieve count of all tasks",
      description = """
          ### Endpoint purpose:
          This endpoint allows to retrieve the total count of all available tasks for user.""",
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      responses = {
          @ApiResponse(
              description = "Returns detailed task information",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = CountResponse.class),
                  examples = {
                      @ExampleObject(value = """
                          {
                              "count": 10,
                          }""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      })
  public CountResponse countTasks(Authentication authentication) {
    var result = userTaskManagementService.countTasks(authentication);
    log.info("Tasks count: {}", result.getCount());
    return result;
  }

  @AuditableController(action = AuditAction.COMPLETE_USER_TASK)
  @PostMapping("/task/{id}/complete")
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Complete task by id",
      description = """
          ### Endpoint purpose:
           This endpoint allows users to complete a specific task by providing its unique identifier. Users must include the necessary data in the request body using a FormDataDto. Upon successful completion, information about the completed task is returned.
          ### Authorization:
           If user assigned to task does not match user retrieved from _X-Access-Token_ then _403 Forbidden_ status code returned.
          ### Form validation:
           This endpoint requires valid form, if form provided in request body does not match form structure assigned to task, then _422_ status code returned.""",
      parameters = {@Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ), @Parameter(
          in = ParameterIn.HEADER,
          name = "Accept-Language",
          description = "User preferred language",
          schema = @Schema(type = "string")
      )},
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
          content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = FormDataDto.class),
              examples = {
                  @ExampleObject(value = """
                      {
                        "data": {
                           "formFieldName1": "field value 1",
                           "formFieldName2": "field value 2"
                      }}"""
                  )
              }
          )
      ),
      responses = {
          @ApiResponse(
              description = "Task successfully completed",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = CompletedTaskResponse.class),
                  examples = {
                      @ExampleObject(value = """
                          {
                              "id": "d5a4eddf-6360-11ee-88e8-0a580a81041b",
                              "processInstanceId": "d5a40376-6360-11ee-88e8-0a580a81041b",
                              "rootProcessInstanceId": "d5a40376-6360-11ee-88e8-0a580a81041b",
                              "rootProcessInstanceEnded": false,
                              "variables": {}
                          }""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              description = "Occurred if try to complete payment task without completing the payment itself.",
              responseCode = "402",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class),
                  examples = {
                      @ExampleObject(value = """
                          {
                            "traceId": "df5f480c5cd3ba52",
                            "code": "RestException",
                            "message": "Cannot complete task fa1fdc6e-361a-4236-8d9e-a7ce126a03a5: ENGINE-03051 There was an exception while invoking the TaskListener. Message: 'Current task payment is not completed'"
                          }""")
                  })),
          @ApiResponse(
              description = "Forbidden",
              responseCode = "403",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Task hasn't found",
              responseCode = "404",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Form data is not valid",
              responseCode = "422",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Internal server error",
              responseCode = "500",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class)))
      }
  )
  public CompletedTaskResponse completeTaskById(@PathVariable("id") String taskId,
      @RequestBody FormDataDto formDataDto, @RequestHeader HttpHeaders httpHeaders) {
    var userMetadata = mapper.toUserMetadata(httpHeaders);
    var result = userTaskManagementService.completeTaskById(taskId, formDataDto, userMetadata);
    log.info("Task completed: id={}, processInstanceId={}, rootProcessInstanceEnded={}",
        result.getId(), result.getProcessInstanceId(), result.isRootProcessInstanceEnded());
    return result;
  }

  @AuditableController(action = AuditAction.SIGN_OFFICER_FORM)
  @PreAuthorizeOfficer
  @PostMapping("/officer/task/{id}/sign-form")
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Sign and complete officer task by id",
      description = """
          ### Endpoint purpose:
          This endpoint allows officer to sign form data for a specific task. Users must provide the task's unique identifier and the required form data with signature in the request body. Upon successful signing, information about the task is returned.
          ### Authorization:
          If user assigned to task does not match user retrieved from _X-Access-Token_ then _403 Forbidden_ status code returned.
          ### Form and signature validation:
          This endpoint requires valid form, if form provided in request body does not match form structure assigned to task or verification of provided signature is failed, then _422_ status code returned.""",
      parameters = {@Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ), @Parameter(
          in = ParameterIn.HEADER,
          name = "Accept-Language",
          description = "User preferred language",
          schema = @Schema(type = "string")
      )},
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
          content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = FormDataDto.class),
              examples = {
                  @ExampleObject(value = """
                      {
                        "data": {
                           "formFieldName1": "field value 1",
                           "formFieldName2": "field value 2"
                        },
                        "signature": "Key-6.dat"}"""
                  )
              }
          )
      ),
      responses = {
          @ApiResponse(
              description = "Task successfully signed and completed",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = CompletedTaskResponse.class),
                  examples = {
                      @ExampleObject(value = """
                          {
                              "id": "fed535d9-6360-11ee-88e8-0a580a81041b",
                              "processInstanceId": "d5a40376-6360-11ee-88e8-0a580a81041b",
                              "rootProcessInstanceId": "d5a40376-6360-11ee-88e8-0a580a81041b",
                              "rootProcessInstanceEnded": true,
                              "variables": {}
                          }"""
                      )
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              description = "Forbidden",
              responseCode = "403",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Task hasn't found",
              responseCode = "404",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Task hasn't verified",
              responseCode = "422",
              content = @Content(schema = @Schema(implementation = ValidationErrorDto.class))),
          @ApiResponse(
              description = "Internal server error",
              responseCode = "500",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class)))})
  public CompletedTaskResponse singOfficerForm(@PathVariable("id") String taskId,
      @RequestBody FormDataDto formDataDto, @RequestHeader HttpHeaders httpHeaders) {
    var userMetadata = mapper.toUserMetadata(httpHeaders);
    var result = userTaskManagementService.signOfficerForm(taskId, formDataDto, userMetadata);
    log.info("Officer form signed for task: id={}, processInstanceId={}, rootProcessInstanceEnded={}",
        result.getId(), result.getProcessInstanceId(), result.isRootProcessInstanceEnded());
    return result;
  }

  @AuditableController(action = AuditAction.SIGN_CITIZEN_FORM)
  @PreAuthorizeCitizen
  @PostMapping("/citizen/task/{id}/sign-form")
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Sign and complete citizen task by id",
      description = """
          ### Endpoint purpose:
          This endpoint allows citizen to sign form data for a specific task. Users must provide the task's unique identifier and the required form data with signature in the request body. Upon successful signing, information about the task is returned.
          ### Authorization:
          If user assigned to task does not match user retrieved from _X-Access-Token_ then _403 Forbidden_ status code returned.
          ### Form and signature validation:
          This endpoint requires valid form, if form provided in request body does not match form structure assigned to task or verification of provided signature is failed, then _422_ status code returned.""",
      parameters = {@Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ), @Parameter(
          in = ParameterIn.HEADER,
          name = "Accept-Language",
          description = "User preferred language",
          schema = @Schema(type = "string")
      )},
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
          content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = FormDataDto.class),
              examples = {
                  @ExampleObject(value = """
                      {
                        "data": {
                           "formFieldName1": "field value 1",
                           "formFieldName2": "field value 2"
                        },
                        "signature": "Key-6.dat"}"""
                  )
              }
          )
      ),
      responses = {
          @ApiResponse(
              description = "Task successfully signed and completed",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = CompletedTaskResponse.class),
                  examples = {
                      @ExampleObject(value = """
                          {
                              "id": "fed535d9-6360-11ee-88e8-0a580a81041b",
                              "processInstanceId": "d5a40376-6360-11ee-88e8-0a580a81041b",
                              "rootProcessInstanceId": "d5a40376-6360-11ee-88e8-0a580a81041b",
                              "rootProcessInstanceEnded": true,
                              "variables": {}
                          }"""
                      )
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              description = "Forbidden",
              responseCode = "403",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Task hasn't found",
              responseCode = "404",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Task hasn't verified",
              responseCode = "422",
              content = @Content(schema = @Schema(implementation = ValidationErrorDto.class))),
          @ApiResponse(
              description = "Internal server error",
              responseCode = "500",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class)))
      })
  public CompletedTaskResponse signCitizenForm(
      @PathVariable("id") String taskId, @RequestBody FormDataDto formDataDto,
      @RequestHeader HttpHeaders httpHeaders) {
    var userMetadata = mapper.toUserMetadata(httpHeaders);
    var result = userTaskManagementService.signCitizenForm(taskId, formDataDto, userMetadata);
    log.info("Citizen form signed for task: id={}, processInstanceId={}, rootProcessInstanceEnded={}",
        result.getId(), result.getProcessInstanceId(), result.isRootProcessInstanceEnded());
    return result;
  }

  @AuditableController(action = AuditAction.CLAIM_USER_TASK)
  @Operation(summary = "Claim task by id",
      description = """
          ### Endpoint purpose:
          This endpoint allows users to claim a task by its unique identifier. Once a task is claimed, it becomes the responsibility of the user who claimed it and is no longer available for other users to claim.""",
      parameters = @Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ),
      responses = {
          @ApiResponse(
              description = "Task successfully claimed",
              responseCode = "204"),
          @ApiResponse(
              description = "Task hasn't found or already completed",
              responseCode = "404",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Task already assigned on another person",
              responseCode = "409",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Internal server error",
              responseCode = "500",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class)))
      })
  @PostMapping("/task/{id}/claim")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void claimTaskById(@PathVariable("id") String taskId, Authentication authentication) {
    userTaskManagementService.claimTaskById(taskId, authentication);
  }

  @AuditableController(action = AuditAction.SAVE_FORM_DATA)
  @ResponseStatus(HttpStatus.OK)
  @Operation(summary = "Save form data",
      description = """
          ### Endpoint purpose:
          This endpoint allows to save form data to temporary storage without task completion.
          ### Authorization:
          If user assigned to task does not match user retrieved from _X-Access-Token_ then _403 Forbidden_ status code returned.
          ### Form validation:
          This endpoint requires valid form, if form provided in request body does not match form structure assigned to task, then _422_ status code returned.""",
      parameters = {@Parameter(
          in = ParameterIn.HEADER,
          name = "X-Access-Token",
          description = "Token used for endpoint security",
          required = true,
          schema = @Schema(type = "string")
      ), @Parameter(
          in = ParameterIn.HEADER,
          name = "Accept-Language",
          description = "User preferred language",
          schema = @Schema(type = "string")
      )},
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
          content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = FormDataDto.class),
              examples = {
                  @ExampleObject(value = """
                      {
                        "data": {
                           "formFieldName1": "field value 1",
                           "formFieldName2": "field value 2"
                      }}"""
                  )
              }
          )
      ),
      responses = {
          @ApiResponse(
              description = "Form data successfully saved",
              responseCode = "200"),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              description = "Forbidden",
              responseCode = "403",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Task hasn't found",
              responseCode = "404",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class))),
          @ApiResponse(
              description = "Form data validation error",
              responseCode = "422",
              content = @Content(schema = @Schema(implementation = ValidationErrorDto.class))),
          @ApiResponse(
              description = "Internal server error",
              responseCode = "500",
              content = @Content(schema = @Schema(implementation = SystemErrorDto.class)))
      })
  @PostMapping("/task/{id}/save")
  public void saveFormData(@PathVariable("id") String taskId, @RequestBody FormDataDto formDataDto,
      @RequestHeader HttpHeaders httpHeaders) {
    var userMetadata = mapper.toUserMetadata(httpHeaders);
    userTaskManagementService.saveFormData(taskId, formDataDto, userMetadata);
  }
}
