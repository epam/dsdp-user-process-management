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

import com.epam.digital.data.platform.bpmgateway.audit.annotation.AuditableController;
import com.epam.digital.data.platform.bpmgateway.audit.model.AuditAction;
import com.epam.digital.data.platform.bpmgateway.controller.swagger.OpenApiConfig;
import com.epam.digital.data.platform.bpmgateway.mapper.DigitalServiceMapper;
import com.epam.digital.data.platform.bpmgateway.model.ApplicationResponse;
import com.epam.digital.data.platform.bpmgateway.service.ApplicationStepService;
import com.epam.digital.data.platform.starter.errorhandling.dto.ValidationErrorDto;
import com.epam.digital.data.platform.starter.security.annotation.PreAuthorizeAnySystemRole;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
@PreAuthorizeAnySystemRole
@RequestMapping("/user-process-management/api/v1alpha")
@Tag(description = "Digital service management Rest API", name = "Digital Service")
@ConditionalOnProperty(prefix = "drdp", name = "enabled", havingValue = "true")
@Slf4j
public class SignCitizenFormController {

  private final ApplicationStepService applicationStepService;
  private final DigitalServiceMapper mapper;

  @AuditableController(action = AuditAction.SIGN_CITIZEN_FORM)
  @PostMapping("/applications/{applicationId}/steps/{stepId}/submit-with-sign")
  @Operation(
      security = @SecurityRequirement(name = OpenApiConfig.ACCESS_TOKEN_SECURITY_SCHEME),
      summary = "Submit step for digital service with signature verification",
      description = "### Endpoint purpose:\n" +
          "This endpoint allows to submit application step for digital service by id, "
          + "verifying the provided signature against the step's signature validation pack "
          + "(supports INDIVIDUAL, ENTREPRENEUR and LEGAL signer subjects) before completing it.",
      requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
          content = @Content(
              schema = @Schema(implementation = FormDataDto.class),
              examples = {
                  @ExampleObject(value = """
                      {
                        "data": {
                          "licenseType": "B",
                          "age": 34
                        },
                        "signature": "<opaque signature string>"
                      }""")
              }
          )
      ),
      responses = {
          @ApiResponse(
              description = "Step successfully signed, submitted and application status updated",
              responseCode = "200",
              content = @Content(schema = @Schema(implementation = ApplicationResponse.class),
                  mediaType = MediaType.APPLICATION_JSON_VALUE,
                  examples = {
                      @ExampleObject(value = """
                          {
                            "application": {
                              "id": "d81fd894-6842-11ee-b71c-0a580a811836",
                              "status": "completed",
                              "steps": [
                                {
                                  "id": "d81fd894-6842-11ee-b71c-0a580a811838",
                                  "type": "asan_imza"
                                }
                              ]
                            }
                          }""")
                  })),
          @ApiResponse(
              responseCode = "401",
              description = "Unauthorized",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          ),
          @ApiResponse(
              description = "Signature verification or form validation failed",
              responseCode = "422",
              content = @Content(schema = @Schema(implementation = ValidationErrorDto.class))),
          @ApiResponse(
              responseCode = "500",
              description = "Internal server error",
              content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE)
          )
      }
  )
  public ApplicationResponse signCitizenForm(
      @PathVariable String applicationId,
      @PathVariable String stepId,
      @RequestBody FormDataDto formDataDto,
      @RequestHeader HttpHeaders httpHeaders,
      Authentication authentication) {
    var userMetadata = mapper.toUserMetadata(authentication, httpHeaders.getAcceptLanguageAsLocales());
    var completedStep = applicationStepService.signCitizenForm(applicationId, stepId, formDataDto, userMetadata);

    var steps = completedStep.isEnded()
        ? applicationStepService.getSteps(applicationId)
        : applicationStepService.pollForPendingSteps(applicationId, completedStep);

    var result = mapper.toApplicationResponse(completedStep, steps.values());
    log.info("Step signed and submitted: stepId={}, applicationStatus={}, pendingSteps={}", stepId, result.application().status(), result.application().steps().size());
    return result;
  }
}
