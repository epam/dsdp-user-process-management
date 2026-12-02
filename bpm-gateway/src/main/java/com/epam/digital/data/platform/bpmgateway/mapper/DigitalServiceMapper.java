/*
 * Copyright 2025 EPAM Systems.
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

package com.epam.digital.data.platform.bpmgateway.mapper;

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.model.ApplicationResponse;
import com.epam.digital.data.platform.bpmgateway.model.CompletedStep;
import com.epam.digital.data.platform.bpmgateway.model.StepResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.StartProcessInstanceResponse;
import com.epam.digital.data.platform.bpmgateway.service.ApplicationStepService;
import com.epam.digital.data.platform.model.ApplicationStepInfo;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.springframework.context.annotation.Primary;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

@Primary
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE, imports = ApplicationStepService.class)
public interface DigitalServiceMapper extends RestControllerMapper {

  @Mapping(target = "application", expression =
      "java(toApplication(startProcessInstanceResponse, applicationStepInfos))")
  ApplicationResponse toApplicationResponse(StartProcessInstanceResponse startProcessInstanceResponse,
                                            Collection<Object> applicationStepInfos);

  @Mapping(target = "application", expression =
      "java(toApplication(historyProcess, applicationStepInfos))")
  ApplicationResponse toApplicationResponse(HistoryProcess historyProcess,
                                            Collection<Object> applicationStepInfos);

  @Mapping(target = "application", expression =
      "java(toApplication(completedStep, applicationStepInfos))")
  ApplicationResponse toApplicationResponse(CompletedStep completedStep,
                                            Collection<Object> applicationStepInfos);

  @Mapping(target = "id", source = "startProcessInstanceResponse.id")
  @Mapping(target = "status", expression = "java(toApplicationStatus(startProcessInstanceResponse))")
  @Mapping(target = "steps", expression = "java(toSteps(applicationStepInfos))")
  ApplicationResponse.Application toApplication(StartProcessInstanceResponse startProcessInstanceResponse,
                                                Collection<Object> applicationStepInfos);

  @Mapping(target = "id", source = "historyProcess.processInstanceId")
  @Mapping(target = "status", expression = "java(toApplicationStatus(historyProcess))")
  @Mapping(target = "steps", expression = "java(toSteps(applicationStepInfos))")
  ApplicationResponse.Application toApplication(HistoryProcess historyProcess,
                                                Collection<Object> applicationStepInfos);

  @Mapping(target = "id", source = "completedStep.applicationId")
  @Mapping(target = "status", expression = "java(toApplicationStatus(completedStep))")
  @Mapping(target = "steps", expression = "java(toSteps(applicationStepInfos))")
  @Mapping(target = "pollInitialDelay", expression =
      "java(completedStep.getLongVariable(ApplicationStepService.POLL_INITIAL_DELAY_VARIABLE))")
  @Mapping(target = "pollMaxDelay", expression =
      "java(completedStep.getLongVariable(ApplicationStepService.POLL_MAX_DELAY_VARIABLE))")
  ApplicationResponse.Application toApplication(CompletedStep completedStep,
                                                Collection<Object> applicationStepInfos);

  @Mapping(target = "type", expression = "java(mapStepTypeToString(applicationStepInfo.type()))")
  ApplicationResponse.Application.Step toStep(ApplicationStepInfo applicationStepInfo);

  default List<ApplicationResponse.Application.Step> toSteps(Collection<Object> applicationStepInfos) {
    var result = new ArrayList<ApplicationResponse.Application.Step>();

    if (applicationStepInfos != null) {
      applicationStepInfos.stream()
          .filter(ApplicationStepInfo.class::isInstance)
          .map(ApplicationStepInfo.class::cast)
          .forEach(response -> result.add(toStep(response)));
    }

    return Collections.unmodifiableList(result);
  }

  default ApplicationResponse.Application.Status toApplicationStatus(
      StartProcessInstanceResponse startProcessInstanceResponse) {
    if (startProcessInstanceResponse.isEnded()) {
      return ApplicationResponse.Application.Status.COMPLETED;
    } else {
      return ApplicationResponse.Application.Status.IN_PROGRESS;
    }
  }

  default ApplicationResponse.Application.Status toApplicationStatus(
      CompletedStep completedStep) {
    if (completedStep.isEnded()) {
      return ApplicationResponse.Application.Status.COMPLETED;
    } else {
      return ApplicationResponse.Application.Status.IN_PROGRESS;
    }
  }

  default ApplicationResponse.Application.Status toApplicationStatus(
      HistoryProcess historyProcess) {
    return switch (historyProcess.getState()) {
      case "ACTIVE", "PENDING" -> ApplicationResponse.Application.Status.IN_PROGRESS;
      case "COMPLETED" -> ApplicationResponse.Application.Status.COMPLETED;
      case "SUSPENDED" -> ApplicationResponse.Application.Status.SUSPENDED;
      case "EXTERNALLY_TERMINATED", "INTERNALLY_TERMINATED" -> ApplicationResponse.Application.Status.TERMINATED;
      default -> throw new IllegalStateException("Unexpected value: " + historyProcess.getState());
    };
  }

  @Mapping(target = "type", expression = "java(mapStepTypeToString(applicationStepInfo.type()))")
  StepResponse toStepResponse(ApplicationStepInfo applicationStepInfo);

  default String mapStepTypeToString(ApplicationStepInfo.StepType stepType) {
    return switch (stepType) {
      case ASAN_IMZA -> "asan_imza";
      case SIMA -> "sima-app";
      case FORM_SUBMISSION -> "form_submission";
      case SIGNATURE_UPLOAD -> "signature_upload";
      case PAYMENT -> "payment";
    };
  }
}
