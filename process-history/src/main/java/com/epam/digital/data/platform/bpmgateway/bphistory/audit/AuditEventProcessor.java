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

package com.epam.digital.data.platform.bpmgateway.bphistory.audit;

import com.epam.digital.data.platform.model.core.dto.SecurityContext;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.DetailedErrorResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.util.ResponseCode;
import java.util.Set;
import org.aspectj.lang.ProceedingJoinPoint;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class AuditEventProcessor {

  // step
  private static final String BEFORE = "BEFORE";
  private static final String AFTER = "AFTER";

  private static final Set<Integer> httpStatusOfSecurityAudit = Set.of(401, 403, 412);
  private static final Set<String> responseCodeOfSecurityAudit = Set.of(
      ResponseCode.AUTHENTICATION_FAILED,
      ResponseCode.JWT_INVALID,
      ResponseCode.JWT_EXPIRED);

  private final RestAuditEventsFacade restAuditEventsFacade;

  public AuditEventProcessor(RestAuditEventsFacade restAuditEventsFacade) {
    this.restAuditEventsFacade = restAuditEventsFacade;
  }

  void prepareAndSendExceptionAudit(ResponseEntity<?> response) {
    var eventType = EventType.USER_ACTION;

    String action = getReasonPhrase(response.getStatusCode());
    if (response.getBody() instanceof DetailedErrorResponse detailedError) {
      action = detailedError.getCode();
    }

    if (httpStatusOfSecurityAudit.contains(response.getStatusCodeValue()) ||
        responseCodeOfSecurityAudit.contains(action)) {
      eventType = EventType.SECURITY_EVENT;
    }
    restAuditEventsFacade.sendExceptionAudit(eventType, action);
  }

  void sendInvalidAccessTokenAudit() {
    restAuditEventsFacade.auditInvalidAccessToken();
  }

  Object prepareAndSendRestAudit(ProceedingJoinPoint joinPoint, String action,
      SecurityContext securityContext) throws Throwable {

    String methodName = joinPoint.getSignature().getName();
    String jwt = securityContext == null ? null : securityContext.getAccessToken();

    restAuditEventsFacade
        .sendRestAudit(EventType.USER_ACTION, methodName, action, jwt, BEFORE, null);

    Object result = joinPoint.proceed();
    var resultStatus = getReasonPhrase(((ResponseEntity<?>) result).getStatusCode());

    restAuditEventsFacade.sendRestAudit(EventType.USER_ACTION, methodName,
        action, jwt, AFTER, resultStatus);

    return result;
  }

  private String getReasonPhrase(HttpStatusCode httpStatusCode) {
    var httpStatus = HttpStatus.resolve(httpStatusCode.value());
    return httpStatus != null ? httpStatus.getReasonPhrase() : null;
  }
}
