/*
 * Copyright 2023 EPAM Systems.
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

import com.epam.digital.data.platform.bpmgateway.config.properties.BpGroupConfigurationProperties;
import com.epam.digital.data.platform.bpmgateway.config.properties.BpGroupConfigurationProperties.GroupedProcessDefinition;
import com.epam.digital.data.platform.bpmgateway.exception.StartFormException;
import com.epam.digital.data.platform.bpmgateway.model.ProcessDefinitionGroup;
import com.epam.digital.data.platform.bpmgateway.model.UserMetadata;
import com.epam.digital.data.platform.bpmgateway.model.request.GetProcessDefinitionsParams;
import com.epam.digital.data.platform.bpmgateway.model.response.CountResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.GroupedProcessDefinitionResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.ProcessDefinitionResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.StartProcessInstanceResponse;
import com.epam.digital.data.platform.bpmgateway.remote.ProcessDefinitionRemoteService;
import com.epam.digital.data.platform.integration.formprovider.dto.FormDataValidationDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ErrorsListDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ValidationErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.exception.ValidationException;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import com.epam.digital.data.platform.starter.validation.dto.FormValidationResponseDto;
import com.epam.digital.data.platform.starter.validation.service.FormValidationService;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.epam.digital.data.platform.model.ApplicationStepInfo;
import com.epam.digital.data.platform.storage.context.service.ApplicationContextService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessDefinitionServiceTest {

  @InjectMocks
  private ProcessDefinitionService processDefinitionService;
  @Mock
  private ProcessDefinitionRemoteService processDefinitionRemoteService;
  @Mock
  ApplicationContextService applicationContextService;
  @Mock
  ApplicationContextService.Service stepsService;
  @Mock
  private FormValidationService formValidationService;
  @Mock
  private BpGroupConfigurationProperties bpGroupConfigurationProperties;
  @Mock
  private TokenParser tokenParser;

  @Test
  void startProcessInstance() {
    var processDefinitionKey = "processDefinitionKey";
    var expectedResponse = StartProcessInstanceResponse.builder()
        .id("processInstanceId")
        .processDefinitionId("processDefinitionId")
        .ended(true)
        .build();
    var language = "en";

    var userMetadata = UserMetadata.builder()
        .accessToken("token")
        .preferredLanguages(List.of(new Locale(language)))
        .build();
    doReturn(stepsService).when(applicationContextService).steps();
    when(tokenParser.parseClaims(any())).thenReturn(new JwtClaimsDto());
    when(tokenParser.serializeClaims(any())).thenReturn("{}");
    when(processDefinitionRemoteService.startProcessInstance(anyString(), eq(processDefinitionKey)))
        .thenReturn(expectedResponse);
    var result = processDefinitionService.startProcessInstance(processDefinitionKey, userMetadata);

    assertThat(result).isSameAs(expectedResponse);
    verify(stepsService, never()).delete(anyString(), anyString());
    ArgumentCaptor<ApplicationStepInfo> stepCaptor =
        ArgumentCaptor.forClass(ApplicationStepInfo.class);
    verify(stepsService).put(anyString(), anyString(), stepCaptor.capture());
    assertThat(stepCaptor.getValue().form().getLanguage()).isEqualTo(language);
  }

  @Test
  void startProcessInstanceWithoutLanguage() {
    var processDefinitionKey = "processDefinitionKey";
    var expectedResponse = StartProcessInstanceResponse.builder()
        .id("processInstanceId")
        .processDefinitionId("processDefinitionId")
        .ended(true)
        .build();
    String language = null;

    var userMetadata = UserMetadata.builder()
        .accessToken("token")
        .preferredLanguages(null)
        .build();
    doReturn(stepsService).when(applicationContextService).steps();
    when(tokenParser.parseClaims(any())).thenReturn(new JwtClaimsDto());
    when(tokenParser.serializeClaims(any())).thenReturn("{}");
    when(processDefinitionRemoteService.startProcessInstance(anyString(), eq(processDefinitionKey)))
        .thenReturn(expectedResponse);
    var result = processDefinitionService.startProcessInstance(processDefinitionKey, userMetadata);

    assertThat(result).isSameAs(expectedResponse);
    verify(stepsService, never()).delete(anyString(), anyString());
    ArgumentCaptor<ApplicationStepInfo> stepCaptor =
        ArgumentCaptor.forClass(ApplicationStepInfo.class);
    verify(stepsService).put(anyString(), anyString(), stepCaptor.capture());
    assertThat(stepCaptor.getValue().form().getLanguage()).isEqualTo(language);
  }

  @Test
  void startProcessDefinitionWithForm() {
    var formDataDto = mock(FormDataDto.class);

    var processDefinitionKey = "processDefinitionKey";
    var startFormKey = "startFormKey";
    var processDefinition = ProcessDefinitionResponse.builder()
        .key(processDefinitionKey)
        .formKey(startFormKey)
        .build();
    when(processDefinitionRemoteService.getProcessDefinitionByKey(processDefinitionKey))
        .thenReturn(processDefinition);

    var formValidationResult = FormValidationResponseDto.builder().isValid(true).build();
    when(formValidationService.validateForm(eq(startFormKey), any(), isNull()))
        .thenReturn(formValidationResult);
    doReturn(stepsService).when(applicationContextService).steps();

    when(tokenParser.parseClaims(any())).thenReturn(new JwtClaimsDto());
    when(tokenParser.serializeClaims(any())).thenReturn("{}");

    var expectedResponse = StartProcessInstanceResponse.builder()
        .id("processInstanceId")
        .processDefinitionId("processDefinitionId")
        .ended(true)
        .build();
    when(processDefinitionRemoteService.startProcessInstance(anyString(), eq(processDefinitionKey)))
        .thenReturn(expectedResponse);

    var userMetadata = UserMetadata.builder()
        .accessToken("token")
        .preferredLanguages(List.of(new Locale("en")))
        .build();

    var result = processDefinitionService.startProcessInstanceWithRequiredForm(processDefinitionKey,
        formDataDto, userMetadata);

    assertThat(result).isEqualTo(expectedResponse);
    verify(stepsService, never()).delete(anyString(), anyString());
  }

  @Test
  void startProcessDefinitionWithForm_noFormKey() {
    var formDataDto = mock(FormDataDto.class);

    var processDefinitionKey = "processDefinitionKey";
    var processDefinition = ProcessDefinitionResponse.builder()
        .key(processDefinitionKey)
        .build();
    when(processDefinitionRemoteService.getProcessDefinitionByKey(processDefinitionKey))
        .thenReturn(processDefinition);

    var userMetadata = UserMetadata.builder()
        .accessToken("token")
        .preferredLanguages(List.of(new Locale("en")))
        .build();

    var ex = assertThrows(StartFormException.class,
        () -> processDefinitionService.startProcessInstanceWithRequiredForm(processDefinitionKey,
            formDataDto, userMetadata));

    assertThat(ex.getMessage()).isEqualTo("Start form does not exist!");

    verify(formValidationService, never()).validateForm(anyString(),
        any(FormDataValidationDto.class), any());
    verify(stepsService, never()).put(anyString(), anyString(),
        any(FormDataDto.class));
    verify(stepsService, never()).delete(anyString(), anyString());
    verify(processDefinitionRemoteService, never()).startProcessInstance(anyString(), anyString());
  }

  @Test
  void startProcessDefinitionWithForm_notValidForm() {
    var formDataDto = mock(FormDataDto.class);

    var processDefinitionKey = "processDefinitionKey";
    var startFormKey = "startFormKey";
    var processDefinition = ProcessDefinitionResponse.builder()
        .key(processDefinitionKey)
        .formKey(startFormKey)
        .build();
    when(processDefinitionRemoteService.getProcessDefinitionByKey(processDefinitionKey))
        .thenReturn(processDefinition);

    var error = ValidationErrorDto.builder()
        .code("code")
        .message("message")
        .traceId("traceId")
        .details(new ErrorsListDto())
        .build();
    var formValidationResult = FormValidationResponseDto.builder()
        .isValid(false)
        .error(error)
        .build();
    when(formValidationService.validateForm(eq(startFormKey), any(), isNull()))
        .thenReturn(formValidationResult);

    var userMetadata = UserMetadata.builder()
        .accessToken("token")
        .preferredLanguages(List.of(new Locale("en")))
        .build();

    var ex = assertThrows(ValidationException.class,
        () -> processDefinitionService.startProcessInstanceWithRequiredForm(processDefinitionKey,
            formDataDto, userMetadata));

    assertThat(ex)
        .hasFieldOrPropertyWithValue("code", error.getCode())
        .hasFieldOrPropertyWithValue("message", error.getMessage())
        .hasFieldOrPropertyWithValue("traceId", error.getTraceId())
        .hasFieldOrPropertyWithValue("details", error.getDetails());

    verify(stepsService, never()).put(anyString(), anyString(),
        any(FormDataDto.class));
    verify(stepsService, never()).delete(anyString(), anyString());
    verify(processDefinitionRemoteService, never()).startProcessInstance(anyString(), anyString());
  }

  @Test
  void shouldDeleteStartFormDataWhenErrorOccursWhenStartingProcessDefinitionWithForm() {
    var formDataDto = mock(FormDataDto.class);
    var processDefinitionKey = "processDefinitionKey";
    var startFormKey = "startFormKey";
    var processDefinition = ProcessDefinitionResponse.builder()
        .id("process-definition-id")
        .key(processDefinitionKey)
        .formKey(startFormKey)
        .build();
    var formValidationResult = FormValidationResponseDto.builder().isValid(true).build();

    when(processDefinitionRemoteService.getProcessDefinitionByKey(processDefinitionKey))
        .thenReturn(processDefinition);
    when(formValidationService.validateForm(eq(startFormKey), any(), isNull()))
        .thenReturn(formValidationResult);
    var userMetadata = UserMetadata.builder()
        .accessToken("token")
        .preferredLanguages(List.of(new Locale("en")))
        .build();
    doReturn(stepsService).when(applicationContextService).steps();
    when(tokenParser.parseClaims(any())).thenReturn(new JwtClaimsDto());
    when(tokenParser.serializeClaims(any())).thenReturn("{}");
    when(processDefinitionRemoteService.startProcessInstance(anyString(), eq(processDefinitionKey)))
        .thenThrow(ValidationException.class);

    assertThrows(ValidationException.class,
        () -> processDefinitionService.startProcessInstanceWithRequiredForm(processDefinitionKey,
            formDataDto, userMetadata));
    verify(processDefinitionRemoteService).getProcessDefinitionByKey(processDefinitionKey);
    var formValidationDto = FormDataValidationDto.builder()
        .data(formDataDto.getData())
        .processInstanceId("process-definition-id")
        .build();
    verify(formValidationService).validateForm(eq(startFormKey), eq(formValidationDto), isNull());
    verify(stepsService).put(anyString(), eq(processDefinitionKey),
        any(ApplicationStepInfo.class));
    verify(processDefinitionRemoteService).startProcessInstance(anyString(), eq(processDefinitionKey));
    verify(stepsService).delete(anyString(), eq(processDefinitionKey));
  }

  @Test
  void shouldDeleteAccessTokenFormDataWhenErrorOccursWhenStartingProcessDefinition() {
    var processDefinitionKey = "processDefinitionKey";
    var userMetadata = UserMetadata.builder()
        .accessToken("token")
        .preferredLanguages(List.of(new Locale("en")))
        .build();
    doReturn(stepsService).when(applicationContextService).steps();
    when(tokenParser.parseClaims(any())).thenReturn(new JwtClaimsDto());
    when(tokenParser.serializeClaims(any())).thenReturn("{}");
    when(processDefinitionRemoteService.startProcessInstance(anyString(), eq(processDefinitionKey)))
        .thenThrow(ValidationException.class);

    assertThrows(ValidationException.class,
        () -> processDefinitionService.startProcessInstance(processDefinitionKey, userMetadata));
    verify(stepsService).put(anyString(), eq(processDefinitionKey),
        any(ApplicationStepInfo.class));
    verify(processDefinitionRemoteService).startProcessInstance(anyString(), eq(processDefinitionKey));
    verify(stepsService).delete(anyString(), eq(processDefinitionKey));
  }

  @Test
  void shouldObtainGroupedProcessDefinitions() {
    var params = new GetProcessDefinitionsParams();
    var groupName = "test";
    var processDefinition = ProcessDefinitionResponse.builder().key("123").name("name1").build();
    var processDefinition2 = ProcessDefinitionResponse.builder().key("234").name("name2").build();
    var processDefinition3 = ProcessDefinitionResponse.builder().key("345").name("name3").build();
    var processDefinitionResponses = List.of(processDefinition, processDefinition2,
        processDefinition3);
    var groups = new ArrayList<GroupedProcessDefinition>();
    var groupedDefinitionKeys = List.of("123");
    var groupedProcessDefinition = new GroupedProcessDefinition();
    groupedProcessDefinition.setProcessDefinitions(groupedDefinitionKeys);
    groupedProcessDefinition.setName(groupName);
    groups.add(groupedProcessDefinition);
    var ungrouped = List.of("234");
    var processDefinitionGroup = ProcessDefinitionGroup.builder()
        .name(groupName)
        .processDefinitions(List.of(processDefinition))
        .build();
    var expectedResponse = GroupedProcessDefinitionResponse.builder()
        .groups(List.of(processDefinitionGroup))
        .ungrouped(List.of(processDefinition2, processDefinition3))
        .build();

    when(bpGroupConfigurationProperties.getGroups()).thenReturn(groups);
    when(bpGroupConfigurationProperties.getUngrouped()).thenReturn(ungrouped);
    when(processDefinitionRemoteService.getProcessDefinitions(params)).thenReturn(
        processDefinitionResponses);

    var result = processDefinitionService.getGroupedProcessDefinitions(params);

    assertThat(result).isEqualTo(expectedResponse);
    verify(processDefinitionRemoteService).getProcessDefinitions(params);
  }

  @Test
  void getProcessDefinitionByKey() {
    var processDefinitionKey = "processDefinitionKey";
    var processDefinition = ProcessDefinitionResponse.builder()
        .key(processDefinitionKey)
        .build();
    when(processDefinitionRemoteService.getProcessDefinitionByKey(processDefinitionKey))
        .thenReturn(processDefinition);

    var result = processDefinitionService.getProcessDefinitionByKey(processDefinitionKey);

    assertThat(result).isSameAs(processDefinition);
    verify(stepsService, never()).delete(anyString(), anyString());
  }

  @Test
  void getProcessDefinitions() {
    var params = new GetProcessDefinitionsParams();
    List<ProcessDefinitionResponse> processDefinitionResponses = List.of();
    when(processDefinitionRemoteService.getProcessDefinitions(params))
        .thenReturn(processDefinitionResponses);

    var result = processDefinitionService.getProcessDefinitions(params);

    assertThat(result).isSameAs(processDefinitionResponses);
  }

  @Test
  void countProcessDefinitions() {
    var params = new GetProcessDefinitionsParams();
    var count = new CountResponse(10);
    when(processDefinitionRemoteService.countProcessDefinitions(params)).thenReturn(count);

    var result = processDefinitionService.countProcessDefinitions(params);

    assertThat(result).isEqualTo(count);
  }

  @Test
  void shouldReturnEmptyGroupsAndUngroupedWhenBothAreNull() {
    var params = new GetProcessDefinitionsParams();
    when(processDefinitionRemoteService.getProcessDefinitions(params)).thenReturn(List.of());
    when(bpGroupConfigurationProperties.getGroups()).thenReturn(null);
    when(bpGroupConfigurationProperties.getUngrouped()).thenReturn(null);

    var result = processDefinitionService.getGroupedProcessDefinitions(params);

    assertThat(result.getGroups()).isEmpty();
    assertThat(result.getUngrouped()).isEmpty();
  }

  @Test
  void shouldReturnEmptyGroupWhenGroupHasNullProcessDefinitions() {
    var params = new GetProcessDefinitionsParams();
    var processDefinition = ProcessDefinitionResponse.builder().key("key1").name("name1").build();

    var groupedProcessDefinition = new GroupedProcessDefinition();
    groupedProcessDefinition.setName("groupName");
    groupedProcessDefinition.setProcessDefinitions(null);

    when(processDefinitionRemoteService.getProcessDefinitions(params))
        .thenReturn(List.of(processDefinition));
    when(bpGroupConfigurationProperties.getGroups())
        .thenReturn(new ArrayList<>(List.of(groupedProcessDefinition)));
    when(bpGroupConfigurationProperties.getUngrouped()).thenReturn(null);

    var result = processDefinitionService.getGroupedProcessDefinitions(params);

    assertThat(result.getGroups()).isEmpty();
    assertThat(result.getUngrouped()).containsExactly(processDefinition);
  }
}
