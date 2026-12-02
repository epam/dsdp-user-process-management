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

package com.epam.digital.data.platform.bpmgateway.service;


import com.epam.digital.data.platform.bpmgateway.exception.UserTaskAlreadyAssignedException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskAuthorizationException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskNotExistsException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskNotExistsOrCompletedException;
import com.epam.digital.data.platform.bpmgateway.model.UserMetadata;
import com.epam.digital.data.platform.bpmgateway.model.request.Pageable;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.CountResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskWithDataResponse;
import com.epam.digital.data.platform.bpmgateway.remote.DigitalSignatureRemoteService;
import com.epam.digital.data.platform.bpmgateway.remote.UserTaskRemoteService;
import com.epam.digital.data.platform.bpmgateway.util.UserLanguageUtil;
import com.epam.digital.data.platform.bpms.client.exception.TaskNotFoundException;
import com.epam.digital.data.platform.dso.api.dto.Subject;
import com.epam.digital.data.platform.integration.formprovider.dto.FormDataValidationDto;
import com.epam.digital.data.platform.starter.errorhandling.exception.ValidationException;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import com.epam.digital.data.platform.starter.validation.dto.FormValidationResponseDto;
import com.epam.digital.data.platform.starter.validation.service.FormValidationService;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.epam.digital.data.platform.storage.form.exception.FormDataRepositoryCommunicationException;
import com.epam.digital.data.platform.model.ApplicationStepInfo;
import com.epam.digital.data.platform.storage.context.service.ApplicationContextService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserTaskManagementServiceTest {

  @InjectMocks
  UserTaskManagementService service;
  @Mock
  UserTaskRemoteService remoteService;
  @Mock
  DigitalSignatureRemoteService digitalSignatureRemoteService;
  @Mock
  ApplicationContextService applicationContextService;
  @Mock
  ApplicationContextService.Service stepsService;
  @Mock
  FormValidationService formValidationService;
  @Mock
  UserLanguageUtil userLanguageUtil;
  @Mock
  TokenParser tokenParser;

  @Captor
  ArgumentCaptor<ApplicationStepInfo> argumentCaptor;

  @Test
  void testGetTasks() {
    var processInstanceId = "123";
    var page = Pageable.builder().build();
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var expectedList = List.of();
    doReturn(expectedList).when(remoteService).getUserTasks(processInstanceId, "user", page);

    var tasks = service.getTasks(processInstanceId, page, authentication);

    assertThat(tasks).isSameAs(expectedList);
  }

  @Test
  void getLightweightTasks() {
    var rootProcessInstanceId = "456";
    var page = Pageable.builder().build();
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var expectedList = List.of();
    doReturn(expectedList).when(remoteService)
        .getLightweightUserTasks(rootProcessInstanceId, "user", page);

    var tasks = service.getLightweightTasks(rootProcessInstanceId, page, authentication);

    assertThat(tasks).isSameAs(expectedList);
  }

  @Test
  void countTasks() {
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var expectedCount = new CountResponse(10);
    doReturn(expectedCount).when(remoteService).countUserTasks("user");

    var count = service.countTasks(authentication);

    assertThat(count).isSameAs(expectedCount);
  }

  @Test
  void claimTaskById() {
    var taskId = "789";
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var task = new UserTaskWithDataResponse();
    task.setAssignee("user");
    doReturn(task).when(remoteService).getUserTaskById(taskId);

    service.claimTaskById(taskId, authentication);
    verify(remoteService).assignUserTask(taskId, authentication.getName());
  }

  @Test
  void claimTaskById_nullAssignee() {
    var taskId = "789";
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var task = new UserTaskWithDataResponse();
    doReturn(task).when(remoteService).getUserTaskById(taskId);

    service.claimTaskById(taskId, authentication);
    verify(remoteService).assignUserTask(taskId, authentication.getName());
  }

  @Test
  void claimTaskById_userNotEquals() {
    var taskId = "789";
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var task = new UserTaskWithDataResponse();
    task.setAssignee("differentUser");
    doReturn(task).when(remoteService).getUserTaskById(taskId);

    assertThatThrownBy(() -> service.claimTaskById(taskId, authentication))
        .isInstanceOf(UserTaskAlreadyAssignedException.class)
        .hasMessage("Task already assigned");
    verify(remoteService, never()).assignUserTask(anyString(), anyString());
  }

  @Test
  void claimTaskById_taskNotExists() {
    var taskId = "789";
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    doThrow(TaskNotFoundException.class).when(remoteService).getUserTaskById(taskId);

    assertThatThrownBy(() -> service.claimTaskById(taskId, authentication))
        .isInstanceOf(UserTaskNotExistsOrCompletedException.class)
        .hasCauseInstanceOf(TaskNotFoundException.class);
    verify(remoteService, never()).assignUserTask(anyString(), anyString());
  }

  @Test
  void getTaskById() {
    var taskId = "123";
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var expectedTask = new UserTaskWithDataResponse();
    expectedTask.setAssignee("user");
    doReturn(expectedTask).when(remoteService).getUserTaskById(taskId);
    doReturn(stepsService).when(applicationContextService).steps();

    var task = service.getTaskById(taskId, authentication);

    assertThat(task).isSameAs(expectedTask)
        .hasFieldOrPropertyWithValue("data", Map.of());
  }

  @Test
  void getTaskById_formDataException() {
    var taskId = "123";
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var expectedTask = new UserTaskWithDataResponse();
    expectedTask.setAssignee("user");
    expectedTask.setTaskDefinitionKey("task");
    expectedTask.setProcessInstanceId("process");
    doReturn(stepsService).when(applicationContextService).steps();
    doReturn(expectedTask).when(remoteService).getUserTaskById(taskId);

    doThrow(FormDataRepositoryCommunicationException.class).when(stepsService)
        .get("process", "task");

    var task = service.getTaskById(taskId, authentication);

    assertThat(task).isSameAs(expectedTask)
        .hasFieldOrPropertyWithValue("data", Map.of());
  }

  @Test
  void getTaskById_differentUser() {
    var taskId = "123";
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    var expectedTask = new UserTaskWithDataResponse();
    expectedTask.setId(taskId);
    expectedTask.setAssignee("differentUser");
    doReturn(expectedTask).when(remoteService).getUserTaskById(taskId);

    assertThatThrownBy(() -> service.getTaskById(taskId, authentication))
        .isInstanceOf(UserTaskAuthorizationException.class)
        .hasMessage(
            "The user with username user does not have permission on resource Task with id 123");
  }

  @Test
  void getTaskById_notFound() {
    var taskId = "123";
    var authentication = new UsernamePasswordAuthenticationToken("user", "password");

    doThrow(TaskNotFoundException.class).when(remoteService).getUserTaskById(taskId);

    assertThatThrownBy(() -> service.getTaskById(taskId, authentication))
        .isInstanceOf(UserTaskNotExistsException.class);
  }

  @Test
  void completeTaskById() {
    var taskId = "123";
    var formData = new FormDataDto();
    formData.setData(new LinkedHashMap<>());
    var userMetadata = UserMetadata.builder().build();

    var expectedTask = new UserTaskWithDataResponse();
    expectedTask.setId(taskId);
    expectedTask.setAssignee("user");
    expectedTask.setFormKey("form");
    expectedTask.setProcessInstanceId("process");
    doReturn(expectedTask).when(remoteService).getUserTaskById(taskId);
    doReturn(stepsService).when(applicationContextService).steps();

    doReturn(FormValidationResponseDto.builder().isValid(true).build())
        .when(formValidationService).validateForm(eq("form"), eq(FormDataValidationDto.builder()
            .data(new LinkedHashMap<>())
            .processInstanceId("process")
            .build()), isNull());

    doReturn(new JwtClaimsDto()).when(tokenParser).parseClaims(any());
    doReturn("{}").when(tokenParser).serializeClaims(any(JwtClaimsDto.class));

    var expectedResponse = new CompletedTaskResponse();
    doReturn(expectedResponse).when(remoteService).completeTaskById(taskId);

    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("user", "password"));

    var response = service.completeTaskById(taskId, formData, userMetadata);
    assertThat(response).isSameAs(expectedResponse);
  }

  @Test
  void completeTaskById_shouldSkipValidationWithActionCode() {
    var taskId = "task";
    var formData = new FormDataDto();
    formData.setData(new LinkedHashMap<>(Map.of(
        "_action_code", "_action_back",
        "attachment", List.of(Map.of("id", "other-user-file", "checksum", "checksum")))));
    var task = new UserTaskWithDataResponse();
    task.setId(taskId);
    task.setAssignee("user");
    task.setFormKey("form");
    task.setProcessInstanceId("child");
    task.setRootProcessInstanceId("application");
    doReturn(task).when(remoteService).getUserTaskById(taskId);
    doReturn(stepsService).when(applicationContextService).steps();
    doReturn(new JwtClaimsDto()).when(tokenParser).parseClaims("token");
    var completed = new CompletedTaskResponse();
    doReturn(completed).when(remoteService).completeTaskById(taskId);
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("user", "password"));

    assertThat(service.completeTaskById(taskId, formData, UserMetadata.builder().accessToken("token").build()))
        .isSameAs(completed);
    verifyNoInteractions(formValidationService);
  }

  @Test
  void completeTaskById_formDataNotValid() {
    var taskId = "123";
    var formData = new FormDataDto();
    formData.setData(new LinkedHashMap<>());
    var userMetadata = UserMetadata.builder().build();

    var expectedTask = new UserTaskWithDataResponse();
    expectedTask.setId(taskId);
    expectedTask.setAssignee("user");
    expectedTask.setFormKey("form");
    expectedTask.setProcessInstanceId("process");
    doReturn(expectedTask).when(remoteService).getUserTaskById(taskId);

    doReturn(FormValidationResponseDto.builder().isValid(false).build())
        .when(formValidationService).validateForm(eq("form"), eq(FormDataValidationDto.builder()
            .data(new LinkedHashMap<>())
            .processInstanceId("process")
            .build()), isNull());

    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("user", "password"));

    assertThatThrownBy(() -> service.completeTaskById(taskId, formData, userMetadata))
        .isInstanceOf(ValidationException.class);
  }

  @Test
  void signOfficerForm() {
    var taskId = "123";
    var formData = new FormDataDto();
    formData.setData(new LinkedHashMap<>());
    var userMetadata = UserMetadata.builder().build();

    var expectedTask = new UserTaskWithDataResponse();
    expectedTask.setId(taskId);
    expectedTask.setAssignee("user");
    expectedTask.setFormKey("form");
    expectedTask.setProcessInstanceId("process");
    doReturn(expectedTask).when(remoteService).getUserTaskById(taskId);
    doReturn(stepsService).when(applicationContextService).steps();

    doReturn(FormValidationResponseDto.builder().isValid(true).build())
        .when(formValidationService).validateForm(eq("form"), eq(FormDataValidationDto.builder()
            .data(new LinkedHashMap<>())
            .processInstanceId("process")
            .build()), isNull());

    doReturn(new JwtClaimsDto()).when(tokenParser).parseClaims(any());
    doReturn("{}").when(tokenParser).serializeClaims(any(JwtClaimsDto.class));

    var expectedResponse = new CompletedTaskResponse();
    doReturn(expectedResponse).when(remoteService).completeTaskById(taskId);

    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("user", "password"));

    var response = service.signOfficerForm(taskId, formData, userMetadata);
    assertThat(response).isSameAs(expectedResponse);

    verify(digitalSignatureRemoteService).verifyOfficerFormData(formData);
  }

  @Test
  void signCitizenForm() {
    var taskId = "123";
    var formData = new FormDataDto();
    formData.setData(new LinkedHashMap<>());
    var userMetadata = UserMetadata.builder().build();

    var expectedTask = new UserTaskWithDataResponse();
    expectedTask.setId(taskId);
    expectedTask.setAssignee("user");
    expectedTask.setFormKey("form");
    expectedTask.setProcessInstanceId("process");
    expectedTask.setSignatureValidationPack(Set.of(Subject.INDIVIDUAL));
    doReturn(expectedTask).when(remoteService).getUserTaskById(taskId);
    doReturn(stepsService).when(applicationContextService).steps();

    doReturn(FormValidationResponseDto.builder().isValid(true).build())
        .when(formValidationService).validateForm(eq("form"), eq(FormDataValidationDto.builder()
            .data(new LinkedHashMap<>())
            .processInstanceId("process")
            .build()), isNull());

    doReturn(new JwtClaimsDto()).when(tokenParser).parseClaims(any());
    doReturn("{}").when(tokenParser).serializeClaims(any(JwtClaimsDto.class));

    var expectedResponse = new CompletedTaskResponse();
    doReturn(expectedResponse).when(remoteService).completeTaskById(taskId);

    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("user", "password"));

    var response = service.signCitizenForm(taskId, formData, userMetadata);
    assertThat(response).isSameAs(expectedResponse);

    verify(digitalSignatureRemoteService).verifyCitizenFormData(Set.of(Subject.INDIVIDUAL),
        formData);
  }

  @Test
  void saveFormData() {
    var taskId = "123";
    var formData = new FormDataDto();
    formData.setData(new LinkedHashMap<>());
    var userMetadata = UserMetadata.builder().build();

    var expectedTask = new UserTaskWithDataResponse();
    expectedTask.setId(taskId);
    expectedTask.setTaskDefinitionKey("task");
    expectedTask.setAssignee("user");
    expectedTask.setFormKey("form");
    expectedTask.setProcessInstanceId("process");
    expectedTask.setRootProcessInstanceId("application");
    expectedTask.setSignatureValidationPack(Set.of(Subject.INDIVIDUAL));
    doReturn(expectedTask).when(remoteService).getUserTaskById(taskId);
    doReturn(stepsService).when(applicationContextService).steps();

    doReturn(FormValidationResponseDto.builder().isValid(true).build())
        .when(formValidationService).validateForm(eq("form"), eq(FormDataValidationDto.builder()
            .data(new LinkedHashMap<>())
            .processInstanceId("process")
            .build()), eq("application"));

    doReturn(new JwtClaimsDto()).when(tokenParser).parseClaims(any());
    doReturn("{}").when(tokenParser).serializeClaims(any(JwtClaimsDto.class));

    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken("user", "password"));

    service.saveFormData(taskId, formData, userMetadata);

    verify(stepsService).put(eq("application"), eq("task"), argumentCaptor.capture());
    assertThat(argumentCaptor.getValue())
        .hasFieldOrPropertyWithValue("id", "123")
        .hasFieldOrPropertyWithValue("type", ApplicationStepInfo.StepType.FORM_SUBMISSION)
        .hasFieldOrPropertyWithValue("status", ApplicationStepInfo.Status.PENDING)
        .hasFieldOrPropertyWithValue("details", null)
        .extracting("form")
        .hasFieldOrPropertyWithValue("key", "form")
        .hasFieldOrPropertyWithValue("token", "{}")
        .hasFieldOrPropertyWithValue("data", formData.getData());
  }
}
