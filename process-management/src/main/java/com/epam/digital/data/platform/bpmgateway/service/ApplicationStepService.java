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
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskWithDataResponse;
import com.epam.digital.data.platform.bpmgateway.remote.SignatureFileValidationRemoteService;
import com.epam.digital.data.platform.model.ApplicationStepInfo;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.epam.digital.data.platform.storage.context.service.ApplicationContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Service for managing application steps and their lifecycle.
 * <p>
 * This service provides functionality for:
 * <ul>
 *   <li>Retrieving application steps and step information</li>
 *   <li>Submitting and completing steps with validation</li>
 *   <li>Validating signature files for signature upload steps</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationStepService {

  private static final String ACTION_CODE_FIELD = "_action_code";
  private static final String SIGNATURE_FILE_FIELD = "signatureFile";
  private static final String FILE_ID_FIELD = "id";
  public static final String POLL_INITIAL_DELAY_VARIABLE = "_meta_pollInitialDelay";
  public static final String POLL_MAX_DELAY_VARIABLE = "_meta_pollMaxDelay";

  private final ApplicationContextService applicationContextService;
  private final UserTaskManagementService userTaskManagementService;
  private final SignatureFileValidationRemoteService signatureFileValidationRemoteService;
  private final PollingService pollingService;
  private final ApplicationStepMapper mapper;

  /**
   * Submits and completes an application step with signature validation.
   * <p>
   * This method performs the following:
   * <ol>
   *   <li>Validates a signature file if the step requires it</li>
   *   <li>Completes the user task associated with the step</li>
   *   <li>Returns completed step information</li>
   * </ol>
   *
   * @param applicationId the unique identifier of the application
   * @param stepId        the unique identifier of the step to submit
   * @param formDataDto   the form data containing step information and attachments
   * @param userMetadata  the metadata of the user performing the action
   * @return completed step information
   * @throws IllegalArgumentException   if signature file validation fails
   * @throws UserTaskNotExistsException if the step or user task doesn't exist
   */
  public CompletedStep submitStep(String applicationId, String stepId, FormDataDto formDataDto,
                                  UserMetadata userMetadata) {
    validateSignatureFile(applicationId, stepId, formDataDto, userMetadata);

    var completedTaskResponse = userTaskManagementService.completeTaskById(stepId, formDataDto, userMetadata);
    return mapper.toCompletedStep(completedTaskResponse);
  }

  /**
   * Submits and completes an application step with citizen/business signature
   * verification.
   * <p>
   * Delegates to {@link UserTaskManagementService#signCitizenForm(String, FormDataDto,
   * UserMetadata)}, which verifies {@code formDataDto.getSignature()} against the step's
   * {@code signatureValidationPack} (supports INDIVIDUAL, ENTREPRENEUR and LEGAL signer
   * subjects) before completing the underlying user task.
   *
   * @param applicationId the unique identifier of the application
   * @param stepId        the unique identifier of the step to submit
   * @param formDataDto   the form data together with its signature
   * @param userMetadata  the metadata of the user performing the action
   * @return completed step information
   * @throws UserTaskNotExistsException if the step or user task doesn't exist
   */
  public CompletedStep signCitizenForm(String applicationId, String stepId, FormDataDto formDataDto,
                                       UserMetadata userMetadata) {
    var completedTaskResponse = userTaskManagementService.signCitizenForm(stepId, formDataDto, userMetadata);
    return mapper.toCompletedStep(completedTaskResponse);
  }

  /**
   * Retrieves all steps for a given application.
   *
   * @param applicationId the unique identifier of the application
   * @return a map containing all steps with their identifiers and details
   */
  public Map<String, Object> getSteps(String applicationId) {
    return applicationContextService.steps().getAll(applicationId);
  }

  /**
   * Polls for application steps with configurable delays.
   * <p>
   * This method repeatedly checks for pending steps until either:
   * <ul>
   *   <li>At least one pending step is found</li>
   *   <li>The maximum polling timeout is reached</li>
   * </ul>
   * <p>
   * Polling delays can be customized via variables in the completed step:
   * <ul>
   *   <li>{@value #POLL_INITIAL_DELAY_VARIABLE} - delay between poll attempts</li>
   *   <li>{@value #POLL_MAX_DELAY_VARIABLE} - maximum time to wait for pending steps</li>
   * </ul>
   * If these variables are not present, default configured values are used.
   *
   * @param applicationId the unique identifier of the application
   * @param completedStep optional completed step containing polling configuration variables.
   *                      If null, uses default polling configuration.
   * @return a map containing all steps with their current status
   */
  public Map<String, Object> pollForPendingSteps(String applicationId, @Nullable CompletedStep completedStep) {
    Supplier<Map<String, Object>> getStepsSupplier = () -> getSteps(applicationId);
    Predicate<Map<String, Object>> hasPendingSteps = map -> map.values().stream()
        .filter(ApplicationStepInfo.class::isInstance)
        .map(ApplicationStepInfo.class::cast)
        .anyMatch(step -> ApplicationStepInfo.Status.PENDING.equals(step.status()));

    if (completedStep == null || completedStep.variables() == null) {
      return pollingService.poll(getStepsSupplier, hasPendingSteps);
    }

    return pollingService.poll(getStepsSupplier, hasPendingSteps,
        completedStep.getLongVariable(POLL_INITIAL_DELAY_VARIABLE),
        completedStep.getLongVariable(POLL_MAX_DELAY_VARIABLE));
  }

  /**
   * Retrieves detailed information about a specific step.
   * <p>
   * First attempts to find the step in the application context. If not found,
   * tries to retrieve it from the associated user task.
   *
   * @param applicationId the unique identifier of the application
   * @param stepId        the unique identifier of the step
   * @param userMetadata  the metadata of the user requesting the information
   * @return detailed information about the step
   * @throws UserTaskNotExistsException if the step cannot be found
   */
  public ApplicationStepInfo getStepById(String applicationId, String stepId, UserMetadata userMetadata) {
    Optional<ApplicationStepInfo> step = applicationContextService.steps().get(applicationId, stepId);
    return step.orElseGet(() -> getStepFromUserTask(applicationId, stepId, userMetadata));
  }

  private static UserTaskNotExistsException userTaskNotExistsException(String applicationId, String taskDefinitionKey) {
    return new UserTaskNotExistsException(taskDefinitionKey,
        String.format("Step '%s' not found in application '%s'", taskDefinitionKey, applicationId));
  }

  /**
   * Retrieves step information from the associated user task.
   * <p>
   * Used as a fallback when a step is not found in the application context.
   *
   * @param applicationId the unique identifier of the application
   * @param stepId        the unique identifier of the step (task ID)
   * @param userMetadata  the metadata of the user requesting the information
   * @return step information retrieved from the user task
   * @throws UserTaskNotExistsException if the task or step definition cannot be found
   */
  private ApplicationStepInfo getStepFromUserTask(String applicationId, String stepId, UserMetadata userMetadata) {
    var task = getTaskByIdOrNull(stepId, userMetadata);
    if (task == null) {
      task = pollingService.poll(() -> getTaskByIdOrNull(stepId, userMetadata), Objects::nonNull);
    }

    if (task == null || task.getTaskDefinitionKey() == null) {
      throw userTaskNotExistsException(applicationId, stepId);
    }

    String taskDefinitionKey = task.getTaskDefinitionKey();

    var step = applicationContextService.steps()
        .get(applicationId, taskDefinitionKey)
        .map(ApplicationStepInfo.class::cast)
        .orElseThrow(() -> userTaskNotExistsException(applicationId, taskDefinitionKey));

    var formVariables = task.getFormVariables();
    if (step.form() != null && formVariables != null && !formVariables.isEmpty()) {
      var evalContext = new HashMap<String, Object>();
      if (step.form().getEvalContext() != null) {
        evalContext.putAll(step.form().getEvalContext());
      }
      evalContext.putAll(formVariables);
      step.form().setEvalContext(evalContext);
    }
    return step;
  }

  /**
   * Validates signature file for signature upload steps.
   * <p>
   * Validation is skipped if:
   * <ul>
   *   <li>Form data contains an action code</li>
   *   <li>Step is not a signature upload type</li>
   * </ul>
   *
   * @param applicationId the unique identifier of the application
   * @param stepId        the unique identifier of the step
   * @param formDataDto   the form data containing signature file information
   * @param userMetadata  the metadata of the user performing the action
   * @throws IllegalArgumentException if a signature file is missing or invalid
   */
  private void validateSignatureFile(String applicationId, String stepId, FormDataDto formDataDto,
                                     UserMetadata userMetadata) {
    if (formDataDto.getData() != null && StringUtils.isNotBlank(
        (String) formDataDto.getData().get(ACTION_CODE_FIELD))) {
      return;
    }
    if (!isSignatureUploadStep(applicationId, stepId, userMetadata)) {
      return;
    }

    log.debug("Step is signature_upload type, validating signature file");

    var signatureFileId = extractSignatureFileId(formDataDto);
    signatureFileValidationRemoteService.validateSignatureFile(signatureFileId);
  }

  /**
   * Checks if the step is a signature upload type.
   *
   * @param applicationId the unique identifier of the application
   * @param stepId        the unique identifier of the step
   * @param userMetadata  the metadata of the user requesting the information
   * @return true if the step is of type SIGNATURE_UPLOAD, false otherwise
   */
  private boolean isSignatureUploadStep(String applicationId, String stepId,
                                        UserMetadata userMetadata) {
    var step = getStepById(applicationId, stepId, userMetadata);
    return ApplicationStepInfo.StepType.SIGNATURE_UPLOAD.equals(step.type());
  }

  /**
   * Extracts the signature file ID from form data.
   * <p>
   * Expects the signature file to be in the following structure:
   * <pre>
   * {
   *   "signatureFile": [
   *     { "id": "file-id-123" }
   *   ]
   * }
   * </pre>
   *
   * @param formDataDto the form data containing signature file information
   * @return the ID of the first signature file
   * @throws IllegalArgumentException if a signature file is missing, empty, or malformed
   */
  private String extractSignatureFileId(FormDataDto formDataDto) {
    var data = formDataDto.getData();
    if (data == null || !data.containsKey(SIGNATURE_FILE_FIELD)) {
      throw new IllegalArgumentException("Missing signatureFile in form data");
    }

    var signatureFile = data.get(SIGNATURE_FILE_FIELD);
    if (!(signatureFile instanceof List)) {
      throw new IllegalArgumentException("signatureFile must be a list");
    }

    var signatureFiles = (List<Map<String, Object>>) signatureFile;
    if (signatureFiles.isEmpty()) {
      throw new IllegalArgumentException("signatureFile list is empty");
    }

    var firstFile = signatureFiles.getFirst();
    if (!firstFile.containsKey(FILE_ID_FIELD)) {
      throw new IllegalArgumentException("Missing id in signatureFile");
    }

    return (String) firstFile.get(FILE_ID_FIELD);
  }

  @Nullable
  private UserTaskWithDataResponse getTaskByIdOrNull(String taskId, UserMetadata userMetadata) {
    try {
      return userTaskManagementService.getTaskById(taskId, userMetadata);
    } catch (UserTaskNotExistsException ex) {
      log.debug("Task with id {} not found: {}", taskId, ex.getMessage());
      return null;
    }
  }
}
