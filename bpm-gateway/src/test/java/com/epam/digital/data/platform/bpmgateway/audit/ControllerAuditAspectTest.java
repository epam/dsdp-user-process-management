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

import com.epam.digital.data.platform.bpmgateway.audit.aspect.ControllerAuditAspect;
import com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade;
import com.epam.digital.data.platform.bpmgateway.audit.model.AuditAction;
import com.epam.digital.data.platform.bpmgateway.audit.processor.AuditEventProcessor;
import com.epam.digital.data.platform.bpmgateway.audit.service.TraceService;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryTaskMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryTaskService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.bphistory.util.RequestParamHelper;
import com.epam.digital.data.platform.bpmgateway.controller.ProcessHistoryController;
import com.epam.digital.data.platform.bpmgateway.controller.TaskHistoryController;
import com.epam.digital.data.platform.bpmgateway.controller.UserTaskController;
import com.epam.digital.data.platform.bpmgateway.exception.handler.ApplicationExceptionHandler;
import com.epam.digital.data.platform.bpmgateway.mapper.RestControllerMapper;
import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpmgateway.service.UserTaskManagementService;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.audit.model.Status;
import com.epam.digital.data.platform.starter.audit.model.Step;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import com.epam.digital.data.platform.storage.form.dto.FormDataDto;
import lombok.SneakyThrows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.json.JsonMapper;

import static java.util.Collections.emptyList;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Import(AopAutoConfiguration.class)
@SpringBootTest(classes = {
    ProcessHistoryController.class,
    TaskHistoryController.class,
    UserTaskController.class,
    AuditEventProcessor.class,
    ControllerAuditAspect.class,
    ApplicationExceptionHandler.class,
    TokenParser.class
})
@ActiveProfiles("test")
class ControllerAuditAspectTest {

  @Autowired
  private TaskHistoryController taskController;
  @Autowired
  private UserTaskController userTaskController;
  @Autowired
  private ApplicationExceptionHandler applicationExceptionHandler;
  @Autowired
  private TokenParser tokenParser;

  @MockitoBean
  private RequestParamHelper requestParamHelper;
  @MockitoBean
  private JsonMapper jsonMapper;
  @MockitoBean
  private TraceService traceService;
  @MockitoBean
  private HistoryProcessService historyProcessService;
  @MockitoBean
  private HistoryTaskService taskService;
  @MockitoBean
  private HistoryProcessMapper historyProcessMapper;
  @MockitoBean
  private HistoryTaskMapper historyTaskMapper;
  @MockitoBean
  private JwtInfoProvider jwtInfoProvider;
  @MockitoBean
  private RestAuditEventsFacade restAuditEventsFacade;
  @MockitoBean
  private UserTaskManagementService userTaskManagementService;
  @MockitoBean
  private RestControllerMapper restControllerMapper;

  private AutoCloseable mocks;

  @BeforeEach
  void beforeEach() {
    mocks = MockitoAnnotations.openMocks(this);
  }

  @AfterEach
  @SneakyThrows
  void afterEach() {
    mocks.close();
  }

  @Test
  void expectAuditAspectBeforeAndAfterGetMethodWhenNoException() {
    when(taskService.getHistoryTasks(any(), any())).thenReturn(emptyList());
    when(jwtInfoProvider.getCurrentUserClaims()).thenReturn(new JwtClaimsDto());

    taskController.getTasks(10, 0, "asc(startTime)");

    verify(restAuditEventsFacade, times(2))
        .sendRestAudit(any(), any(), any(), any(), any(), any(), any());
  }

  @Test
  void expectAuditAspectBeforeAndAfterWhenExceptionOnGetMethod() {
    when(taskService.getHistoryTasks(any(), any())).thenThrow(new RuntimeException());

    assertThrows(
        RuntimeException.class,
        () -> taskController.getTasks(10, 0, "asc(startTime)"));

    verify(restAuditEventsFacade, times(2))
        .sendRestAudit(any(), any(), any(), any(), any(), any(), any());
  }

  @Test
  void expectAuditAspectBeforeGetAndAfterExceptionHandler() {
    applicationExceptionHandler.handleException(new RuntimeException());

    verify(restAuditEventsFacade).sendExceptionAudit(any(), any());
  }

  @Test
  void expectAuditAspectWhenExceptionWhileTokenParsing() {
    assertThrows(
        JwtParsingException.class,
        () -> tokenParser.parseClaims("incorrectToken"));

    verify(restAuditEventsFacade).auditInvalidAccessToken();
  }

  @Test
  void expectAuditWithSuccessStatus_whenCompleteTaskSucceeds() {
    var taskId = "task-123";
    var formDataDto = new FormDataDto();
    var completedTaskResponse = new CompletedTaskResponse();
    completedTaskResponse.setId(taskId);

    when(userTaskManagementService.completeTaskById(eq(taskId), eq(formDataDto), any()))
        .thenReturn(completedTaskResponse);

    userTaskController.completeTaskById(taskId, formDataDto, null);

    verify(restAuditEventsFacade).sendRestAudit(
        eq(EventType.USER_ACTION),
        eq("completeTaskById"),
        eq(AuditAction.COMPLETE_USER_TASK.name()),
        eq(Step.BEFORE.name()),
        eq(null),
        eq(null),
        any());
    verify(restAuditEventsFacade).sendRestAudit(
        eq(EventType.USER_ACTION),
        eq("completeTaskById"),
        eq(AuditAction.COMPLETE_USER_TASK.name()),
        eq(Step.AFTER.name()),
        eq(Status.SUCCESS.name()),
        eq(completedTaskResponse),
        any());
    verify(restAuditEventsFacade, times(2)).sendRestAudit(any(), any(), any(), any(), any(), any(), any());
  }

  @Test
  void expectAuditWithFailureStatus_whenSignOfficerFormFails() {
    var taskId = "task-456";
    var formDataDto = new FormDataDto();

    when(userTaskManagementService.signOfficerForm(eq(taskId), eq(formDataDto), any()))
        .thenThrow(new RuntimeException("Signature verification failed"));

    assertThrows(RuntimeException.class,
        () -> userTaskController.singOfficerForm(taskId, formDataDto, null));

    verify(restAuditEventsFacade).sendRestAudit(
        eq(EventType.USER_ACTION),
        eq("singOfficerForm"),
        eq(AuditAction.SIGN_OFFICER_FORM.name()),
        eq(Step.BEFORE.name()),
        eq(null),
        eq(null),
        any());
    verify(restAuditEventsFacade).sendRestAudit(
        eq(EventType.USER_ACTION),
        eq("singOfficerForm"),
        eq(AuditAction.SIGN_OFFICER_FORM.name()),
        eq(Step.AFTER.name()),
        eq(Status.FAILURE.name()),
        eq(null),
        any());
    verify(restAuditEventsFacade, times(2)).sendRestAudit(any(), any(), any(), any(), any(), any(), any());
  }
}
