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
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskLightweightResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.UserTaskWithDataResponse;
import com.epam.digital.data.platform.bpmgateway.remote.DigitalSignatureRemoteService;
import com.epam.digital.data.platform.bpmgateway.remote.UserTaskRemoteService;
import com.epam.digital.data.platform.bpmgateway.util.UserLanguageUtil;
import com.epam.digital.data.platform.bpms.client.exception.TaskNotFoundException;
import com.epam.digital.data.platform.dso.api.dto.Subject;
import com.epam.digital.data.platform.integration.formprovider.dto.FormDataValidationDto;
import com.epam.digital.data.platform.model.ApplicationStepInfo;
import com.epam.digital.data.platform.starter.errorhandling.exception.ValidationException;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import com.epam.digital.data.platform.starter.validation.service.FormValidationService;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import com.epam.digital.data.platform.storage.form.exception.FormDataRepositoryCommunicationException;
import com.epam.digital.data.platform.storage.context.service.ApplicationContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Represents a service that contains methods for working with user tasks.
 * <p>
 * Implements such business functions:
 * <li>{@link UserTaskManagementService#getTasks(String, Pageable, Authentication) get tasks for
 * process instance}</li>
 * <li>{@link UserTaskManagementService#countTasks(Authentication) count all user tasks}</li>
 * <li>{@link UserTaskManagementService#claimTaskById(String, Authentication) claim user task by
 * current user}</li>
 * <li>{@link UserTaskManagementService#getTaskById(String, Authentication) get one task by
 * id}</li>
 * <li>{@link UserTaskManagementService#completeTaskById(String, FormDataDto, UserMetadata)
 * complete non signable task}</li>
 * <li>{@link UserTaskManagementService#signOfficerForm(String, FormDataDto, UserMetadata)
 * complete signable task with officer signature validation}</li>
 * <li>{@link UserTaskManagementService#signCitizenForm(String, FormDataDto, UserMetadata)
 * complete signable task with citizen signature validation}</li>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserTaskManagementService {

  private static final LinkedHashMap<String, Object> EMPTY_FORM_DATA = new LinkedHashMap<>();
  private static final String USER_TASKS_FOUND_LOG = "Found {} user tasks";

  private final UserTaskRemoteService userTaskRemoteService;
  private final DigitalSignatureRemoteService digitalSignatureRemoteService;
  private final ApplicationContextService applicationContextService;
  private final FormValidationService formValidationService;
  private final UserLanguageUtil userLanguageUtil;
  private final TokenParser tokenParser;

  /**
   * Getting a list of user task entities of particular process instance (if process instance isn't
   * present then gets all user tasks)
   *
   * @param processInstanceId process instance identifier (nullable)
   * @param page              specifies the index of the first result, the maximum number of results
   *                          and result sorting criteria and order
   * @param authentication    authentication object of current authenticated user
   * @return the list of user tasks
   */
  @NonNull
  public List<UserTaskResponse> getTasks(@Nullable String processInstanceId, @NonNull Pageable page,
                                         @NonNull Authentication authentication) {
    log.info("Getting unfinished user tasks for process instance {}. Parameters: {}",
        processInstanceId, page);

    var tasks = userTaskRemoteService.getUserTasks(processInstanceId, authentication.getName(),
        page);
    log.trace("Found user tasks - {}", tasks);

    log.info(USER_TASKS_FOUND_LOG, tasks.size());
    return tasks;
  }

  /**
   * Getting list of lightweight user task entities of particular root process instance (if root
   * process instance isn't present then gets all user tasks). It supports tasks from sub processes
   * related to provide root process instance id.
   *
   * @param rootProcessInstanceId root process instance identifier (nullable)
   * @param page                  specifies the index of the first result, the maximum number of
   *                              results and result sorting criteria and order
   * @param authentication        authentication object of current authenticated user
   * @return the list of user tasks
   */
  @NonNull
  public List<UserTaskLightweightResponse> getLightweightTasks(
      @Nullable String rootProcessInstanceId,
      @NonNull Pageable page, @NonNull Authentication authentication) {
    log.info("Getting unfinished lightweight user tasks for root process instance {}. "
        + "Parameters: {}", rootProcessInstanceId, page);

    var tasks = userTaskRemoteService.getLightweightUserTasks(rootProcessInstanceId,
        authentication.getName(), page);
    log.trace("Found lightweight user tasks - {}", tasks);

    log.info(USER_TASKS_FOUND_LOG, tasks.size());
    return tasks;
  }

  /**
   * Getting the number of user tasks
   *
   * @param authentication authentication object of current authenticated user
   * @return dto with the count of tasks
   */
  @NonNull
  public CountResponse countTasks(@NonNull Authentication authentication) {
    log.info("Getting unfinished user task count");

    var result = userTaskRemoteService.countUserTasks(authentication.getName());

    log.info("Getting unfinished user task count finished - {}", result.getCount());
    return result;
  }

  /**
   * Claiming user task by id with current user
   *
   * @param taskId         task identifier
   * @param authentication authentication object of current authenticated user
   * @throws UserTaskNotExistsOrCompletedException if the task not found (it never existed or
   *                                               already completed)
   * @throws UserTaskAlreadyAssignedException      if the task already assigned to other user
   */
  public void claimTaskById(@NonNull String taskId, @NonNull Authentication authentication) {
    log.info("Claiming task with id {}", taskId);

    var userTask = getUserTaskOrThrowTaskNotExistsOrCompletedException(taskId);
    log.trace("User task {} was found. {}", taskId, userTask);

    var currentUserName = authentication.getName();
    throwExceptionIfUserTaskIsAssignedToDifferentUser(userTask, currentUserName);
    log.trace("Verified that user task {} is not assigned to different user", taskId);

    userTaskRemoteService.assignUserTask(taskId, currentUserName);
    log.info("Task {} was claimed", taskId);
  }

  /**
   * Getting user task entity by id with form data pre-population if a task's assigned to the current
   * user
   *
   * @param taskId         task identifier
   * @param authentication authentication object of current authenticated user
   * @return the user task entity with form data pre-population
   * @throws UserTaskNotExistsException     if a user task wasn't found
   * @throws UserTaskAuthorizationException if a task is assigned to another user
   */
  @NonNull
  public UserTaskWithDataResponse getTaskById(@NonNull String taskId,
                                              @NonNull Authentication authentication) {
    return getTaskById(taskId, authentication.getName());
  }

  /**
   * Getting user task entity by id with form data pre-population if a task's assigned to the current
   * user
   *
   * @param taskId       task identifier
   * @param userMetadata metadata of the current authenticated user
   * @return the user task entity with form data pre-population
   * @throws UserTaskNotExistsException     if a user task wasn't found
   * @throws UserTaskAuthorizationException if a task is assigned to another user
   */
  @NonNull
  public UserTaskWithDataResponse getTaskById(@NonNull String taskId,
                                              @NonNull UserMetadata userMetadata) {
    return getTaskById(taskId, userMetadata.getUserName());
  }

  /**
   * Completing a user task by id with no signature verification
   *
   * @param taskId       task identifier
   * @param formData     data to save to the ceph
   * @param userMetadata metadata of current user
   * @return {@link CompletedTaskResponse}
   * @see UserTaskManagementService#completeTask(String, FormDataDto, UserMetadata,
   * SignatureVerifier) Task completion method itself
   */
  public CompletedTaskResponse completeTaskById(@NonNull String taskId,
                                                @NonNull FormDataDto formData, @NonNull UserMetadata userMetadata) {
    log.info("Completing user task with id {}", taskId);

    var result = completeTask(taskId, formData, userMetadata,
        SignatureVerifier.NO_SIGNATURE_VERIFICATION);

    log.info("Task {} is completed", taskId);
    return result;
  }

  /**
   * Completing user task by id with officer signature verification
   *
   * @param taskId       task identifier
   * @param formData     data to save to the ceph
   * @param userMetadata metadata of current user
   * @return {@link CompletedTaskResponse}
   * @see UserTaskManagementService#completeTask(String, FormDataDto, UserMetadata,
   * SignatureVerifier) Task completion method itself
   */
  public CompletedTaskResponse signOfficerForm(@NonNull String taskId,
                                               @NonNull FormDataDto formData,
                                               @NonNull UserMetadata userMetadata) {
    log.info("Completing signable officer task with id {}", taskId);

    var result = completeTask(taskId, formData, userMetadata,
        (taskDto, data) -> digitalSignatureRemoteService.verifyOfficerFormData(data));

    log.info("Signable officer task {} is completed", taskId);
    return result;
  }

  /**
   * Completing user task by id with citizen signature verification
   *
   * @param taskId       task identifier
   * @param formData     data to save to the ceph
   * @param userMetadata metadata of current user
   * @return {@link CompletedTaskResponse}
   * @see UserTaskManagementService#completeTask(String, FormDataDto, UserMetadata,
   * SignatureVerifier) Task completion method itself
   */
  public CompletedTaskResponse signCitizenForm(@NonNull String taskId,
                                               @NonNull FormDataDto formData,
                                               @NonNull UserMetadata userMetadata) {
    log.info("Completing signable citizen task with id {}", taskId);

    var result = completeTask(taskId, formData, userMetadata,
        digitalSignatureRemoteService::verifyCitizenFormData);

    log.info("Signable citizen task {} is completed", taskId);
    return result;
  }

  /**
   * Saving form data without task completing
   *
   * @param taskId       task identifier
   * @param formData     data to save to the storage
   * @param userMetadata metadata of current user
   * @see UserTaskManagementService#saveFormDataToStorage(String, FormDataDto, UserMetadata,
   * SignatureVerifier) Form data saving method itself
   */
  public void saveFormData(@NonNull String taskId,
                           @NonNull FormDataDto formData,
                           @NonNull UserMetadata userMetadata) {
    log.info("Saving form data for task with id {}", taskId);

    saveFormDataToStorage(taskId, formData, userMetadata,
        SignatureVerifier.NO_SIGNATURE_VERIFICATION);

    log.info("Form data for task with id {} is saved", taskId);
  }

  /**
   * Base method that completes user task completion.
   * <p>
   * Performs:
   * <ol>
   * <li>Finds user task by id</li>
   * <li>Verifies if user task is assigned to current user</li>
   * <li>Validates user task form data</li>
   * <li>Verifies signature by input signature verifier</li>
   * <li>Saves form data to form data storage</li>
   * <li>Completes the user task in Camunda</li>
   * </ol>
   *
   * @param taskId            task identifier
   * @param formData          data to save to the ceph
   * @param userMetadata      metadata of current user
   * @param signatureVerifier object that performs signature verification
   * @return {@link CompletedTaskResponse}
   * @throws UserTaskNotExistsException     if user task wasn't found
   * @throws UserTaskAuthorizationException if task is assigned to other user
   * @throws ValidationException            if form data hasn't passed the validation
   */
  private CompletedTaskResponse completeTask(String taskId, FormDataDto formData,
                                             UserMetadata userMetadata, SignatureVerifier signatureVerifier) {
    log.debug("Completing user task {}", taskId);

    saveFormDataToStorage(taskId, formData, userMetadata, signatureVerifier);
    var result = userTaskRemoteService.completeTaskById(taskId);

    log.debug("User task {} successfully completed", taskId);
    return result;
  }

  private void saveFormDataToStorage(String taskId, FormDataDto formData,
                                     UserMetadata userMetadata, SignatureVerifier signatureVerifier) {
    var taskDto = getUserTaskOrThrowTaskNotExistsException(taskId);
    log.trace("User task {} was found", taskId);

    var currentUserName = SecurityContextHolder.getContext().getAuthentication().getName();
    throwExceptionIfUserTaskIsNotAssignedToCurrentUser(taskDto, currentUserName);
    log.trace("Verified that user task {} is assigned to {}", taskDto.getId(), currentUserName);

    validateFormData(taskDto, formData);
    log.trace("Form data has passed the validation");

    signatureVerifier.accept(taskDto.getSignatureValidationPack(), formData);
    log.trace("Form data has passed the signature verification if there was any");

    JwtClaimsDto jwtClaimsDto = tokenParser.parseClaims(userMetadata.getAccessToken());
    String tokenAsJson = tokenParser.serializeClaims(jwtClaimsDto);

    var form = ApplicationStepInfo.Form.builder()
        .token(tokenAsJson)
        .key(taskDto.getFormKey())
        .language(getPreferredLanguage(userMetadata))
        .data(formData.getData())
        .build();
    var step = new ApplicationStepInfo(
        taskDto.getId(),
        ApplicationStepInfo.StepType.FORM_SUBMISSION,
        ApplicationStepInfo.Status.PENDING,
        form,
        null
    );
    applicationContextService.steps().put(taskDto.getRootProcessInstanceId(), taskDto.getTaskDefinitionKey(), step);
    log.trace("Form data is saved");
  }

  private void throwExceptionIfUserTaskIsNotAssignedToCurrentUser(
      UserTaskWithDataResponse taskDto,
      String currentUserName) {
    var assignee = taskDto.getAssignee();

    log.debug("Checking if user task {} assignee {} is equal to current user {}",
        taskDto.getId(), assignee, currentUserName);
    if (Objects.isNull(assignee) || !assignee.equals(currentUserName)) {
      var message = String.format(
          "The user with username %s does not have permission on resource Task with id %s",
          currentUserName, taskDto.getId());
      throw new UserTaskAuthorizationException(message, taskDto.getId());
    }
  }

  private UserTaskWithDataResponse getUserTaskOrThrowTaskNotExistsOrCompletedException(
      String taskId) {
    try {
      return userTaskRemoteService.getUserTaskById(taskId);
    } catch (TaskNotFoundException ex) {
      throw new UserTaskNotExistsOrCompletedException(ex);
    }
  }

  private UserTaskWithDataResponse getUserTaskOrThrowTaskNotExistsException(String taskId) {
    try {
      return userTaskRemoteService.getUserTaskById(taskId);
    } catch (TaskNotFoundException ex) {
      log.info("Task with id {} not found: {}", taskId, ex.getMessage());
      throw new UserTaskNotExistsException(taskId, ex.getMessage());
    }
  }

  private void throwExceptionIfUserTaskIsAssignedToDifferentUser(
      UserTaskWithDataResponse userTask, String currentUserName) {
    var taskAssignee = userTask.getAssignee();

    log.debug("Checking if user task {} assignee {} is empty or not equals to current user {}",
        userTask.getId(), taskAssignee, currentUserName);
    if (StringUtils.isNotEmpty(taskAssignee) && !taskAssignee.equals(currentUserName)) {
      throw new UserTaskAlreadyAssignedException(userTask.getName(), "Task already assigned");
    }
  }

  private void validateFormData(UserTaskWithDataResponse taskDto, FormDataDto formDataDto) {
    if (formDataDto.getData() != null && StringUtils.isNotBlank(
        (String) formDataDto.getData().get("_action_code"))) {
      return;
    }
    var formValidationDto =
        FormDataValidationDto.builder()
            .data(formDataDto.getData())
            .processInstanceId(taskDto.getProcessInstanceId())
            .build();
    var validationResult =
        formValidationService.validateForm(taskDto.getFormKey(), formValidationDto,
            taskDto.getRootProcessInstanceId());
    if (!validationResult.isValid()) {
      throw new ValidationException(validationResult.getError());
    }
  }

  private Optional<ApplicationStepInfo> getFormData(String taskDefinitionKey,
                                                    String processInstanceId) {
    try {
      return applicationContextService.steps().get(processInstanceId, taskDefinitionKey);
    } catch (FormDataRepositoryCommunicationException ex) {
      log.warn("Couldn't get form data by task definition {} and process instance id {} from ceph",
          taskDefinitionKey, processInstanceId, ex);
      return Optional.empty();
    }
  }

  private String getPreferredLanguage(UserMetadata userMetadata) {
    return userLanguageUtil.findPreferredLanguage(userMetadata.getPreferredLanguages());
  }

  @NonNull
  private UserTaskWithDataResponse getTaskById(@NonNull String taskId, @NonNull String userName) {
    log.info("Getting unfinished user task by id {}", taskId);

    var userTaskDto = getUserTaskOrThrowTaskNotExistsException(taskId);
    log.trace("Task was found in bpms {}", userTaskDto);

    throwExceptionIfUserTaskIsNotAssignedToCurrentUser(userTaskDto, userName);

    var taskDefinitionKey = userTaskDto.getTaskDefinitionKey();
    var processInstanceId = userTaskDto.getProcessInstanceId();
    var data = getFormData(taskDefinitionKey, processInstanceId);
    log.trace("Form data pre-population is found");

    userTaskDto.setData(data.map(d -> d.form().getData()).orElse(EMPTY_FORM_DATA));
    log.info("Unfinished user task by id {} is found", taskId);
    return userTaskDto;
  }

  @FunctionalInterface
  private interface SignatureVerifier extends BiConsumer<Set<Subject>, FormDataDto> {

    SignatureVerifier NO_SIGNATURE_VERIFICATION = (subjects, formData) -> {
    };
  }
}
