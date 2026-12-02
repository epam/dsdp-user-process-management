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

package com.epam.digital.data.platform.bpmgateway.audit;

import static com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade.ACTION;
import static com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade.CODE_JWT_INVALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade;
import com.epam.digital.data.platform.bpmgateway.audit.service.TraceService;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.model.response.StartProcessInstanceResponse;
import com.epam.digital.data.platform.starter.audit.model.AuditEvent;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.audit.service.AuditService;
import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import java.time.Clock;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RestAuditEventsFacadeTest {

  @Mock
  private AuditService auditService;
  @Mock
  private TraceService traceService;
  @Mock
  private JwtSecurityContextUtils jwtSecurityContextUtils;

  private final String appName = "testAppName";
  private final String requestId = "testRequestId";
  private final Clock clock = Clock.systemUTC();

  private RestAuditEventsFacade auditEventsFacade;

  @BeforeEach
  void init() {
    auditEventsFacade = new RestAuditEventsFacade(auditService, appName, clock, traceService, jwtSecurityContextUtils);

    when(traceService.getRequestId()).thenReturn(requestId);
  }

  @Test
  void testAuditInvalidAccessToken() {
    auditEventsFacade.auditInvalidAccessToken();

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());
    var auditEvent = captor.getValue();
    assertThat(auditEvent.getRequestId()).isEqualTo(requestId);
    assertThat(auditEvent.getApplication()).isEqualTo(appName);
    assertThat(auditEvent.getEventType()).isEqualTo(EventType.SECURITY_EVENT);
    assertThat(auditEvent.getContext()).containsEntry(ACTION, CODE_JWT_INVALID);
  }

  @Test
  void testSendRestAudit() {
    var event = EventType.USER_ACTION;
    var method = "testMethod";

    auditEventsFacade.sendRestAudit(event, method, "action", "BEFORE", null, null, null);

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());
    var auditEvent = captor.getValue();
    assertThat(auditEvent.getRequestId()).isEqualTo(requestId);
    assertThat(auditEvent.getApplication()).isEqualTo(appName);
    assertThat(auditEvent.getEventType()).isEqualTo(event);
    assertThat(auditEvent.getName()).contains("HTTP_REQUEST_TEST_METHOD");
  }

  @Test
  void testSendExceptionAudit() {
    var action = "action";
    var event = EventType.USER_ACTION;

    auditEventsFacade.sendExceptionAudit(event, action);

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());
    var auditEvent = captor.getValue();
    assertThat(auditEvent.getRequestId()).isEqualTo(requestId);
    assertThat(auditEvent.getApplication()).isEqualTo(appName);
    assertThat(auditEvent.getEventType()).isEqualTo(event);
  }

  @Test
  void testSendRestAuditSetsUserInfoWhenKeycloakIdPresent() {
    var userId = "test-keycloak-user-id";
    when(jwtSecurityContextUtils.getKeycloakUserId())
        .thenReturn(Optional.of(userId));

    auditEventsFacade.sendRestAudit(
        EventType.USER_ACTION, "testMethod", "action", "BEFORE", null, null, null);

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());

    var auditEvent = captor.getValue();
    assertThat(auditEvent.getUserInfo()).isNotNull();
    assertThat(auditEvent.getUserInfo().getUserKeycloakId()).isEqualTo(userId);
  }

  @Test
  void testSendRestAuditSetsSourceInfoFromStartProcessInstanceResponse() {
    var processInstanceId = "process-instance-123";
    var processDefinitionId = "process-definition-456";
    var response = StartProcessInstanceResponse.builder()
        .id(processInstanceId)
        .processDefinitionId(processDefinitionId)
        .ended(false)
        .build();

    auditEventsFacade.sendRestAudit(
        EventType.USER_ACTION, "startProcessInstance", "START_PROCESS", "AFTER", "SUCCESS", response, null);

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());

    var auditEvent = captor.getValue();
    assertThat(auditEvent.getSourceInfo()).isNotNull();
    assertThat(auditEvent.getSourceInfo().getBusinessProcessInstanceId()).isEqualTo(processInstanceId);
    assertThat(auditEvent.getSourceInfo().getBusinessProcessDefinitionId()).isEqualTo(processDefinitionId);
    assertThat(auditEvent.getContext()).containsEntry("processInstanceId", processInstanceId);
    assertThat(auditEvent.getContext()).containsEntry("processDefinitionId", processDefinitionId);
  }

  @Test
  void testSendRestAuditSetsSourceInfoFromCompletedTaskResponse() {
    var taskId = "task-789";
    var processInstanceId = "process-instance-321";
    var response = CompletedTaskResponse.builder()
        .id(taskId)
        .processInstanceId(processInstanceId)
        .rootProcessInstanceId("root-123")
        .rootProcessInstanceEnded(false)
        .build();

    auditEventsFacade.sendRestAudit(
        EventType.USER_ACTION, "completeTask", "COMPLETE_USER_TASK", "AFTER", "SUCCESS", response, null);

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());

    var auditEvent = captor.getValue();
    assertThat(auditEvent.getSourceInfo()).isNotNull();
    assertThat(auditEvent.getSourceInfo().getBusinessActivityInstanceId()).isEqualTo(taskId);
    assertThat(auditEvent.getSourceInfo().getBusinessProcessInstanceId()).isEqualTo(processInstanceId);
    assertThat(auditEvent.getContext()).containsEntry("taskId", taskId);
    assertThat(auditEvent.getContext()).containsEntry("processInstanceId", processInstanceId);
  }

  @Test
  void testSendRestAuditSetsSourceInfoFromRequestArgsForSaveFormData() {
    var taskId = "task-save-form-123";
    var requestArgs = new Object[]{taskId};

    auditEventsFacade.sendRestAudit(
        EventType.USER_ACTION, "saveFormData", "SAVE_FORM_DATA", "BEFORE", null, null, requestArgs);

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());

    var auditEvent = captor.getValue();
    assertThat(auditEvent.getSourceInfo()).isNotNull();
    assertThat(auditEvent.getSourceInfo().getBusinessActivityInstanceId()).isEqualTo(taskId);
    assertThat(auditEvent.getContext()).containsEntry("taskId", taskId);
  }

  @Test
  void testSendRestAuditSetsContextForAllTaskActions() {
    var taskId = "task-claim-456";
    var requestArgs = new Object[]{taskId};

    auditEventsFacade.sendRestAudit(
        EventType.USER_ACTION, "claimTaskById", "CLAIM_USER_TASK", "BEFORE", null, null, requestArgs);

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());

    var auditEvent = captor.getValue();
    assertThat(auditEvent.getContext()).containsEntry("taskId", taskId);
  }

  @Test
  void testSendRestAuditMergesContextFromResponseAndRequestArgs() {
    var taskId = "task-complete-999";
    var processInstanceId = "process-instance-888";
    var requestArgs = new Object[]{taskId};
    var response = CompletedTaskResponse.builder()
        .id(taskId)
        .processInstanceId(processInstanceId)
        .rootProcessInstanceId("root-777")
        .rootProcessInstanceEnded(false)
        .build();

    auditEventsFacade.sendRestAudit(
        EventType.USER_ACTION, "completeTaskById", "COMPLETE_USER_TASK", "AFTER", "SUCCESS", response, requestArgs);

    var captor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, times(1)).sendAudit(captor.capture());

    var auditEvent = captor.getValue();
    assertThat(auditEvent.getContext()).containsEntry("taskId", taskId);
    assertThat(auditEvent.getContext()).containsEntry("processInstanceId", processInstanceId);
  }
}