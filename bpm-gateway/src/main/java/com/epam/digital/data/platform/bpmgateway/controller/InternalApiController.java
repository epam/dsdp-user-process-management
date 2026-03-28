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

package com.epam.digital.data.platform.bpmgateway.controller;

import com.epam.digital.data.platform.bpmgateway.controller.swagger.OpenApiConfig;
import com.epam.digital.data.platform.storage.form.model.ApplicationStepInfo;
import com.epam.digital.data.platform.storage.form.service.ApplicationContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.NotFoundException;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@RequiredArgsConstructor
@RestController
@RequestMapping("/internal-api")
@Profile({"development", "local", "docker"})
@Tag(description = "Internal API controller for testing purposes", name = "Internal API")
@Slf4j
public class InternalApiController {

  private final ApplicationContextService applicationContextService;

  @PostMapping("/applications/{applicationId}/steps")
  @ResponseStatus(HttpStatus.OK)
  @Operation(security = @SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME))
  public Object addStep(@PathVariable String applicationId, @RequestBody ApplicationStepInfo stepInfo) {
    var id = Objects.requireNonNullElse(stepInfo.id(), UUID.randomUUID().toString());
    var type = Objects.requireNonNull(stepInfo.type());
    var status = Objects.requireNonNullElse(stepInfo.status(), ApplicationStepInfo.Status.PENDING);
    var form = stepInfo.form();
    Map<String, Object> details = Objects.requireNonNullElse(stepInfo.details(), Map.of());

    var applicationInfo = new ApplicationStepInfo(
        id, type, status, form, details
    );

    applicationContextService.steps().put(applicationId, id, applicationInfo);
    return applicationInfo;
  }

  @PatchMapping("/applications/{applicationId}/steps/{stepId}")
  @ResponseStatus(HttpStatus.OK)
  @Operation(security = @SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME))
  public Object updateStep(
      @PathVariable String applicationId,
      @PathVariable String stepId,
      @RequestBody ApplicationStepInfo stepInfo) {
    var optionalStep = applicationContextService.steps().get(applicationId, stepId);

    if (optionalStep.isEmpty()) {
      throw new NotFoundException(String.format("Step %s not found", stepId));
    }

    var existingStep = (ApplicationStepInfo) optionalStep.get();
    var type = Objects.requireNonNullElse(stepInfo.type(), existingStep.type());
    var status = Objects.requireNonNullElse(stepInfo.status(), existingStep.status());
    var form = Objects.requireNonNullElse(stepInfo.form(), existingStep.form());
    Map<String, Object> details = Objects.requireNonNullElse(stepInfo.details(), existingStep.details());

    var applicationInfo = new ApplicationStepInfo(
        stepId, type, status, form, details
    );

    applicationContextService.steps().put(applicationId, stepId, applicationInfo);
    return applicationInfo;
  }
}

