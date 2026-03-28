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

import static java.util.Collections.emptyList;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.bpmgateway.controller.ProcessHistoryController;
import com.epam.digital.data.platform.bpmgateway.controller.TaskHistoryController;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryTaskMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryTaskService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.TraceService;
import com.epam.digital.data.platform.bpmgateway.bphistory.util.RequestParamHelper;
import com.epam.digital.data.platform.bpmgateway.exception.handler.ApplicationExceptionHandler;
import com.epam.digital.data.platform.model.core.dto.SecurityContext;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@Import(AopAutoConfiguration.class)
@SpringBootTest(classes = {
    ProcessHistoryController.class,
    TaskHistoryController.class,
    AuditEventProcessor.class,
    ControllerAuditAspect.class,
    ApplicationExceptionHandler.class,
    TokenParser.class
})
@MockBean({
    ObjectMapper.class,
    TraceService.class,
    HistoryProcessService.class,
    HistoryTaskService.class,
    HistoryProcessMapper.class,
    HistoryTaskMapper.class,
    JwtInfoProvider.class,
    RestAuditEventsFacade.class
})
@ActiveProfiles("test")
class ControllerAuditAspectTest {

  @Autowired
  private TaskHistoryController taskController;
  @Autowired
  private ApplicationExceptionHandler applicationExceptionHandler;
  @Autowired
  private TokenParser tokenParser;
  @Autowired
  private HistoryTaskService taskService;
  @Autowired
  private RestAuditEventsFacade restAuditEventsFacade;
  @Autowired
  private JwtInfoProvider jwtInfoProvider;

  @MockBean
  private RequestParamHelper requestParamHelper;

  @Mock
  private SecurityContext mockSecurityContext;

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
    when(jwtInfoProvider.getUserClaims(null)).thenReturn(new JwtClaimsDto());

    taskController.getTasks(10, 0, "asc(startTime)", mockSecurityContext);

    verify(restAuditEventsFacade, times(2))
        .sendRestAudit(any(), any(), any(), any(), any(), any());
  }

  @Test
  void expectAuditAspectOnlyBeforeWhenExceptionOnGetMethod() {
    when(taskService.getHistoryTasks(any(), any())).thenThrow(new RuntimeException());

    assertThrows(
        RuntimeException.class,
        () -> taskController.getTasks(10, 0, "asc(startTime)", mockSecurityContext));

    verify(restAuditEventsFacade)
        .sendRestAudit(any(), any(), any(), any(), any(), any());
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
}