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

package com.epam.digital.data.platform.bpmgateway.audit.processor;

import com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.DetailedErrorResponse;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.audit.model.Status;
import com.epam.digital.data.platform.starter.audit.model.Step;
import com.epam.digital.data.platform.starter.errorhandling.dto.SystemErrorDto;
import com.epam.digital.data.platform.starter.errorhandling.exception.ResponseCode;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuditEventProcessor {

  private static final List<HttpStatus> SECURITY_HTTP_STATUS_LIST =
      Arrays.asList(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
  private static final List<String> SECURITY_RESPONSE_CODE_LIST =
      Arrays.asList(ResponseCode.AUTHENTICATION_FAILED, ResponseCode.FORBIDDEN_OPERATION);

  private final RestAuditEventsFacade restAuditEventsFacade;

  public void prepareAndSendExceptionAudit(ResponseEntity<?> response) {
    var code = getCodeFromResponse(response);
    var eventType = getEventType(response, code);
    restAuditEventsFacade.sendExceptionAudit(eventType, code);
  }

  public void sendInvalidAccessTokenAudit() {
    restAuditEventsFacade.auditInvalidAccessToken();
  }

  public Object prepareAndSendRestAudit(ProceedingJoinPoint joinPoint, String action)
      throws Throwable {
    String methodName = joinPoint.getSignature().getName();
    Object[] requestArgs = joinPoint.getArgs();

    safeSendAudit(methodName, action, Step.BEFORE.name(), null, null, requestArgs);

    Object result;
    try {
      result = joinPoint.proceed();
      safeSendAudit(methodName, action, Step.AFTER.name(), Status.SUCCESS.name(), result, requestArgs);
    } catch (Throwable throwable) {
      safeSendAudit(methodName, action, Step.AFTER.name(), Status.FAILURE.name(), null, requestArgs);
      log.error("Error occurred during method execution", throwable);
      throw throwable;
    }
    return result;
  }

  private void safeSendAudit(String methodName, String action, String step, String status, Object result, Object[] requestArgs) {
    try {
      restAuditEventsFacade.sendRestAudit(EventType.USER_ACTION, methodName, action, step, status, result, requestArgs);
    } catch (Exception e) {
      log.error("Failed to send audit event: method={}, action={}, step={}, status={}",
          methodName, action, step, status, e);
    }
  }

  private EventType getEventType(ResponseEntity<?> response, String code) {
    var httpStatus = response.getStatusCode();
    if (SECURITY_HTTP_STATUS_LIST.contains(httpStatus)
        || SECURITY_RESPONSE_CODE_LIST.contains(code)) {
      return EventType.SECURITY_EVENT;
    }
    return EventType.USER_ACTION;
  }

  private String getCodeFromResponse(ResponseEntity<?> response) {
    var body = response.getBody();
    if (body instanceof DetailedErrorResponse<?> detailedError) {
      return detailedError.getCode();
    } else if (body instanceof SystemErrorDto systemError) {
      return systemError.getCode();
    } else if (response.getStatusCode().isError()) {
      return String.valueOf(response.getStatusCode().value());
    }
    return null;
  }
}
