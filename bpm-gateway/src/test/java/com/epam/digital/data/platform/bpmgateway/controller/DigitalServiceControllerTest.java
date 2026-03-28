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

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskNotExistsException;
import com.epam.digital.data.platform.bpmgateway.mapper.DigitalServiceMapper;
import com.epam.digital.data.platform.bpmgateway.model.ApplicationResponse;
import com.epam.digital.data.platform.bpmgateway.model.StepResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.StartProcessInstanceResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskWithDataResponse;
import com.epam.digital.data.platform.bpmgateway.remote.SignatureFileValidationRemoteService;
import com.epam.digital.data.platform.bpmgateway.service.ProcessDefinitionService;
import com.epam.digital.data.platform.bpmgateway.service.UserTaskManagementService;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.epam.digital.data.platform.storage.form.model.ApplicationStepInfo;
import com.epam.digital.data.platform.storage.form.service.ApplicationContextService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.epam.digital.data.platform.storage.form.model.ApplicationStepInfo.Status.PENDING;
import static com.epam.digital.data.platform.storage.form.model.ApplicationStepInfo.StepType.FORM_SUBMISSION;
import static com.epam.digital.data.platform.storage.form.model.ApplicationStepInfo.StepType.SIGNATURE_UPLOAD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DigitalServiceControllerTest {

  private static final String APPLICATION_ID = "process-instance-id";

  @Mock
  private ProcessDefinitionService processDefinitionService;

  @Mock
  private HistoryProcessService historyProcessService;

  @Mock
  private UserTaskManagementService userTaskManagementService;

  @Spy
  private DigitalServiceMapper mapper = Mappers.getMapper(DigitalServiceMapper.class);
  @Mock
  private ApplicationContextService contextService;
  @Mock
  private ApplicationContextService.Service applicationContextService;
  @Mock
  private SignatureFileValidationRemoteService signatureFileValidationRemoteService;

  @Mock
  private Authentication authentication;

  @Mock
  private HttpHeaders httpHeaders;

  @InjectMocks
  private DigitalServiceController digitalServiceController;

  private FormDataDto formData;
  private StartProcessInstanceResponse processInstance;
  private Map<String, Object> steps;
  private ApplicationResponse applicationResponse;

  @BeforeEach
  void setUp() {
    formData = new FormDataDto();
    var data = new LinkedHashMap<String, Object>();
    data.put("test", "value");
    formData.setData(data);

    processInstance = new StartProcessInstanceResponse();
    processInstance.setId(APPLICATION_ID);

    ApplicationStepInfo stepInfo = new ApplicationStepInfo("id", FORM_SUBMISSION, PENDING, null, Map.of());
    steps = Map.of(stepInfo.id(), stepInfo);

    applicationResponse = new ApplicationResponse(
        new ApplicationResponse.Application(
            APPLICATION_ID, ApplicationResponse.Application.Status.IN_PROGRESS, List.of(
            new ApplicationResponse.Application.Step("id", FORM_SUBMISSION.name().toLowerCase(), PENDING)
        ))
    );

    lenient().when(authentication.getName()).thenReturn("test-user");
    when(contextService.steps()).thenReturn(applicationContextService);
    lenient().when(applicationContextService.get(any(), any())).thenReturn(Optional.empty());

    ReflectionTestUtils.setField(digitalServiceController, "waitTime", 0L);
  }

  @Test
  @DisplayName("Should create application for service with valid input")
  void createApplicationForService_ValidInput_Success() {
    // Given
    String serviceId = "test-service";

    when(processDefinitionService.startProcessInstanceWithForm(eq(serviceId), eq(formData), any()))
        .thenReturn(processInstance);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    // When
    ApplicationResponse result = digitalServiceController.createApplicationForService(
        serviceId, formData, httpHeaders);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
    verify(mapper).toUserMetadata(httpHeaders);
    verify(processDefinitionService).startProcessInstanceWithForm(eq(serviceId), eq(formData), any());
    verify(mapper).toApplicationResponse(processInstance, steps.values());
  }

  @Test
  @DisplayName("Should create application with no tasks returned")
  void createApplicationForService_NoTasks_Success() {
    // Given
    String serviceId = "test-service";

    when(processDefinitionService.startProcessInstanceWithForm(eq(serviceId), eq(formData), any()))
        .thenReturn(processInstance);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(Map.of());

    // When
    ApplicationResponse result = digitalServiceController.createApplicationForService(
        serviceId, formData, httpHeaders);

    // Then
    var expected = new ApplicationResponse(
        new ApplicationResponse.Application(
            APPLICATION_ID, ApplicationResponse.Application.Status.IN_PROGRESS, List.of())
    );

    assertThat(result).isEqualTo(expected);
  }

  @Test
  @DisplayName("Should create application with null form data")
  void createApplicationForService_NullFormData_Success() {
    // Given
    String serviceId = "test-service";

    when(processDefinitionService.startProcessInstanceWithForm(eq(serviceId), eq(null), any()))
        .thenReturn(processInstance);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    // When
    ApplicationResponse result = digitalServiceController.createApplicationForService(
        serviceId, null, httpHeaders);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
  }

  @Test
  @DisplayName("Should create application with multiple tasks")
  void createApplicationForService_MultipleTasks_Success() {
    // Given
    String serviceId = "test-service";

    when(processDefinitionService.startProcessInstanceWithForm(eq(serviceId), eq(formData), any()))
        .thenReturn(processInstance);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    // When
    ApplicationResponse result = digitalServiceController.createApplicationForService(
        serviceId, formData, httpHeaders);

    // Then
    var expected = new ApplicationResponse(
        new ApplicationResponse.Application(
            APPLICATION_ID, ApplicationResponse.Application.Status.IN_PROGRESS, List.of(
            new ApplicationResponse.Application.Step("id", FORM_SUBMISSION.name().toLowerCase(), PENDING)
        ))
    );

    assertThat(result).isEqualTo(expected);
  }

  @Test
  @DisplayName("Should submit step for service successfully")
  void submitStepForService_ValidInput_Success() {
    // Given
    String stepId = "step-id";
    CompletedTaskResponse completedTask = new CompletedTaskResponse();
    completedTask.setRootProcessInstanceId("root-process-id");

    HistoryProcess historyProcess = new HistoryProcess();
    historyProcess.setProcessInstanceId(APPLICATION_ID);
    historyProcess.setState("ACTIVE");

    when(userTaskManagementService.completeTaskById(eq(stepId), eq(formData), any()))
        .thenReturn(completedTask);
    when(historyProcessService.getHistoryProcessById(processInstance.getId()))
        .thenReturn(historyProcess);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    UserTaskWithDataResponse nonESignTask = new UserTaskWithDataResponse();
    nonESignTask.setId(stepId);
    nonESignTask.setESign(false);
    lenient().when(userTaskManagementService.getTaskById(eq(stepId), eq(authentication))).thenReturn(nonESignTask);

    // When
    ApplicationResponse result = digitalServiceController.submitStepForService(processInstance.getId(),
        stepId, formData, httpHeaders, authentication);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
    verify(mapper).toUserMetadata(httpHeaders);
    verify(userTaskManagementService).completeTaskById(eq(stepId), eq(formData), any());
    verify(historyProcessService).getHistoryProcessById(processInstance.getId());
    verify(mapper).toApplicationResponse(historyProcess, steps.values());
  }

  @Test
  @DisplayName("Should submit step when process completes")
  void submitStepForService_ProcessCompleted_Success() {
    // Given
    String stepId = "step-id";
    CompletedTaskResponse completedTask = new CompletedTaskResponse();
    completedTask.setRootProcessInstanceId(processInstance.getId());

    HistoryProcess historyProcess = new HistoryProcess();
    historyProcess.setProcessInstanceId(processInstance.getId());
    historyProcess.setState("COMPLETED");

    when(userTaskManagementService.completeTaskById(eq(stepId), eq(formData), any()))
        .thenReturn(completedTask);
    when(historyProcessService.getHistoryProcessById(processInstance.getId()))
        .thenReturn(historyProcess);

    UserTaskWithDataResponse nonESignTask = new UserTaskWithDataResponse();
    nonESignTask.setId(stepId);
    nonESignTask.setESign(false);
    lenient().when(userTaskManagementService.getTaskById(eq(stepId), eq(authentication))).thenReturn(nonESignTask);

    // When
    ApplicationResponse result = digitalServiceController.submitStepForService(processInstance.getId(),
        stepId, formData, httpHeaders, authentication);

    // Then
    var expected = new ApplicationResponse(
        new ApplicationResponse.Application(
            APPLICATION_ID, ApplicationResponse.Application.Status.COMPLETED, List.of())
    );
    assertThat(result).isEqualTo(expected);
  }

  @Test
  @DisplayName("Should get step info for active task")
  void getStepInfo_ActiveTask_Success() {
    // Given
    String stepId = "step-id";
    var step = new ApplicationStepInfo(
        stepId,
        FORM_SUBMISSION,
        PENDING,
        ApplicationStepInfo.Form.builder().build(),
        null
    );

    StepResponse stepResponse = new StepResponse(stepId, FORM_SUBMISSION.name().toLowerCase(), PENDING,
        new StepResponse.Form(null, null, null), null);

    when(applicationContextService.get(processInstance.getId(), stepId))
        .thenReturn(Optional.of(step));

    // When
    StepResponse result = digitalServiceController.getStepInfo(processInstance.getId(), stepId, null);

    // Then
    assertThat(result).isEqualTo(stepResponse);
  }

  @Test
  @DisplayName("Should get step info for suspended task")
  void getStepInfo_NotFound() {
    // Given
    String stepId = "step-id";

    // When/Then
    assertThatThrownBy(() -> digitalServiceController.getStepInfo(processInstance.getId(), stepId, null))
        .isInstanceOf(UserTaskNotExistsException.class);
  }

  @Test
  void getApplication() {
    // Given
    HistoryProcess historyProcess = new HistoryProcess();
    historyProcess.setProcessInstanceId(APPLICATION_ID);
    historyProcess.setState("ACTIVE");

    when(historyProcessService.getHistoryProcessById(APPLICATION_ID))
        .thenReturn(historyProcess);
    when(applicationContextService.getAll(APPLICATION_ID)).thenReturn(steps);

    // When
    ApplicationResponse result = digitalServiceController.getApplication(APPLICATION_ID);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
  }

  @Test
  @DisplayName("Should validate signature file for signature_upload step type")
  void submitStepForService_SignatureUploadStepType_ValidatesSignature() {
    // Given
    String stepId = "signature-step-id";
    CompletedTaskResponse completedTask = new CompletedTaskResponse();
    completedTask.setRootProcessInstanceId("root-process-id");

    HistoryProcess historyProcess = new HistoryProcess();
    historyProcess.setProcessInstanceId(APPLICATION_ID);
    historyProcess.setState("ACTIVE");

    ApplicationStepInfo signatureStepInfo = new ApplicationStepInfo(
        stepId, SIGNATURE_UPLOAD, ApplicationStepInfo.Status.PENDING, null, Map.of());

    FormDataDto signatureFormData = new FormDataDto();
    var signatureData = new LinkedHashMap<String, Object>();
    signatureData.put("signatureFile", List.of(Map.of("id", "signature-file-id-123")));
    signatureFormData.setData(signatureData);

    when(applicationContextService.get(APPLICATION_ID, stepId))
        .thenReturn(Optional.of(signatureStepInfo));
    when(userTaskManagementService.completeTaskById(eq(stepId), eq(signatureFormData), any()))
        .thenReturn(completedTask);
    when(historyProcessService.getHistoryProcessById(processInstance.getId()))
        .thenReturn(historyProcess);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    // When
    digitalServiceController.submitStepForService(processInstance.getId(),
        stepId, signatureFormData, httpHeaders, authentication);

    // Then
    verify(signatureFileValidationRemoteService).validateSignatureFile("signature-file-id-123");
  }

  @Test
  @DisplayName("Should validate signature file for eSign task")
  void submitStepForService_ESignTask_ValidatesSignature() {
    // Given
    String stepId = "esign-step-id";
    CompletedTaskResponse completedTask = new CompletedTaskResponse();
    completedTask.setRootProcessInstanceId("root-process-id");

    HistoryProcess historyProcess = new HistoryProcess();
    historyProcess.setProcessInstanceId(APPLICATION_ID);
    historyProcess.setState("ACTIVE");

    UserTaskWithDataResponse eSignTask = new UserTaskWithDataResponse();
    eSignTask.setId(stepId);
    eSignTask.setESign(true);

    FormDataDto signatureFormData = new FormDataDto();
    var signatureData = new LinkedHashMap<String, Object>();
    signatureData.put("signatureFile", List.of(Map.of("id", "esign-file-id-456")));
    signatureFormData.setData(signatureData);

    when(applicationContextService.get(APPLICATION_ID, stepId))
        .thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, authentication))
        .thenReturn(eSignTask);
    when(userTaskManagementService.completeTaskById(eq(stepId), eq(signatureFormData), any()))
        .thenReturn(completedTask);
    when(historyProcessService.getHistoryProcessById(processInstance.getId()))
        .thenReturn(historyProcess);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    // When
    digitalServiceController.submitStepForService(processInstance.getId(),
        stepId, signatureFormData, httpHeaders, authentication);

    // Then
    verify(signatureFileValidationRemoteService).validateSignatureFile("esign-file-id-456");
  }

  @Test
  @DisplayName("Should not validate signature for non-signature steps")
  void submitStepForService_NonSignatureStep_SkipsValidation() {
    // Given
    String stepId = "regular-step-id";
    CompletedTaskResponse completedTask = new CompletedTaskResponse();
    completedTask.setRootProcessInstanceId("root-process-id");

    HistoryProcess historyProcess = new HistoryProcess();
    historyProcess.setProcessInstanceId(APPLICATION_ID);
    historyProcess.setState("ACTIVE");

    ApplicationStepInfo regularStepInfo = new ApplicationStepInfo(
        stepId, FORM_SUBMISSION, ApplicationStepInfo.Status.PENDING, null, Map.of());

    when(applicationContextService.get(APPLICATION_ID, stepId))
        .thenReturn(Optional.of(regularStepInfo));
    when(userTaskManagementService.completeTaskById(eq(stepId), eq(formData), any()))
        .thenReturn(completedTask);
    when(historyProcessService.getHistoryProcessById(processInstance.getId()))
        .thenReturn(historyProcess);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    // When
    digitalServiceController.submitStepForService(processInstance.getId(),
        stepId, formData, httpHeaders, authentication);

    // Then
    verify(signatureFileValidationRemoteService, never()).validateSignatureFile(any());
  }

  @Test
  @DisplayName("Should throw exception when signatureFile is missing")
  void submitStepForService_MissingSignatureFile_ThrowsException() {
    // Given
    String stepId = "signature-step-id";
    ApplicationStepInfo signatureStepInfo = new ApplicationStepInfo(
        stepId, SIGNATURE_UPLOAD, ApplicationStepInfo.Status.PENDING, null, Map.of());

    FormDataDto emptyFormData = new FormDataDto();
    emptyFormData.setData(new LinkedHashMap<>());

    when(applicationContextService.get(APPLICATION_ID, stepId))
        .thenReturn(Optional.of(signatureStepInfo));

    // When & Then
    assertThat(catchThrowable(() ->
        digitalServiceController.submitStepForService(processInstance.getId(),
            stepId, emptyFormData, httpHeaders, authentication)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Missing signatureFile in form data");
  }

  @Test
  @DisplayName("Should throw exception when signatureFile is not a list")
  void submitStepForService_InvalidSignatureFileType_ThrowsException() {
    // Given
    String stepId = "signature-step-id";
    ApplicationStepInfo signatureStepInfo = new ApplicationStepInfo(
        stepId, SIGNATURE_UPLOAD, ApplicationStepInfo.Status.PENDING, null, Map.of());

    FormDataDto invalidFormData = new FormDataDto();
    var invalidData = new LinkedHashMap<String, Object>();
    invalidData.put("signatureFile", "not-a-list");
    invalidFormData.setData(invalidData);

    when(applicationContextService.get(APPLICATION_ID, stepId))
        .thenReturn(Optional.of(signatureStepInfo));

    // When & Then
    assertThat(catchThrowable(() ->
        digitalServiceController.submitStepForService(processInstance.getId(),
            stepId, invalidFormData, httpHeaders, authentication)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("signatureFile must be a list");
  }

  @Test
  @DisplayName("Should throw exception when signatureFile list is empty")
  void submitStepForService_EmptySignatureFileList_ThrowsException() {
    // Given
    String stepId = "signature-step-id";
    ApplicationStepInfo signatureStepInfo = new ApplicationStepInfo(
        stepId, SIGNATURE_UPLOAD, ApplicationStepInfo.Status.PENDING, null, Map.of());

    FormDataDto emptyListFormData = new FormDataDto();
    var emptyListData = new LinkedHashMap<String, Object>();
    emptyListData.put("signatureFile", List.of());
    emptyListFormData.setData(emptyListData);

    when(applicationContextService.get(APPLICATION_ID, stepId))
        .thenReturn(Optional.of(signatureStepInfo));

    // When & Then
    assertThat(catchThrowable(() ->
        digitalServiceController.submitStepForService(processInstance.getId(),
            stepId, emptyListFormData, httpHeaders, authentication)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("signatureFile list is empty");
  }

  @Test
  @DisplayName("Should throw exception when signatureFile id is missing")
  void submitStepForService_MissingSignatureFileId_ThrowsException() {
    // Given
    String stepId = "signature-step-id";
    ApplicationStepInfo signatureStepInfo = new ApplicationStepInfo(
        stepId, SIGNATURE_UPLOAD, ApplicationStepInfo.Status.PENDING, null, Map.of());

    FormDataDto noIdFormData = new FormDataDto();
    var noIdData = new LinkedHashMap<String, Object>();
    noIdData.put("signatureFile", List.of(Map.of("name", "file.p7s")));
    noIdFormData.setData(noIdData);

    when(applicationContextService.get(APPLICATION_ID, stepId))
        .thenReturn(Optional.of(signatureStepInfo));

    // When & Then
    assertThat(catchThrowable(() ->
        digitalServiceController.submitStepForService(processInstance.getId(),
            stepId, noIdFormData, httpHeaders, authentication)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Missing id in signatureFile");
  }

  @Test
  @DisplayName("Should skip signature validation when _action_code is present")
  void submitStepForService_ActionCodePresent_SkipsSignatureValidation() {
    // Given
    String stepId = "signature-step-id";
    CompletedTaskResponse completedTask = new CompletedTaskResponse();
    completedTask.setRootProcessInstanceId("root-process-id");

    HistoryProcess historyProcess = new HistoryProcess();
    historyProcess.setProcessInstanceId(APPLICATION_ID);
    historyProcess.setState("ACTIVE");

    FormDataDto formDataWithActionCode = new FormDataDto();
    var dataWithActionCode = new LinkedHashMap<String, Object>();
    dataWithActionCode.put("_action_code", "decline");
    dataWithActionCode.put("signatureFile", List.of(Map.of("id", "signature-file-id-123")));
    formDataWithActionCode.setData(dataWithActionCode);

    when(userTaskManagementService.completeTaskById(eq(stepId), eq(formDataWithActionCode), any()))
        .thenReturn(completedTask);
    when(historyProcessService.getHistoryProcessById(processInstance.getId()))
        .thenReturn(historyProcess);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    // When
    digitalServiceController.submitStepForService(processInstance.getId(),
        stepId, formDataWithActionCode, httpHeaders, authentication);

    // Then
    verify(signatureFileValidationRemoteService, never()).validateSignatureFile(any());
  }

  @Test
  @DisplayName("Should skip signature validation when _action_code is blank but present")
  void submitStepForService_ActionCodeBlank_ValidatesSignature() {
    // Given
    String stepId = "signature-step-id";
    CompletedTaskResponse completedTask = new CompletedTaskResponse();
    completedTask.setRootProcessInstanceId("root-process-id");

    HistoryProcess historyProcess = new HistoryProcess();
    historyProcess.setProcessInstanceId(APPLICATION_ID);
    historyProcess.setState("ACTIVE");

    ApplicationStepInfo signatureStepInfo = new ApplicationStepInfo(
        stepId, SIGNATURE_UPLOAD, ApplicationStepInfo.Status.PENDING, null, Map.of());

    FormDataDto formDataWithBlankActionCode = new FormDataDto();
    var dataWithBlankActionCode = new LinkedHashMap<String, Object>();
    dataWithBlankActionCode.put("_action_code", "");
    dataWithBlankActionCode.put("signatureFile", List.of(Map.of("id", "signature-file-id-123")));
    formDataWithBlankActionCode.setData(dataWithBlankActionCode);

    when(applicationContextService.get(APPLICATION_ID, stepId))
        .thenReturn(Optional.of(signatureStepInfo));
    when(userTaskManagementService.completeTaskById(eq(stepId), eq(formDataWithBlankActionCode), any()))
        .thenReturn(completedTask);
    when(historyProcessService.getHistoryProcessById(processInstance.getId()))
        .thenReturn(historyProcess);
    when(applicationContextService.getAll(processInstance.getId())).thenReturn(steps);

    // When
    digitalServiceController.submitStepForService(processInstance.getId(),
        stepId, formDataWithBlankActionCode, httpHeaders, authentication);

    // Then
    verify(signatureFileValidationRemoteService).validateSignatureFile("signature-file-id-123");
  }
}
