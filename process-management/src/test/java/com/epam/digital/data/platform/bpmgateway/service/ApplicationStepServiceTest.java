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

package com.epam.digital.data.platform.bpmgateway.service;

import com.epam.digital.data.platform.bpmgateway.exception.UserTaskNotExistsException;
import com.epam.digital.data.platform.bpmgateway.mapper.ApplicationStepMapper;
import com.epam.digital.data.platform.bpmgateway.model.CompletedStep;
import com.epam.digital.data.platform.bpmgateway.model.UserMetadata;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskWithDataResponse;
import com.epam.digital.data.platform.bpmgateway.remote.SignatureFileValidationRemoteService;
import com.epam.digital.data.platform.model.ApplicationStepInfo;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.epam.digital.data.platform.storage.context.service.ApplicationContextService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ApplicationStepService}.
 */
@ExtendWith(MockitoExtension.class)
class ApplicationStepServiceTest {

  @InjectMocks
  private ApplicationStepService service;

  @Mock
  private ApplicationContextService applicationContextService;

  @Mock
  private ApplicationContextService.Service stepsService;

  @Mock
  private UserTaskManagementService userTaskManagementService;

  @Mock
  private SignatureFileValidationRemoteService signatureFileValidationRemoteService;

  @Mock
  private PollingService pollingService;

  @Spy
  private ApplicationStepMapper mapper = Mappers.getMapper(ApplicationStepMapper.class);

  private UserMetadata userMetadata;

  @BeforeEach
  void setUp() {
    userMetadata = UserMetadata.builder()
        .userName("testUser")
        .build();
  }

  // ==================== getSteps() Tests ====================

  @Test
  void getSteps_shouldReturnAllSteps() {
    // Given
    var applicationId = "app-123";
    Map<String, Object> expectedSteps = Map.of(
        "step1", Map.of("id", "step1", "name", "Step 1"),
        "step2", Map.of("id", "step2", "name", "Step 2")
    );

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.getAll(applicationId)).thenReturn(expectedSteps);

    // When
    var result = service.getSteps(applicationId);

    // Then
    assertThat(result).isEqualTo(expectedSteps);
    verify(stepsService).getAll(applicationId);
  }

  // ==================== getStepById() Tests ====================

  @Test
  void getStepById_shouldReturnStepFromContext_whenFound() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var expectedStep = mock(ApplicationStepInfo.class);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(expectedStep));

    // When
    var result = service.getStepById(applicationId, stepId, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedStep);
    verify(stepsService).get(applicationId, stepId);
    verify(userTaskManagementService, never()).getTaskById(anyString(), any(UserMetadata.class));
  }

  @Test
  void getStepById_shouldReturnStepFromUserTask_whenNotFoundInContext() {
    // Given
    var applicationId = "app-123";
    var stepId = "task-456";
    var taskDefinitionKey = "step-def-789";

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(taskDefinitionKey);

    var expectedStep = mock(ApplicationStepInfo.class);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata)).thenReturn(userTask);
    when(stepsService.get(applicationId, taskDefinitionKey)).thenReturn(Optional.of(expectedStep));

    // When
    var result = service.getStepById(applicationId, stepId, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedStep);
    verify(stepsService).get(applicationId, stepId);
    verify(userTaskManagementService).getTaskById(stepId, userMetadata);
    verify(stepsService).get(applicationId, taskDefinitionKey);
  }

  @Test
  void getStepById_shouldThrowException_whenTaskDefinitionKeyIsNull() {
    // Given
    var applicationId = "app-123";
    var stepId = "task-456";

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(null);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata)).thenReturn(userTask);

    // When & Then
    assertThatThrownBy(() -> service.getStepById(applicationId, stepId, userMetadata))
        .isInstanceOf(UserTaskNotExistsException.class)
        .hasMessageContaining("Step 'task-456' not found in application 'app-123'");
  }

  @Test
  void getStepById_shouldThrowException_whenStepNotFoundInUserTask() {
    // Given
    var applicationId = "app-123";
    var stepId = "task-456";
    var taskDefinitionKey = "step-def-789";

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(taskDefinitionKey);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata)).thenReturn(userTask);
    when(stepsService.get(applicationId, taskDefinitionKey)).thenReturn(Optional.empty());

    // When & Then
    assertThatThrownBy(() -> service.getStepById(applicationId, stepId, userMetadata))
        .isInstanceOf(UserTaskNotExistsException.class)
        .hasMessageContaining("Step 'step-def-789' not found in application 'app-123'");
  }

  // ==================== submitStep() Tests ====================

  @Test
  void submitStep_shouldCompleteStep_withoutSignatureValidation_whenActionCodePresent() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("_action_code", "approve");
    formDataDto.setData(formData);

    var completedTaskResponse = new CompletedTaskResponse();
    completedTaskResponse.setRootProcessInstanceId("app-123");
    completedTaskResponse.setVariables(Map.of());
    var expectedCompletedStep = new CompletedStep("app-123", false, Map.of());

    when(userTaskManagementService.completeTaskById(stepId, formDataDto, userMetadata))
        .thenReturn(completedTaskResponse);

    // When
    var result = service.submitStep(applicationId, stepId, formDataDto, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedCompletedStep);
    verify(signatureFileValidationRemoteService, never()).validateSignatureFile(anyString());
    verify(userTaskManagementService).completeTaskById(stepId, formDataDto, userMetadata);
  }

  @Test
  void submitStep_shouldCompleteStep_withoutSignatureValidation_whenNotSignatureUploadStep() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("someField", "someValue");
    formDataDto.setData(formData);

    var stepInfo = mock(ApplicationStepInfo.class);
    when(stepInfo.type()).thenReturn(ApplicationStepInfo.StepType.FORM_SUBMISSION);

    var completedTaskResponse = new CompletedTaskResponse();
    completedTaskResponse.setRootProcessInstanceId("app-123");
    completedTaskResponse.setVariables(Map.of());
    var expectedCompletedStep = new CompletedStep("app-123", false, Map.of());

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(stepInfo));
    when(userTaskManagementService.completeTaskById(stepId, formDataDto, userMetadata))
        .thenReturn(completedTaskResponse);

    // When
    var result = service.submitStep(applicationId, stepId, formDataDto, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedCompletedStep);
    verify(signatureFileValidationRemoteService, never()).validateSignatureFile(anyString());
  }

  @Test
  void submitStep_shouldValidateSignature_whenSignatureUploadStep() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var signatureFileId = "file-789";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("signatureFile", List.of(
            Map.of("id", signatureFileId)
        ));
    formDataDto.setData(formData);

    var stepInfo = mock(ApplicationStepInfo.class);
    when(stepInfo.type()).thenReturn(ApplicationStepInfo.StepType.SIGNATURE_UPLOAD);

    var completedTaskResponse = new CompletedTaskResponse();
    completedTaskResponse.setRootProcessInstanceId("app-123");
    completedTaskResponse.setVariables(Map.of());
    var expectedCompletedStep = new CompletedStep("app-123", false, Map.of());

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(stepInfo));
    when(userTaskManagementService.completeTaskById(stepId, formDataDto, userMetadata))
        .thenReturn(completedTaskResponse);

    // When
    var result = service.submitStep(applicationId, stepId, formDataDto, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedCompletedStep);
    verify(signatureFileValidationRemoteService).validateSignatureFile(signatureFileId);
    verify(userTaskManagementService).completeTaskById(stepId, formDataDto, userMetadata);
  }

  @Test
  void submitStep_shouldThrowException_whenSignatureFileMissing() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("someField", "someValue");
    formDataDto.setData(formData);

    var stepInfo = mock(ApplicationStepInfo.class);
    when(stepInfo.type()).thenReturn(ApplicationStepInfo.StepType.SIGNATURE_UPLOAD);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(stepInfo));

    // When & Then
    assertThatThrownBy(() -> service.submitStep(applicationId, stepId, formDataDto, userMetadata))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Missing signatureFile in form data");

    verify(userTaskManagementService, never()).completeTaskById(anyString(), any(), any());
  }

  @Test
  void submitStep_shouldThrowException_whenSignatureFileIsNotList() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("signatureFile", "not-a-list");
    formDataDto.setData(formData);

    var stepInfo = mock(ApplicationStepInfo.class);
    when(stepInfo.type()).thenReturn(ApplicationStepInfo.StepType.SIGNATURE_UPLOAD);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(stepInfo));

    // When & Then
    assertThatThrownBy(() -> service.submitStep(applicationId, stepId, formDataDto, userMetadata))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("signatureFile must be a list");

    verify(userTaskManagementService, never()).completeTaskById(anyString(), any(), any());
  }

  @Test
  void submitStep_shouldThrowException_whenSignatureFileListIsEmpty() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("signatureFile", List.of());
    formDataDto.setData(formData);

    var stepInfo = mock(ApplicationStepInfo.class);
    when(stepInfo.type()).thenReturn(ApplicationStepInfo.StepType.SIGNATURE_UPLOAD);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(stepInfo));

    // When & Then
    assertThatThrownBy(() -> service.submitStep(applicationId, stepId, formDataDto, userMetadata))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("signatureFile list is empty");

    verify(userTaskManagementService, never()).completeTaskById(anyString(), any(), any());
  }

  @Test
  void submitStep_shouldThrowException_whenSignatureFileIdMissing() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("signatureFile", List.of(
            Map.of("name", "file.pdf")
        ));
    formDataDto.setData(formData);

    var stepInfo = mock(ApplicationStepInfo.class);
    when(stepInfo.type()).thenReturn(ApplicationStepInfo.StepType.SIGNATURE_UPLOAD);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(stepInfo));

    // When & Then
    assertThatThrownBy(() -> service.submitStep(applicationId, stepId, formDataDto, userMetadata))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Missing id in signatureFile");

    verify(userTaskManagementService, never()).completeTaskById(anyString(), any(), any());
  }

  @Test
  void submitStep_shouldThrowException_whenFormDataIsNull() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var formDataDto = new FormDataDto();
    formDataDto.setData(null);

    var stepInfo = mock(ApplicationStepInfo.class);
    when(stepInfo.type()).thenReturn(ApplicationStepInfo.StepType.SIGNATURE_UPLOAD);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(stepInfo));

    // When & Then
    assertThatThrownBy(() -> service.submitStep(applicationId, stepId, formDataDto, userMetadata))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Missing signatureFile in form data");

    verify(userTaskManagementService, never()).completeTaskById(anyString(), any(), any());
  }

  @Test
  void submitStep_shouldValidateSignature_whenActionCodeIsBlank() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var signatureFileId = "file-789";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("_action_code", "   ");
    formData.put("signatureFile", List.of(
        Map.of("id", signatureFileId)
    ));
    formDataDto.setData(formData);

    var stepInfo = mock(ApplicationStepInfo.class);
    when(stepInfo.type()).thenReturn(ApplicationStepInfo.StepType.SIGNATURE_UPLOAD);

    var completedTaskResponse = new CompletedTaskResponse();
    completedTaskResponse.setRootProcessInstanceId("app-123");
    completedTaskResponse.setVariables(Map.of());
    var expectedCompletedStep = new CompletedStep("app-123", false, Map.of());

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.of(stepInfo));
    when(userTaskManagementService.completeTaskById(stepId, formDataDto, userMetadata))
        .thenReturn(completedTaskResponse);

    // When
    var result = service.submitStep(applicationId, stepId, formDataDto, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedCompletedStep);
    verify(signatureFileValidationRemoteService).validateSignatureFile(signatureFileId);
  }

  // ==================== signCitizenForm() Tests ====================

  @Test
  void signCitizenForm_shouldDelegateToUserTaskManagementService_andReturnCompletedStep() {
    // Given
    var applicationId = "app-123";
    var stepId = "step-456";
    var formDataDto = new FormDataDto();
    var formData = new LinkedHashMap<String, Object>();
    formData.put("someField", "someValue");
    formDataDto.setData(formData);
    formDataDto.setSignature("opaque-signature");

    var completedTaskResponse = new CompletedTaskResponse();
    completedTaskResponse.setRootProcessInstanceId("app-123");
    completedTaskResponse.setVariables(Map.of());
    var expectedCompletedStep = new CompletedStep("app-123", false, Map.of());

    when(userTaskManagementService.signCitizenForm(stepId, formDataDto, userMetadata))
        .thenReturn(completedTaskResponse);

    // When
    var result = service.signCitizenForm(applicationId, stepId, formDataDto, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedCompletedStep);
    verify(userTaskManagementService).signCitizenForm(stepId, formDataDto, userMetadata);
    verify(signatureFileValidationRemoteService, never()).validateSignatureFile(anyString());
  }

  // ==================== pollSteps() Tests ====================

  @Test
  void pollSteps_shouldReturnStepsWithPending_whenCompletedStepIsNull() {
    // Given
    var applicationId = "app-123";
    var steps = createStepsMap(ApplicationStepInfo.Status.PENDING);

    when(pollingService.poll(any(), any())).thenReturn(steps);

    // When
    var result = service.pollForPendingSteps(applicationId, null);

    // Then
    assertThat(result).isEqualTo(steps);
    verify(pollingService).poll(any(), any());
  }

  @Test
  void pollSteps_shouldReturnStepsWithPending_whenCompletedStepVariablesIsNull() {
    // Given
    var applicationId = "app-123";
    var completedStep = new CompletedStep(applicationId, false, null);
    var steps = createStepsMap(ApplicationStepInfo.Status.PENDING);

    when(pollingService.poll(any(), any())).thenReturn(steps);

    // When
    var result = service.pollForPendingSteps(applicationId, completedStep);

    // Then
    assertThat(result).isEqualTo(steps);
    verify(pollingService).poll(any(), any());
  }

  @Test
  void pollSteps_shouldUseCustomDelays_whenVariablesProvided() {
    // Given
    var applicationId = "app-123";
    var initialDelayVar = new CompletedStep.Variable("Long", 200L);
    var maxDelayVar = new CompletedStep.Variable("Long", 2000L);
    var variables = Map.of(
        ApplicationStepService.POLL_INITIAL_DELAY_VARIABLE, initialDelayVar,
        ApplicationStepService.POLL_MAX_DELAY_VARIABLE, maxDelayVar
    );
    var completedStep = new CompletedStep(applicationId, false, variables);
    var steps = createStepsMap(ApplicationStepInfo.Status.PENDING);

    when(pollingService.poll(any(), any(), any(), any())).thenReturn(steps);

    // When
    var result = service.pollForPendingSteps(applicationId, completedStep);

    // Then
    assertThat(result).isEqualTo(steps);
    verify(pollingService).poll(any(), any(), any(), any());
  }

  @Test
  void pollSteps_shouldUseDefaultInitialDelay_whenOnlyMaxDelayProvided() {
    // Given
    var applicationId = "app-123";
    var maxDelayVar = new CompletedStep.Variable("Long", 2000L);
    var variables = Map.of(
        ApplicationStepService.POLL_MAX_DELAY_VARIABLE, maxDelayVar
    );
    var completedStep = new CompletedStep(applicationId, false, variables);
    var steps = createStepsMap(ApplicationStepInfo.Status.PENDING);

    when(pollingService.poll(any(), any(), any(), any())).thenReturn(steps);

    // When
    var result = service.pollForPendingSteps(applicationId, completedStep);

    // Then
    assertThat(result).isEqualTo(steps);
    verify(pollingService).poll(any(), any(), any(), any());
  }

  @Test
  void pollSteps_shouldUseDefaultMaxDelay_whenOnlyInitialDelayProvided() {
    // Given
    var applicationId = "app-123";
    var initialDelayVar = new CompletedStep.Variable("Long", 200L);
    var variables = Map.of(
        ApplicationStepService.POLL_INITIAL_DELAY_VARIABLE, initialDelayVar
    );
    var completedStep = new CompletedStep(applicationId, false, variables);
    var steps = createStepsMap(ApplicationStepInfo.Status.PENDING);

    when(pollingService.poll(any(), any(), any(), any())).thenReturn(steps);

    // When
    var result = service.pollForPendingSteps(applicationId, completedStep);

    // Then
    assertThat(result).isEqualTo(steps);
    verify(pollingService).poll(any(), any(), any(), any());
  }

  @Test
  void pollSteps_shouldHandleVariablesWithIntegerType() {
    // Given
    var applicationId = "app-123";
    var initialDelayVar = new CompletedStep.Variable("Integer", 200);
    var maxDelayVar = new CompletedStep.Variable("Integer", 2000);
    var variables = Map.of(
        ApplicationStepService.POLL_INITIAL_DELAY_VARIABLE, initialDelayVar,
        ApplicationStepService.POLL_MAX_DELAY_VARIABLE, maxDelayVar
    );
    var completedStep = new CompletedStep(applicationId, false, variables);
    var steps = createStepsMap(ApplicationStepInfo.Status.PENDING);

    when(pollingService.poll(any(), any(), any(), any())).thenReturn(steps);

    // When
    var result = service.pollForPendingSteps(applicationId, completedStep);

    // Then
    assertThat(result).isEqualTo(steps);
    verify(pollingService).poll(any(), any(), any(), any());
  }

  @Test
  void pollSteps_shouldReturnCompletedSteps_whenNoPendingSteps() {
    // Given
    var applicationId = "app-123";
    var steps = createStepsMap(ApplicationStepInfo.Status.SUCCESS);

    when(pollingService.poll(any(), any())).thenReturn(steps);

    // When
    var result = service.pollForPendingSteps(applicationId, null);

    // Then
    assertThat(result).isEqualTo(steps);
  }

  @Test
  void pollSteps_shouldIdentifyPendingStatus_correctly() {
    // Given
    var applicationId = "app-123";
    var pendingStep = mock(ApplicationStepInfo.class);

    var completedStep = mock(ApplicationStepInfo.class);

    Map<String, Object> steps = Map.of(
        "step1", pendingStep,
        "step2", completedStep,
        "otherKey", "notAStep"
    );

    when(pollingService.poll(any(), any())).thenReturn(steps);

    // When
    var result = service.pollForPendingSteps(applicationId, null);

    // Then
    assertThat(result).isEqualTo(steps);
    verify(pollingService).poll(any(), any());
  }

  @Test
  void pollSteps_shouldHandleEmptyStepsMap() {
    // Given
    var applicationId = "app-123";
    Map<String, Object> emptySteps = Map.of();

    when(pollingService.poll(any(), any())).thenReturn(emptySteps);

    // When
    var result = service.pollForPendingSteps(applicationId, null);

    // Then
    assertThat(result).isEmpty();
  }

  // ==================== getStepById() Polling Tests ====================

  @Test
  void getStepById_shouldPollForUserTask_whenInitialGetThrowsException() {
    // Given
    var applicationId = "app-123";
    var stepId = "task-456";
    var taskDefinitionKey = "step-def-789";

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(taskDefinitionKey);

    var expectedStep = mock(ApplicationStepInfo.class);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    // First call throws exception, polling returns the task
    when(userTaskManagementService.getTaskById(stepId, userMetadata))
        .thenThrow(new UserTaskNotExistsException(stepId, "Task not found"));
    when(pollingService.poll(any(), any())).thenReturn(userTask);
    when(stepsService.get(applicationId, taskDefinitionKey)).thenReturn(Optional.of(expectedStep));

    // When
    var result = service.getStepById(applicationId, stepId, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedStep);
    verify(pollingService).poll(any(), any());
    verify(userTaskManagementService).getTaskById(stepId, userMetadata);
  }

  @Test
  void getStepById_shouldThrowException_whenPollingReturnsNull() {
    // Given
    var applicationId = "app-123";
    var stepId = "task-456";

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    // First call throws exception, polling also returns null
    when(userTaskManagementService.getTaskById(stepId, userMetadata))
        .thenThrow(new UserTaskNotExistsException(stepId, "Task not found"));
    when(pollingService.poll(any(), any())).thenReturn(null);

    // When & Then
    assertThatThrownBy(() -> service.getStepById(applicationId, stepId, userMetadata))
        .isInstanceOf(UserTaskNotExistsException.class)
        .hasMessageContaining("Step 'task-456' not found in application 'app-123'");

    verify(pollingService).poll(any(), any());
  }

  @Test
  void getStepById_shouldThrowException_whenPollingReturnsTaskWithNullDefinitionKey() {
    // Given
    var applicationId = "app-123";
    var stepId = "task-456";

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(null);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata))
        .thenThrow(new UserTaskNotExistsException(stepId, "Task not found"));
    when(pollingService.poll(any(), any())).thenReturn(userTask);

    // When & Then
    assertThatThrownBy(() -> service.getStepById(applicationId, stepId, userMetadata))
        .isInstanceOf(UserTaskNotExistsException.class)
        .hasMessageContaining("Step 'task-456' not found in application 'app-123'");

    verify(pollingService).poll(any(), any());
  }

  @Test
  void getStepById_shouldNotPoll_whenInitialGetSucceeds() {
    // Given
    var applicationId = "app-123";
    var stepId = "task-456";
    var taskDefinitionKey = "step-def-789";

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(taskDefinitionKey);

    var expectedStep = mock(ApplicationStepInfo.class);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata)).thenReturn(userTask);
    when(stepsService.get(applicationId, taskDefinitionKey)).thenReturn(Optional.of(expectedStep));

    // When
    var result = service.getStepById(applicationId, stepId, userMetadata);

    // Then
    assertThat(result).isEqualTo(expectedStep);
    verify(userTaskManagementService).getTaskById(stepId, userMetadata);
    verify(pollingService, never()).poll(any(), any());
  }

  // ==================== getStepById() Form Variables Tests ====================

  @Test
  void getStepById_shouldPutUserTaskFormVariablesToEvalContext() {
    var applicationId = "app-123";
    var stepId = "task-456";
    var taskDefinitionKey = "step-def-789";
    Map<String, Object> formVariables = Map.of("var1", "value1", "var2", Map.of("nested", 1));

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(taskDefinitionKey);
    userTask.setFormVariables(formVariables);

    var storedForm = ApplicationStepInfo.Form.builder()
        .key("form-key")
        .token("token")
        .language("en")
        .data(Map.of("field", "value"))
        .evalContext(Map.of("var1", "stale", "otherKey", "kept"))
        .build();
    var storedStep = new ApplicationStepInfo(stepId, ApplicationStepInfo.StepType.FORM_SUBMISSION,
        ApplicationStepInfo.Status.PENDING, storedForm, Map.of("detail", "value"));

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata)).thenReturn(userTask);
    when(stepsService.get(applicationId, taskDefinitionKey)).thenReturn(Optional.of(storedStep));

    var result = service.getStepById(applicationId, stepId, userMetadata);

    assertThat(result.id()).isEqualTo(stepId);
    assertThat(result.type()).isEqualTo(ApplicationStepInfo.StepType.FORM_SUBMISSION);
    assertThat(result.status()).isEqualTo(ApplicationStepInfo.Status.PENDING);
    assertThat(result.details()).isEqualTo(Map.of("detail", "value"));
    assertThat(result.form().getKey()).isEqualTo("form-key");
    assertThat(result.form().getToken()).isEqualTo("token");
    assertThat(result.form().getLanguage()).isEqualTo("en");
    assertThat(result.form().getData()).isEqualTo(Map.of("field", "value"));
    assertThat(result.form().getEvalContext())
        .isEqualTo(Map.of("var1", "value1", "var2", Map.of("nested", 1), "otherKey", "kept"));
  }

  @Test
  void getStepById_shouldPutUserTaskFormVariablesToEvalContext_whenStoredEvalContextIsNull() {
    var applicationId = "app-123";
    var stepId = "task-456";
    var taskDefinitionKey = "step-def-789";
    Map<String, Object> formVariables = Map.of("var1", "value1");

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(taskDefinitionKey);
    userTask.setFormVariables(formVariables);

    var storedForm = ApplicationStepInfo.Form.builder().key("form-key").build();
    var storedStep = new ApplicationStepInfo(stepId, ApplicationStepInfo.StepType.FORM_SUBMISSION,
        ApplicationStepInfo.Status.PENDING, storedForm, null);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata)).thenReturn(userTask);
    when(stepsService.get(applicationId, taskDefinitionKey)).thenReturn(Optional.of(storedStep));

    var result = service.getStepById(applicationId, stepId, userMetadata);

    assertThat(result.form().getEvalContext()).isEqualTo(formVariables);
  }

  @Test
  void getStepById_shouldKeepStoredStep_whenUserTaskFormVariablesAreEmpty() {
    // Given
    var applicationId = "app-123";
    var stepId = "task-456";
    var taskDefinitionKey = "step-def-789";

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(taskDefinitionKey);
    userTask.setFormVariables(Map.of());

    var storedForm = ApplicationStepInfo.Form.builder()
        .key("form-key")
        .evalContext(Map.of("var1", "stored"))
        .build();
    var storedStep = new ApplicationStepInfo(stepId, ApplicationStepInfo.StepType.FORM_SUBMISSION,
        ApplicationStepInfo.Status.PENDING, storedForm, null);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata)).thenReturn(userTask);
    when(stepsService.get(applicationId, taskDefinitionKey)).thenReturn(Optional.of(storedStep));

    var result = service.getStepById(applicationId, stepId, userMetadata);

    assertThat(result).isSameAs(storedStep);
  }

  @Test
  void getStepById_shouldKeepStoredStep_whenStepHasNoForm() {
    var applicationId = "app-123";
    var stepId = "task-456";
    var taskDefinitionKey = "step-def-789";

    var userTask = new UserTaskWithDataResponse();
    userTask.setTaskDefinitionKey(taskDefinitionKey);
    userTask.setFormVariables(Map.of("var1", "value1"));

    var storedStep = new ApplicationStepInfo(stepId, ApplicationStepInfo.StepType.SIMA,
        ApplicationStepInfo.Status.PENDING, null, null);

    when(applicationContextService.steps()).thenReturn(stepsService);
    when(stepsService.get(applicationId, stepId)).thenReturn(Optional.empty());
    when(userTaskManagementService.getTaskById(stepId, userMetadata)).thenReturn(userTask);
    when(stepsService.get(applicationId, taskDefinitionKey)).thenReturn(Optional.of(storedStep));

    var result = service.getStepById(applicationId, stepId, userMetadata);

    assertThat(result).isSameAs(storedStep);
  }

  // ==================== Helper Methods ====================

  private Map<String, Object> createStepsMap(ApplicationStepInfo.Status status) {
    var stepInfo = mock(ApplicationStepInfo.class);
    lenient().when(stepInfo.status()).thenReturn(status);

    return Map.of(
        "step1", stepInfo,
        "step2", stepInfo
    );
  }
}
