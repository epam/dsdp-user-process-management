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

package com.epam.digital.data.platform.bpmgateway.controller;

import com.epam.digital.data.platform.bpmgateway.mapper.DigitalServiceMapper;
import com.epam.digital.data.platform.bpmgateway.model.ApplicationResponse;
import com.epam.digital.data.platform.bpmgateway.model.CompletedStep;
import com.epam.digital.data.platform.bpmgateway.service.ApplicationStepService;
import com.epam.digital.data.platform.model.ApplicationStepInfo;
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

import static com.epam.digital.data.platform.model.ApplicationStepInfo.Status.PENDING;
import static com.epam.digital.data.platform.model.ApplicationStepInfo.StepType.FORM_SUBMISSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SignCitizenFormControllerTest {

  private static final String APPLICATION_ID = "process-instance-id";
  private static final String STEP_ID = "step-id";

  @Mock
  private ApplicationStepService applicationStepService;

  @Spy
  private DigitalServiceMapper mapper = Mappers.getMapper(DigitalServiceMapper.class);

  @Mock
  private Authentication authentication;

  @Mock
  private HttpHeaders httpHeaders;

  @InjectMocks
  private SignCitizenFormController signCitizenFormController;

  private FormDataDto formData;
  private Map<String, Object> steps;
  private ApplicationResponse applicationResponse;

  @BeforeEach
  void setUp() {
    formData = new FormDataDto();
    var data = new LinkedHashMap<String, Object>();
    data.put("test", "value");
    data.put("signature", "opaque-signature");
    formData.setData(data);

    ApplicationStepInfo stepInfo = new ApplicationStepInfo("id", FORM_SUBMISSION, PENDING, null, Map.of());
    steps = Map.of(stepInfo.id(), stepInfo);

    applicationResponse = new ApplicationResponse(
        new ApplicationResponse.Application(
            APPLICATION_ID, ApplicationResponse.Application.Status.IN_PROGRESS, List.of(
            new ApplicationResponse.Application.Step("id", FORM_SUBMISSION.name().toLowerCase(), PENDING)
        ), null, null)
    );

    lenient().when(authentication.getName()).thenReturn("test-user");
  }

  @Test
  @DisplayName("Should sign and submit citizen form successfully")
  void signCitizenForm_ValidInput_Success() {
    // Given
    CompletedStep completedStep = new CompletedStep(APPLICATION_ID, false, null);

    when(applicationStepService.signCitizenForm(eq(APPLICATION_ID), eq(STEP_ID), eq(formData), any()))
        .thenReturn(completedStep);
    when(applicationStepService.pollForPendingSteps(APPLICATION_ID, completedStep)).thenReturn(steps);

    // When
    ApplicationResponse result = signCitizenFormController.signCitizenForm(APPLICATION_ID,
        STEP_ID, formData, httpHeaders, authentication);

    // Then
    assertThat(result).isEqualTo(applicationResponse);
    verify(mapper).toUserMetadata(authentication, List.of());
    verify(mapper).toApplicationResponse(completedStep, steps.values());
  }

  @Test
  @DisplayName("Should sign and submit citizen form when application completes")
  void signCitizenForm_ApplicationCompleted_Success() {
    // Given
    CompletedStep completedStep = new CompletedStep(APPLICATION_ID, true, null);

    when(applicationStepService.signCitizenForm(eq(APPLICATION_ID), eq(STEP_ID), eq(formData), any()))
        .thenReturn(completedStep);
    when(applicationStepService.getSteps(APPLICATION_ID)).thenReturn(Map.of());

    // When
    ApplicationResponse result = signCitizenFormController.signCitizenForm(APPLICATION_ID,
        STEP_ID, formData, httpHeaders, authentication);

    // Then
    var expected = new ApplicationResponse(
        new ApplicationResponse.Application(
            APPLICATION_ID, ApplicationResponse.Application.Status.COMPLETED, List.of(), null, null)
    );
    assertThat(result).isEqualTo(expected);
  }
}
