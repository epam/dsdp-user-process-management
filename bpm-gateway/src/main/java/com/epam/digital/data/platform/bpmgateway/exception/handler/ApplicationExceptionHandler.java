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

package com.epam.digital.data.platform.bpmgateway.exception.handler;

import com.epam.digital.data.platform.bpmgateway.audit.annotation.AuditableException;
import com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.ApplicationNotFoundException;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.SortParamWrongFormatException;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.DetailedErrorResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.FieldsValidationErrorDetails;
import com.epam.digital.data.platform.bpmgateway.audit.service.TraceService;
import com.epam.digital.data.platform.bpmgateway.exception.LegalRepresentativeAuthorizationException;
import com.epam.digital.data.platform.bpmgateway.exception.SignatureValidationException;
import com.epam.digital.data.platform.bpmgateway.exception.StartFormException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskAlreadyAssignedException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskAuthorizationException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskNotExistsException;
import com.epam.digital.data.platform.bpmgateway.exception.UserTaskNotExistsOrCompletedException;
import com.epam.digital.data.platform.bpmgateway.i18n.UserTaskManagementMessage;
import com.epam.digital.data.platform.bpms.client.exception.AuthorizationException;
import com.epam.digital.data.platform.starter.errorhandling.BaseRestExceptionHandler;
import com.epam.digital.data.platform.starter.errorhandling.dto.ErrorDetailDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ErrorsListDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.dto.ValidationErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.exception.ResponseCode;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import java.util.Collections;
import java.util.Map;

import static java.util.stream.Collectors.toList;

@Slf4j
@RestControllerAdvice
public class ApplicationExceptionHandler extends BaseRestExceptionHandler {

  private static final String ACCESS_DENIED = "Access denied";
  private static final String SOMETHING_WENT_WRONG = "Something went wrong";
  private static final String RUNTIME_ERROR_OCCURRED = "Runtime error occurred";
  private static final String USER_TASK_ID = "userTaskId";
  private static final String LEGAL_REPRESENTATIVE_REQUIRED = "LEGAL_REPRESENTATIVE_REQUIRED";
  private final RestAuditEventsFacade restAuditEventsFacade;
  private final TraceService traceService;

  public ApplicationExceptionHandler(RestAuditEventsFacade restAuditEventsFacade, TraceService traceService) {
    this.restAuditEventsFacade = restAuditEventsFacade;
    this.traceService = traceService;
  }

  @AuditableException
  @ExceptionHandler(AccessDeniedException.class)
  @Override
  public ResponseEntity<SystemErrorDto> handleAccessDeniedException(
      AccessDeniedException exception) {
    log.error(ACCESS_DENIED, exception);
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(SystemErrorDto.builder()
            .traceId(traceService.getRequestId())
            .code(ResponseCode.FORBIDDEN_OPERATION)
            .message(ACCESS_DENIED)
            .messageKey(ACCESS_DENIED)
            .build());
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      @NonNull MethodArgumentNotValidException exception, @NonNull HttpHeaders headers, @NonNull HttpStatusCode status,
      @NonNull WebRequest request) {
    log.warn("One or more input arguments are not valid", exception);
    DetailedErrorResponse<FieldsValidationErrorDetails> invalidFieldsResponse
        = newDetailedResponse(ResponseCode.VALIDATION_ERROR);

    var generalErrorList = exception.getBindingResult().getFieldErrors();
    var customErrorsDetails = generalErrorList.stream()
        .map(error -> new FieldsValidationErrorDetails.FieldError(error.getRejectedValue(),
            error.getField(), error.getDefaultMessage()))
        .collect(toList());
    invalidFieldsResponse.setDetails(new FieldsValidationErrorDetails(customErrorsDetails));

    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(invalidFieldsResponse);
  }

  @AuditableException
  @ExceptionHandler(AuthorizationException.class)
  public ResponseEntity<SystemErrorDto> handleAuthorizationException(AuthorizationException ex) {
    log.error("User has no permission to access process definition: {}", ex.getMessage());
    var systemErrorDto = SystemErrorDto.builder()
        .traceId(MDC.get(TRACE_ID_KEY))
        .message(ex.getMessage())
        .code(ResponseCode.FORBIDDEN_OPERATION)
        .messageKey("403")
        .build();
    return new ResponseEntity<>(systemErrorDto, HttpStatus.FORBIDDEN);
  }

  @AuditableException
  @ExceptionHandler(Exception.class)
  @Override
  public ResponseEntity<SystemErrorDto> handleException(Exception ex) {
    return super.handleException(ex);
  }

  @AuditableException
  @Override
  public ResponseEntity<SystemErrorDto> handleRuntimeException(RuntimeException ex) {
    log.error(RUNTIME_ERROR_OCCURRED, ex);
    var error = SystemErrorDto.builder()
        .traceId(traceService.getRequestId())
        .code(ResponseCode.RUNTIME_ERROR)
        .message(SOMETHING_WENT_WRONG)
        .messageKey(SOMETHING_WENT_WRONG)
        .build();
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(error);
  }

  @Override
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
      @NonNull HttpMessageNotReadableException exception, @NonNull HttpHeaders headers, @NonNull HttpStatusCode status,
      @NonNull WebRequest request) {

    log.warn("Request body is not readable JSON", exception);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(newDetailedResponse(ResponseCode.CLIENT_ERROR));
  }

  @Override
  protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
      @NonNull HttpMediaTypeNotSupportedException ex, @NonNull HttpHeaders headers, @NonNull HttpStatusCode status,
      @NonNull WebRequest request) {
    log.warn("Payload format is in an unsupported format", ex);
    return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
        .body(newDetailedResponse(ResponseCode.UNSUPPORTED_MEDIA_TYPE));
  }

  @ExceptionHandler(JwtParsingException.class)
  public ResponseEntity<DetailedErrorResponse<Void>> handleJwtParsingException(
      Exception exception) {
    log.error("Access Token is not valid", exception);
    restAuditEventsFacade.auditInvalidAccessToken();
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(newDetailedResponse(ResponseCode.JWT_INVALID));
  }

  @Override
  protected ResponseEntity<Object> handleNoResourceFoundException(
      @NonNull NoResourceFoundException exception, @NonNull HttpHeaders headers, @NonNull HttpStatusCode status,
      @NonNull WebRequest request) {
    log.warn("Page not found", exception);
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(newDetailedResponse(ResponseCode.NOT_FOUND));
  }

  @AuditableException
  @ExceptionHandler(SortParamWrongFormatException.class)
  public ResponseEntity<DetailedErrorResponse<Void>> handleSortParamWrongFormatException(
      SortParamWrongFormatException exception) {
    log.warn("Sort parameter is in wrong format", exception);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(newDetailedResponse(ResponseCode.BAD_REQUEST));
  }

  @AuditableException
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<DetailedErrorResponse<Void>> handleMethodArgumentTypeMismatchException(
      Exception exception) {
    log.warn("Path argument is not valid", exception);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(newDetailedResponse(ResponseCode.METHOD_ARGUMENT_TYPE_MISMATCH));
  }


  /**
   * Catching {@link StartFormException} exception and return response about start form
   * does not exist
   *
   * @param ex caught exception
   * @return response entity with error
   */
  @ExceptionHandler(StartFormException.class)
  public ResponseEntity<SystemErrorDto> handleStartFormException(StartFormException ex) {
    var systemErrorDto = SystemErrorDto.builder()
        .traceId(MDC.get(TRACE_ID_KEY))
        .message(ex.getMessage())
        .code(ResponseCode.BAD_REQUEST)
        .messageKey(String.valueOf(HttpStatus.BAD_REQUEST.value()))
        .build();
    log.warn("Start form does not exist", ex);
    return new ResponseEntity<>(systemErrorDto, HttpStatus.BAD_REQUEST);
  }

  /**
   * Method for catching {@link SignatureValidationException} exception, build
   * {@link ValidationErrorDto} entity and put to response
   *
   * @param ex caught exception
   * @return response entity with error
   */
  @AuditableException
  @ExceptionHandler(SignatureValidationException.class)
  public ResponseEntity<ValidationErrorDto> handleSignatureException(
      SignatureValidationException ex) {
    var errorDto = ex.getErrorDto();
    var validationError = ValidationErrorDto.builder()
        .traceId(MDC.get(TRACE_ID_KEY))
        .code(errorDto.getCode())
        .message(errorDto.getMessage())
        .details(new ErrorsListDto(Collections.singletonList(
            new ErrorDetailDto(errorDto.getMessage(), errorDto.getMessageKey(),
                errorDto.getMessageParameters(), null, null))))
        .build();
    log.error("Signature is not valid", ex);
    return new ResponseEntity<>(validationError, HttpStatus.UNPROCESSABLE_CONTENT);
  }

  /**
   * Catching {@link UserTaskNotExistsException} exception and return response about task not found
   *
   * @param ex caught exception
   * @return response entity
   */
  @ExceptionHandler(UserTaskNotExistsException.class)
  public ResponseEntity<SystemErrorDto> handleUserTaskNotFoundException(
      UserTaskNotExistsException ex) {
    var messageKey = UserTaskManagementMessage.USER_TASK_NOT_EXISTS.getMessageKey();
    var messageParameters = Map.of(USER_TASK_ID, ex.getTaskId());

    var systemErrorDto = SystemErrorDto.builder()
        .traceId(MDC.get(TRACE_ID_KEY))
        .message(ex.getMessage())
        .code(ResponseCode.NOT_FOUND)
        .messageKey(messageKey)
        .messageParameters(messageParameters)
        .build();
    log.warn("User task not exists", ex);
    return new ResponseEntity<>(systemErrorDto, HttpStatus.NOT_FOUND);
  }

  @AuditableException
  @ExceptionHandler(UserTaskAuthorizationException.class)
  public ResponseEntity<SystemErrorDto> handleUserTaskAuthorizationException(
      UserTaskAuthorizationException ex) {
    var messageKey = UserTaskManagementMessage.USER_TASK_AUTHORIZATION_ERROR.getMessageKey();
    var messageParameters = Map.of(USER_TASK_ID, ex.getTaskId());

    var systemErrorDto = SystemErrorDto.builder()
        .traceId(MDC.get(TRACE_ID_KEY))
        .message(ex.getMessage())
        .code(ResponseCode.FORBIDDEN_OPERATION)
        .messageKey(messageKey)
        .messageParameters(messageParameters)
        .build();
    log.error("User does not have permission for task", ex);
    return new ResponseEntity<>(systemErrorDto, HttpStatus.FORBIDDEN);
  }

  /**
   * Catching {@link UserTaskNotExistsOrCompletedException} exception and return response about task
   * that is not exists or already completed
   *
   * @param ex caught exception
   * @return response entity
   */
  @ExceptionHandler(UserTaskNotExistsOrCompletedException.class)
  public ResponseEntity<SystemErrorDto> handleUserTaskNotExistsOrCompletedException(
      UserTaskNotExistsOrCompletedException ex) {
    var messageKey = UserTaskManagementMessage.USER_TASK_NOT_EXISTS_OR_COMPLETED.getMessageKey();

    var systemErrorDto =
        SystemErrorDto.builder()
            .traceId(MDC.get(TRACE_ID_KEY))
            .message(ex.getCause().getMessage())
            .code(ex.getCause().getCode())
            .messageKey(messageKey)
            .build();
    log.warn("User task not exists or completed", ex);
    return new ResponseEntity<>(systemErrorDto, HttpStatus.NOT_FOUND);
  }

  /**
   * Catching {@link UserTaskAlreadyAssignedException} exception and return response about task that
   * is already assigned to other user
   *
   * @param ex caught exception
   * @return response entity
   */
  @ExceptionHandler(UserTaskAlreadyAssignedException.class)
  public ResponseEntity<SystemErrorDto> handleUserTaskAlreadyAssignedException(
      UserTaskAlreadyAssignedException ex) {
    var messageKey =
        UserTaskManagementMessage.USER_TASK_ALREADY_ASSIGNED.getMessageKey();
    var messageParameters = Map.of(USER_TASK_ID, ex.getTaskName());

    var systemErrorDto =
        SystemErrorDto.builder()
            .traceId(MDC.get(TRACE_ID_KEY))
            .message(ex.getMessage())
            .code(ResponseCode.CONFLICT)
            .messageKey(messageKey)
            .messageParameters(messageParameters)
            .build();
    log.warn("User task already assigned", ex);
    return new ResponseEntity<>(systemErrorDto, HttpStatus.CONFLICT);
  }

  /**
   * Catching {@link LegalRepresentativeAuthorizationException} when the current user is not
   * a legal representative and therefore is not allowed to perform employee lookup.
   *
   * @param ex caught exception
   * @return response entity with {@link HttpStatus#FORBIDDEN} status
   */
  @ExceptionHandler(LegalRepresentativeAuthorizationException.class)
  public ResponseEntity<SystemErrorDto> handleLegalRepresentativeAuthorizationException(
    LegalRepresentativeAuthorizationException ex) {
    log.warn("Access denied: {}", ex.getMessage());
    var systemErrorDto = SystemErrorDto.builder()
      .traceId(traceService.getRequestId())
      .code(ResponseCode.FORBIDDEN_OPERATION)
      .message(ex.getMessage())
      .messageKey(LEGAL_REPRESENTATIVE_REQUIRED)
      .build();
    return new ResponseEntity<>(systemErrorDto, HttpStatus.FORBIDDEN);
  }

  @ExceptionHandler(ApplicationNotFoundException.class)
  public ResponseEntity<SystemErrorDto> handleApplicationNotFoundException(
      ApplicationNotFoundException ex) {
    log.warn("Application not found", ex);
    var systemErrorDto = SystemErrorDto.builder()
        .traceId(traceService.getRequestId())
        .code(ResponseCode.NOT_FOUND)
        .message(ex.getMessage())
        .messageKey(UserTaskManagementMessage.USER_TASK_NOT_EXISTS.getMessageKey())
        .messageParameters(Map.of(USER_TASK_ID, ex.getApplicationId()))
        .build();
    return new ResponseEntity<>(systemErrorDto, HttpStatus.NOT_FOUND);
  }

  private <T> DetailedErrorResponse<T> newDetailedResponse(String code) {
    var response = new DetailedErrorResponse<T>();
    response.setTraceId(traceService.getRequestId());
    response.setCode(code);
    return response;
  }
}
