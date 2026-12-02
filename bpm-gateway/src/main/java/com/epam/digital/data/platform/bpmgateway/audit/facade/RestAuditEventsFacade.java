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

package com.epam.digital.data.platform.bpmgateway.audit.facade;

import com.epam.digital.data.platform.bpmgateway.audit.model.AuditAction;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.StartProcessInstanceResponse;
import com.epam.digital.data.platform.starter.audit.model.AuditSourceInfo;
import com.epam.digital.data.platform.starter.audit.model.AuditUserInfo;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.audit.service.AbstractAuditFacade;
import com.epam.digital.data.platform.starter.audit.service.AuditService;
import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import com.epam.digital.data.platform.bpmgateway.audit.service.TraceService;
import java.time.Clock;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RestAuditEventsFacade extends AbstractAuditFacade {

  public static final String INVALID_ACCESS_TOKEN_EVENT_NAME = "INVALID_ACCESS_TOKEN";
  public static final String CODE_JWT_INVALID = "JWT_INVALID";
  public static final String HTTP_REQUEST = "HTTP_REQUEST_";
  public static final String EXCEPTION = "REQUEST_EXECUTION_FAILURE";
  public static final String ACTION = "action";

  private final TraceService traceService;
  private final JwtSecurityContextUtils jwtSecurityContextUtils;

  public RestAuditEventsFacade(
      AuditService auditService,
      @Value("${spring.application.name}") String appName,
      Clock clock,
      TraceService traceService,
      JwtSecurityContextUtils jwtSecurityContextUtils) {
    super(auditService, appName, clock);
    this.traceService = traceService;
    this.jwtSecurityContextUtils = jwtSecurityContextUtils;
  }

  public void auditInvalidAccessToken() {
    var event =
        createBaseAuditEvent(
            EventType.SECURITY_EVENT, INVALID_ACCESS_TOKEN_EVENT_NAME, traceService.getRequestId());
    event.setContext(Map.of(ACTION, CODE_JWT_INVALID));
    auditService.sendAudit(event.build());
  }

  public void sendExceptionAudit(EventType eventType, String action) {
    var event = createBaseAuditEvent(eventType, EXCEPTION, traceService.getRequestId());
    setUserInfoToEvent(event);

    var context = auditService.createContext(action, null, null, null, null, null);
    event.setContext(context);

    auditService.sendAudit(event.build());
  }

  public void sendRestAudit(EventType eventType, String methodName, String action, String step, String result, Object response, Object[] requestArgs) {
    var event = createBaseAuditEvent(
        eventType, HTTP_REQUEST + toUpperSnakeCase(methodName), traceService.getRequestId());
    setUserInfoToEvent(event);

    var context = auditService.createContext(action, step, null, null, null, result);

    var responseContext = createContextFromResponse(event, response);
    var actionContext = createContextByAction(event, action, requestArgs);

    mergeContext(context, responseContext);
    mergeContext(context, actionContext);

    event.setContext(context);

    auditService.sendAudit(event.build());
  }

  private String toUpperSnakeCase(String camelCase) {
    return camelCase
        .replaceAll("([a-z\\d])([A-Z])", "$1_$2")
        .replaceAll("(?<=[A-Z])(?=[A-Z][a-z])", "_")
        .toUpperCase();
  }

  private void mergeContext(Map<String, Object> target, Map<String, Object> source) {
    if (source == null || source.isEmpty()) {
      return;
    }
    for (Map.Entry<String, Object> entry : source.entrySet()) {
      if (!target.containsKey(entry.getKey())) {
        target.put(entry.getKey(), entry.getValue());
      }
    }
  }


  private void setUserInfoToEvent(GroupedAuditEventBuilder event) {
    String userKeycloakId = jwtSecurityContextUtils.getKeycloakUserId().orElse(null);
    var userName = jwtSecurityContextUtils.getUserName().orElse(null);
    if (userKeycloakId != null || userName != null) {
      var userInfo = AuditUserInfo.AuditUserInfoBuilder
          .anAuditUserInfo()
          .userKeycloakId(userKeycloakId)
          .userName(userName)
          .build();
      event.setUserInfo(userInfo);
    }
  }

  private Map<String, Object> createContextFromResponse(GroupedAuditEventBuilder event, Object response) {
    Map<String, Object> contextMap = new java.util.HashMap<>();

    if (response == null) {
      return contextMap;
    }

    AuditSourceInfo.AuditSourceInfoBuilder sourceInfoBuilder = AuditSourceInfo.AuditSourceInfoBuilder.anAuditSourceInfo();
    boolean hasSourceInfo = false;

    if (response instanceof StartProcessInstanceResponse startResponse) {
      if (startResponse.getProcessDefinitionId() != null) {
        sourceInfoBuilder.businessProcessDefinitionId(startResponse.getProcessDefinitionId());
        hasSourceInfo = true;
        contextMap.put("processDefinitionId", startResponse.getProcessDefinitionId());
      }
      if (startResponse.getId() != null) {
        sourceInfoBuilder.businessProcessInstanceId(startResponse.getId());
        hasSourceInfo = true;
        contextMap.put("processInstanceId", startResponse.getId());
      }
    } else if (response instanceof CompletedTaskResponse completedTask) {
      if (completedTask.getId() != null) {
        sourceInfoBuilder.businessActivityInstanceId(completedTask.getId());
        hasSourceInfo = true;
        contextMap.put("taskId", completedTask.getId());
      }
      if (completedTask.getProcessInstanceId() != null) {
        sourceInfoBuilder.businessProcessInstanceId(completedTask.getProcessInstanceId());
        hasSourceInfo = true;
        contextMap.put("processInstanceId", completedTask.getProcessInstanceId());
      }
    }

    if (hasSourceInfo) {
      event.setSourceInfo(sourceInfoBuilder.build());
    }

    return contextMap;
  }

  private Map<String, Object> createContextByAction(GroupedAuditEventBuilder event, String action, Object[] requestArgs) {
    Map<String, Object> contextMap = new java.util.HashMap<>();

    if (requestArgs == null || requestArgs.length == 0) {
      return contextMap;
    }

    if (AuditAction.SAVE_FORM_DATA.name().equals(action)
        || AuditAction.COMPLETE_USER_TASK.name().equals(action)
        || AuditAction.SIGN_OFFICER_FORM.name().equals(action)
        || AuditAction.SIGN_CITIZEN_FORM.name().equals(action)
        || AuditAction.CLAIM_USER_TASK.name().equals(action)) {

      Object firstArg = requestArgs[0];
      if (firstArg instanceof String taskId && taskId != null && !taskId.isEmpty()) {
        var existingSourceInfo = event.build().getSourceInfo();
        if (existingSourceInfo == null || existingSourceInfo.getBusinessActivityInstanceId() == null) {
          AuditSourceInfo sourceInfo = AuditSourceInfo.AuditSourceInfoBuilder
              .anAuditSourceInfo()
              .businessActivityInstanceId(taskId)
              .build();
          event.setSourceInfo(sourceInfo);
        }
        contextMap.put("taskId", taskId);
      }
    }

    return contextMap;
  }
}
