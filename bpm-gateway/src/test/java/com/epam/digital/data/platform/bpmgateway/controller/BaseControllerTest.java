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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import com.epam.digital.data.platform.bpmgateway.controller.config.CustomMockMvcConfigurer;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskAlreadyAssignedException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskNotExistsOrCompletedException;
import com.epam.digital.data.platform.bpmgateway.i18n.UserTaskManagementMessage;
import com.epam.digital.data.platform.bpmgateway.mapper.RestControllerMapper;
import com.epam.digital.data.platform.bpmgateway.model.request.GetProcessDefinitionsParams;
import com.epam.digital.data.platform.bpmgateway.model.request.Pageable;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse.VariableValueResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.CountResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.ProcessDefinitionResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.StartProcessInstanceResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskWithDataResponse;
import com.epam.digital.data.platform.bpmgateway.service.ProcessDefinitionService;
import com.epam.digital.data.platform.bpmgateway.service.UserTaskManagementService;
import com.epam.digital.data.platform.bpms.client.exception.InternalServerErrorException;
import com.epam.digital.data.platform.bpms.client.exception.TaskNotFoundException;
import com.epam.digital.data.platform.starter.errorhandling.BaseRestExceptionHandler;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.google.common.collect.ImmutableMap;
import io.restassured.module.mockmvc.RestAssuredMockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;

@ExtendWith(MockitoExtension.class)
public abstract class BaseControllerTest {

  @InjectMocks
  private ProcessDefinitionController processDefinitionController;

  @Mock
  private ProcessDefinitionService processDefinitionService;

  @InjectMocks
  private UserTaskController userTaskController;

  @Mock
  private UserTaskManagementService userTaskManagementService;

  @Spy
  private RestControllerMapper restControllerMapper = Mappers.getMapper(RestControllerMapper.class);

  @BeforeEach
  public void setup() {
    MDC.put(BaseRestExceptionHandler.TRACE_ID_KEY, "traceId");

    RestAssuredMockMvc.standaloneSetup(processDefinitionController, userTaskController,
        new CustomMockMvcConfigurer());

    // init process definitions controller
    initGetProcessDefinitionsResponse();
    initGetProcessDefinitionByIdResponse();
    initCountProcessDefinitionsResponse();
    initStartProcessInstanceResponse();
    initStartProcessInstanceWithFormResponse();

    mockCount();
    mockGetById();
    mockGetTasks();
    mockGetTasksByProcessInstanceId();
    mockClaimTaskById();
    mockCompleteTask();
    mockSignOfficerTask();
    mockSignCitizenTask();
  }

  private void initGetProcessDefinitionsResponse() {
    var processDefinition1 = ProcessDefinitionResponse.builder()
        .id("id1")
        .key("key1")
        .name("name1")
        .suspended(false)
        .formKey("formKey1")
        .build();
    var processDefinition2 = ProcessDefinitionResponse.builder()
        .id("id2")
        .key("key2")
        .name("name2")
        .suspended(true)
        .formKey("formKey2")
        .build();

    lenient()
        .when(processDefinitionService.getProcessDefinitions(new GetProcessDefinitionsParams()))
        .thenReturn(List.of(processDefinition1, processDefinition2));
  }

  private void initGetProcessDefinitionByIdResponse() {
    var processDefinition = ProcessDefinitionResponse.builder()
        .id("id1")
        .key("key1")
        .name("name1")
        .suspended(false)
        .formKey("formKey1")
        .build();

    lenient()
        .when(processDefinitionService.getProcessDefinitionByKey("processDefinitionKey"))
        .thenReturn(processDefinition);
  }

  private void initCountProcessDefinitionsResponse() {
    lenient()
        .when(processDefinitionService.countProcessDefinitions(new GetProcessDefinitionsParams()))
        .thenReturn(new CountResponse(2L));
  }

  private void initStartProcessInstanceResponse() {
    lenient()
        .when(processDefinitionService.startProcessInstance(eq("processDefinitionKey"), any()))
        .thenReturn(StartProcessInstanceResponse.builder().id("processInstanceId")
            .processDefinitionId("processDefinitionId").ended(true).build());
  }

  private void initStartProcessInstanceWithFormResponse() {
    var expectedResponse = StartProcessInstanceResponse.builder()
        .id("processInstanceId")
        .processDefinitionId("processDefinitionId")
        .ended(false)
        .build();
    lenient()
        .when(processDefinitionService.startProcessInstanceWithRequiredForm(eq("processDefinitionKey"),
            any(), any()))
        .thenReturn(expectedResponse);
  }

  void mockCount() {
    lenient().when(userTaskManagementService.countTasks(any())).thenReturn(new CountResponse(22L));
  }

  void mockGetById() {
    var taskById = new UserTaskWithDataResponse("testId", "taskDefinitionKey", "testTaskName",
        "testAssignee", LocalDateTime.of(LocalDate.of(2020, 12, 12), LocalTime.of(13, 3, 22)),
        "testDesc", "testProcessInstanceId", "testRootProcessInstanceId", "testProcessDefinitionId",
        "testProcess",
        "testFormKey", true, false, true,
        ImmutableMap.of("fullName", "FullName"), Set.of(), ImmutableMap.of("var1", 123123));

    lenient().when(userTaskManagementService.getTaskById("testId", (Authentication) null)).thenReturn(taskById);
  }

  void mockGetTasks() {
    var task1 = UserTaskResponse.builder()
        .id("testId")
        .taskDefinitionKey("taskDefinitionKey")
        .name("testTaskName")
        .assignee("testAssignee")
        .created(LocalDateTime.of(2020, 12, 12, 13, 3, 22))
        .description("testDesc")
        .processDefinitionName("testProcessDefinitionName")
        .processInstanceId("testProcessInstanceId")
        .processDefinitionId("testProcessDefinitionId")
        .formKey("testFormKey")
        .suspended(false)
        .businessKey("businessKey")
        .build();
    var task2 = UserTaskResponse.builder()
        .id("testId2")
        .taskDefinitionKey("taskDefinitionKey")
        .name("testTaskName2")
        .assignee("testAssignee2")
        .created(LocalDateTime.of(2020, 12, 12, 13, 3, 22))
        .description("testDesc2")
        .processDefinitionName("testProcessDefinitionName2")
        .processInstanceId("testProcessInstanceId2")
        .processDefinitionId("testProcessDefinitionId2")
        .formKey("testFormKey2")
        .suspended(true)
        .businessKey(null)
        .build();

    lenient().when(
            userTaskManagementService.getTasks(eq(null), eq(Pageable.builder().build()), any()))
        .thenReturn(List.of(task1, task2));
  }

  void mockGetTasksByProcessInstanceId() {
    var task = UserTaskResponse.builder()
        .id("testId")
        .taskDefinitionKey("taskDefinitionKey")
        .name("testTaskName")
        .assignee("testAssignee")
        .created(LocalDateTime.of(2020, 12, 12, 13, 3, 22))
        .description("testDesc")
        .processDefinitionName("testProcessDefinitionName")
        .processInstanceId("testProcessInstanceId")
        .processDefinitionId("testProcessDefinitionId")
        .formKey("testFormKey")
        .suspended(false)
        .build();
    lenient().when(
            userTaskManagementService.getTasks(eq("testProcessInstanceId"),
                eq(Pageable.builder().build()), any()))
        .thenReturn(List.of(task));
  }

  void mockClaimTaskById() {
    lenient().doThrow(
            new UserTaskNotExistsOrCompletedException(
                new TaskNotFoundException(
                    SystemErrorDto.builder()
                        .traceId("traceId")
                        .code("NOT_FOUND")
                        .message("404 message")
                        .messageKey(
                            UserTaskManagementMessage.USER_TASK_NOT_EXISTS_OR_COMPLETED.getMessageKey())
                        .build())))
        .when(userTaskManagementService)
        .claimTaskById(eq("testId404"), any());

    lenient().doThrow(new UserTaskAlreadyAssignedException("userTask", "409 message"))
        .when(userTaskManagementService)
        .claimTaskById(eq("testId409"), any());

    lenient().doThrow(
            new InternalServerErrorException(
                SystemErrorDto.builder()
                    .traceId("traceId")
                    .code("RUNTIME_ERROR")
                    .message("500 message")
                    .messageKey("500 messageKey")
                    .build()))
        .when(userTaskManagementService)
        .claimTaskById(eq("testId500"), any());
  }

  void mockCompleteTask() {
    var formData = FormDataDto.builder()
        .data(new LinkedHashMap<>(Map.of("testVar", "testValue")))
        .build();

    lenient()
        .when(userTaskManagementService.completeTaskById(eq("taskIdToComplete"),
            eq(formData), any()))
        .thenReturn(CompletedTaskResponse.builder()
            .id("taskIdToComplete")
            .processInstanceId("process-instance")
            .rootProcessInstanceId("root-process-instance")
            .rootProcessInstanceEnded(true)
            .variables(Map.of("responseVar",
                VariableValueResponse.builder().value("responseValue").build()))
            .build());
  }

  void mockSignOfficerTask() {
    var formData = FormDataDto.builder()
        .data(new LinkedHashMap<>(Map.of("testVar", "testValue")))
        .signature("eSign")
        .build();

    lenient()
        .when(userTaskManagementService.signOfficerForm(eq("taskIdToSignByOfficer"),
            eq(formData), any()))
        .thenReturn(CompletedTaskResponse.builder()
            .id("taskIdToSignByOfficer")
            .processInstanceId("process-instance")
            .rootProcessInstanceId("root-process-instance")
            .rootProcessInstanceEnded(true)
            .variables(Map.of("responseVar",
                VariableValueResponse.builder().value("responseValue").build()))
            .build());
  }

  void mockSignCitizenTask() {
    var formData = FormDataDto.builder()
        .data(new LinkedHashMap<>(Map.of("testVar", "testValue")))
        .signature("eSign")
        .build();

    lenient()
        .when(userTaskManagementService.signCitizenForm(eq("taskIdToSignByCitizen"),
            eq(formData), any()))
        .thenReturn(CompletedTaskResponse.builder()
            .id("taskIdToSignByCitizen")
            .processInstanceId("process-instance")
            .rootProcessInstanceId("root-process-instance")
            .rootProcessInstanceEnded(true)
            .variables(Map.of("responseVar",
                VariableValueResponse.builder().value("responseValue").build()))
            .build());
  }
}
