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
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.ApplicationNotFoundException;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.mapper.DigitalServiceMapper;
import com.epam.digital.data.platform.bpmgateway.model.ApplicationResponse;
import com.epam.digital.data.platform.bpmgateway.model.CompletedStep;
import com.epam.digital.data.platform.bpmgateway.model.StepResponse;
import com.epam.digital.data.platform.bpmgateway.model.UserMetadata;
import com.epam.digital.data.platform.bpmgateway.model.response.StartProcessInstanceResponse;
import com.epam.digital.data.platform.bpmgateway.service.ApplicationStepService;
import com.epam.digital.data.platform.bpmgateway.service.ProcessDefinitionService;
import com.epam.digital.data.platform.model.ApplicationStepInfo;
import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.epam.digital.data.platform.model.ApplicationStepInfo.Status.PENDING;
import static com.epam.digital.data.platform.model.ApplicationStepInfo.StepType.FORM_SUBMISSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DigitalServiceControllerTest {

  private static final String APPLICATION_ID = "process-instance-id";
  private static final String FOREIGN_APPLICATION_ID = "foreign-process-instance-id";
  private static final String STEP_ID = "step-id";
  private static final String SERVICE_ID = "test-service";

  private static final String USER_ID = "user-123";

  @Mock
  private ApplicationStepService applicationStepService;
  @Mock
  private ProcessDefinitionService processDefinitionService;
  @Mock
  private HistoryProcessService historyProcessService;
  @Mock
  private JwtSecurityContextUtils jwtSecurityContextUtils;

  @Spy
  private DigitalServiceMapper mapper = Mappers.getMapper(DigitalServiceMapper.class);

  @Mock
  private Authentication authentication;
  @Mock
  private HttpHeaders httpHeaders;
  @Mock
  private UserMetadata userMetadata;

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
        ), null, null)
    );
  }

  // ===============================================================================================
  // POST /services/{id}/applications

  @Test
  @DisplayName("Should create application for service with valid input")
  void createApplicationForService_ValidInput_Success() {
    // Given
    when(processDefinitionService.startProcessInstanceWithForm(eq(SERVICE_ID), eq(formData), any()))
      .thenReturn(processInstance);
    when(applicationStepService.pollForPendingSteps(APPLICATION_ID, null)).thenReturn(steps);

    // When
    ApplicationResponse result = digitalServiceController.createApplicationForService(
      SERVICE_ID, formData, httpHeaders, false);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
    verify(mapper).toUserMetadata(httpHeaders);
    verify(processDefinitionService).startProcessInstanceWithForm(eq(SERVICE_ID), eq(formData), any());
    verify(mapper).toApplicationResponse(processInstance, steps.values());
  }

  @Test
  @DisplayName("Should create application with no tasks returned")
  void createApplicationForService_NoTasks_Success() {
    // Given
    processInstance.setEnded(true);

    when(processDefinitionService.startProcessInstanceWithForm(eq(SERVICE_ID), eq(formData), any()))
      .thenReturn(processInstance);
    when(applicationStepService.getSteps(APPLICATION_ID)).thenReturn(Map.of());

    // When
    ApplicationResponse result = digitalServiceController.createApplicationForService(
      SERVICE_ID, formData, httpHeaders, false);

    // Then
    var expected = new ApplicationResponse(
      new ApplicationResponse.Application(
        APPLICATION_ID, ApplicationResponse.Application.Status.COMPLETED, List.of(), null, null)
    );
    assertThat(result).isEqualTo(expected);
  }

  @Test
  @DisplayName("Should return the steps snapshot without polling when skipPolling is true")
  void createApplicationForService_SkipPolling_ReturnsSnapshot() {
    when(processDefinitionService.startProcessInstanceWithForm(eq(SERVICE_ID), eq(formData), any()))
      .thenReturn(processInstance);
    when(applicationStepService.getSteps(APPLICATION_ID)).thenReturn(steps);

    var result = digitalServiceController.createApplicationForService(SERVICE_ID, formData, httpHeaders, true);

    assertThat(result).isEqualTo(applicationResponse);
    verify(applicationStepService, never()).pollForPendingSteps(any(), any());
  }

  @Test
  @DisplayName("Application creation must not require application ownership (nothing exists yet)")
  void createApplicationForService_DoesNotPerformOwnershipCheck() {
    // Given
    when(processDefinitionService.startProcessInstanceWithForm(eq(SERVICE_ID), eq(formData), any()))
      .thenReturn(processInstance);
    when(applicationStepService.pollForPendingSteps(APPLICATION_ID, null)).thenReturn(steps);

    // When
    digitalServiceController.createApplicationForService(SERVICE_ID, formData, httpHeaders, false);

    // Then
    verify(historyProcessService, never()).verifyProcessOwnership(any(), any());
  }

  // ===============================================================================================
  // GET /applications/{applicationId}

  @Test
  @DisplayName("Owner should read own application — active process polls for pending steps")
  void getApplication_Owner_Success() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    var application = activeApplication();

    when(historyProcessService.getProcessByIdAndStartUserId(APPLICATION_ID, USER_ID))
      .thenReturn(application);
    when(applicationStepService.pollForPendingSteps(APPLICATION_ID, null)).thenReturn(steps);

    // When
    ApplicationResponse result =
      digitalServiceController.getApplication(APPLICATION_ID, false);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
    verify(historyProcessService).getProcessByIdAndStartUserId(APPLICATION_ID, USER_ID);
    verify(applicationStepService).pollForPendingSteps(APPLICATION_ID, null);
    verify(applicationStepService, never()).getSteps(any());
    verify(mapper).toApplicationResponse(application, steps.values());
  }

  @Test
  @DisplayName("skipPolling=true must skip polling and return the current steps snapshot immediately")
  void getApplication_SkipPolling_UsesGetStepsWithoutPolling() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    var application = activeApplication();

    when(historyProcessService.getProcessByIdAndStartUserId(APPLICATION_ID, USER_ID))
      .thenReturn(application);
    when(applicationStepService.getSteps(APPLICATION_ID)).thenReturn(steps);

    // When
    ApplicationResponse result =
      digitalServiceController.getApplication(APPLICATION_ID, true);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
    verify(applicationStepService).getSteps(APPLICATION_ID);
    verify(applicationStepService, never()).pollForPendingSteps(any(), any());
  }

  @Test
  @DisplayName("A foreign application must not be read, and no step ids may be returned")
  void getApplication_ForeignApplication_ThrowsBeforeReadingSteps() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();

    when(historyProcessService.getProcessByIdAndStartUserId(FOREIGN_APPLICATION_ID, USER_ID))
      .thenThrow(new ApplicationNotFoundException(FOREIGN_APPLICATION_ID));

    // When / Then
    assertThatThrownBy(
      () -> digitalServiceController.getApplication(FOREIGN_APPLICATION_ID, false))
      .isInstanceOf(ApplicationNotFoundException.class);

    verify(applicationStepService, never()).getSteps(any());
    verify(mapper, never()).toApplicationResponse(any(HistoryProcess.class), any());
  }

  @Test
  @DisplayName("Unknown application id is reported exactly like a foreign one (no existence oracle)")
  void getApplication_UnknownApplication_ThrowsSameException() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();

    when(historyProcessService.getProcessByIdAndStartUserId(APPLICATION_ID, USER_ID))
      .thenThrow(new ApplicationNotFoundException(APPLICATION_ID));

    // When / Then
    assertThatThrownBy(
      () -> digitalServiceController.getApplication(APPLICATION_ID, false))
      .isInstanceOf(ApplicationNotFoundException.class);

    verify(applicationStepService, never()).getSteps(any());
  }

  // ===============================================================================================
  // POST /applications/{applicationId}/steps/{stepId}/submit

  @Test
  @DisplayName("Should submit step for service successfully")
  void submitStepForService_ValidInput_Success() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    CompletedStep completedStep = new CompletedStep(APPLICATION_ID, false, null);

    when(applicationStepService.submitStep(eq(APPLICATION_ID), eq(STEP_ID), eq(formData), any()))
      .thenReturn(completedStep);
    when(applicationStepService.pollForPendingSteps(APPLICATION_ID, completedStep)).thenReturn(steps);

    // When
    ApplicationResponse result = digitalServiceController.submitStepForService(
      APPLICATION_ID, STEP_ID, formData, httpHeaders, authentication, false);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
    verify(mapper).toUserMetadata(authentication, List.of());
    verify(historyProcessService).verifyProcessOwnership(APPLICATION_ID, USER_ID);
    verify(mapper).toApplicationResponse(completedStep, steps.values());
  }

  @Test
  @DisplayName("Should submit step and return the steps snapshot without polling when skipPolling is true")
  void submitStepForService_SkipPolling_ReturnsSnapshot() {
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    CompletedStep completedStep = new CompletedStep(APPLICATION_ID, false, null);
    when(applicationStepService.submitStep(eq(APPLICATION_ID), eq(STEP_ID), eq(formData), any()))
      .thenReturn(completedStep);
    when(applicationStepService.getSteps(APPLICATION_ID)).thenReturn(steps);

    var result = digitalServiceController.submitStepForService(
      APPLICATION_ID, STEP_ID, formData, httpHeaders, authentication, true);

    assertThat(result).isEqualTo(applicationResponse);
    verify(historyProcessService).verifyProcessOwnership(APPLICATION_ID, USER_ID);
    verify(applicationStepService, never()).pollForPendingSteps(any(), any());
  }

  @Test
  @DisplayName("Should return the process poll delays so the client can poll for the next step")
  void submitStepForService_PollDelayVariables_ReturnedInResponse() {
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    CompletedStep completedStep = new CompletedStep(APPLICATION_ID, false, Map.of(
      "_meta_pollInitialDelay", new CompletedStep.Variable("Integer", 2000),
      "_meta_pollMaxDelay", new CompletedStep.Variable("Long", 0L)));
    when(applicationStepService.submitStep(eq(APPLICATION_ID), eq(STEP_ID), eq(formData), any()))
      .thenReturn(completedStep);
    when(applicationStepService.getSteps(APPLICATION_ID)).thenReturn(steps);

    var result = digitalServiceController.submitStepForService(
      APPLICATION_ID, STEP_ID, formData, httpHeaders, authentication, true);

    assertThat(result.application().pollInitialDelay()).isEqualTo(2000L);
    assertThat(result.application().pollMaxDelay()).isZero();
  }

  @Test
  @DisplayName("Submit with a foreign applicationId must fail before completing or reading anything")
  void submitStepForService_ForeignApplication_ThrowsBeforeSubmitting() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    doThrow(new ApplicationNotFoundException(FOREIGN_APPLICATION_ID))
      .when(historyProcessService)
      .verifyProcessOwnership(FOREIGN_APPLICATION_ID, USER_ID);

    // When / Then
    assertThatThrownBy(() -> digitalServiceController.submitStepForService(
      FOREIGN_APPLICATION_ID, STEP_ID, formData, httpHeaders, authentication, false))
      .isInstanceOf(ApplicationNotFoundException.class);

    verify(applicationStepService, never()).submitStep(any(), any(), any(), any());
    verify(applicationStepService, never()).getSteps(any());
    verify(applicationStepService, never()).pollForPendingSteps(any(), any());
  }

  @Test
  @DisplayName("Should submit step when process completes")
  void submitStepForService_ProcessCompleted_Success() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    CompletedStep completedStep = new CompletedStep(APPLICATION_ID, true, null);

    when(applicationStepService.submitStep(eq(APPLICATION_ID), eq(STEP_ID), eq(formData), any()))
      .thenReturn(completedStep);
    when(applicationStepService.getSteps(APPLICATION_ID)).thenReturn(Map.of());

    // When
    ApplicationResponse result = digitalServiceController.submitStepForService(
      APPLICATION_ID, STEP_ID, formData, httpHeaders, authentication, false);

    // Then
    var expected = new ApplicationResponse(
      new ApplicationResponse.Application(
        APPLICATION_ID, ApplicationResponse.Application.Status.COMPLETED, List.of(), null, null)
    );
    assertThat(result).isEqualTo(expected);
  }

  // ===============================================================================================
  // GET /applications/{applicationId}/steps/{stepId}

  @Test
  @DisplayName("Owner should read step info of own application")
  void getStepInfo_Owner_Success() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    doReturn(userMetadata).when(mapper).toUserMetadata(any(Authentication.class), any());
    var step = new ApplicationStepInfo(
      STEP_ID,
      FORM_SUBMISSION,
      PENDING,
      ApplicationStepInfo.Form.builder().build(),
      null
    );
    var expected = new StepResponse(STEP_ID, FORM_SUBMISSION.name().toLowerCase(), PENDING,
      new StepResponse.Form(null, null, null), null);

    when(applicationStepService.getStepById(APPLICATION_ID, STEP_ID, userMetadata))
      .thenReturn(step);

    // When
    StepResponse result =
      digitalServiceController.getStepInfo(APPLICATION_ID, STEP_ID, authentication);

    // Then
    assertThat(result).isEqualTo(expected);
    verify(historyProcessService).verifyProcessOwnership(APPLICATION_ID, USER_ID);
  }

  @Test
  @DisplayName("A step of a foreign application must not be read — no form data may leave")
  void getStepInfo_ForeignApplication_ThrowsBeforeReadingStep() {
    // Given
    doReturn(Optional.of(USER_ID)).when(jwtSecurityContextUtils).getUserName();
    doThrow(new ApplicationNotFoundException(FOREIGN_APPLICATION_ID))
      .when(historyProcessService)
      .verifyProcessOwnership(FOREIGN_APPLICATION_ID, USER_ID);

    // When / Then
    assertThatThrownBy(() -> digitalServiceController.getStepInfo(
      FOREIGN_APPLICATION_ID, STEP_ID, authentication))
      .isInstanceOf(ApplicationNotFoundException.class);

    verify(applicationStepService, never()).getStepById(any(), any(), any());
    verify(mapper, never()).toStepResponse(any());
  }

  private HistoryProcess activeApplication() {
    var process = new HistoryProcess();
    process.setProcessInstanceId(APPLICATION_ID);
    process.setState("ACTIVE");
    return process;
  }
}