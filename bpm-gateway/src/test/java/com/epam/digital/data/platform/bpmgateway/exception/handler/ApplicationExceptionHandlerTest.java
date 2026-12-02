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

import com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.ApplicationNotFoundException;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.SortParamWrongFormatException;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryTaskService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.audit.service.TraceService;
import com.epam.digital.data.platform.bpmgateway.config.TestBeansConfig;
import com.epam.digital.data.platform.bpmgateway.controller.ProcessHistoryController;
import com.epam.digital.data.platform.bpmgateway.controller.TaskHistoryController;
import com.epam.digital.data.platform.starter.errorhandling.exception.ResponseCode;
import com.epam.digital.data.platform.starter.security.PermitAllWebSecurityConfig;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import com.epam.digital.data.platform.starter.security.exception.JwtParsingException;
import com.epam.digital.data.platform.starter.security.jwt.TokenParser;
import com.epam.digital.data.platform.starter.security.jwt.TokenProvider;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = {
    ProcessHistoryController.class,
    TaskHistoryController.class,
    ApplicationExceptionHandler.class,
    TokenParser.class
})
@Import({TokenProvider.class, PermitAllWebSecurityConfig.class, TestBeansConfig.class})
@ActiveProfiles("test")
@TestPropertySource(properties = "platform.security.enabled=false")
class ApplicationExceptionHandlerTest extends ResponseEntityExceptionHandler {

  private static final String BASE_URL = "/api/history/tasks";

  private static final String TRACE_ID = "1";

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private HistoryTaskService taskService;
  @MockitoBean
  private HistoryProcessService historyProcessService;
  @MockitoBean
  private RestAuditEventsFacade restAuditEventsFacade;
  @MockitoBean
  private TraceService traceService;
  @MockitoBean
  private JwtInfoProvider jwtInfoProvider;

  @BeforeEach
  void beforeEach() {
    when(traceService.getRequestId()).thenReturn(TRACE_ID);
    when(jwtInfoProvider.getCurrentUserClaims()).thenReturn(new JwtClaimsDto());
  }

  @Test
  void shouldReturnRuntimeErrorOnGenericException() throws Exception {
    when(taskService.getHistoryTasks(any(), any())).thenThrow(RuntimeException.class);

    mockMvc
        .perform(get(BASE_URL))
        .andExpect(status().isInternalServerError())
        .andExpectAll(
            jsonPath("$.traceId").value(is(TRACE_ID)),
            jsonPath("$.code").value(Matchers.is(ResponseCode.RUNTIME_ERROR)),
            jsonPath("$.details").doesNotExist()
        );
  }

  @Test
  void shouldReturnBadRequestOnHttpNotReadable() throws Exception {
    when(taskService.getHistoryTasks(any(), any())).thenThrow(
        HttpMessageNotReadableException.class);

    mockMvc
        .perform(get(BASE_URL))
        .andExpect(status().isBadRequest())
        .andExpect(
            response ->
                assertInstanceOf(HttpMessageNotReadableException.class,
                    response.getResolvedException()));
  }

  @Test
  void shouldReturn401WhenJwtParsingException() throws Exception {
    when(taskService.getHistoryTasks(any(), any())).thenThrow(JwtParsingException.class);

    mockMvc
        .perform(get(BASE_URL))
        .andExpectAll(
            status().isUnauthorized(),
            jsonPath("$.traceId").value(is(TRACE_ID)),
            jsonPath("$.code").value(is(ResponseCode.JWT_INVALID))
        );

    verify(restAuditEventsFacade).auditInvalidAccessToken();
  }

  @Test
  void shouldReturn400WhenSortParamWrongFormatException() throws Exception {
    when(taskService.getHistoryTasks(any(), any()))
        .thenThrow(new SortParamWrongFormatException("sort param is wrong format"));

    mockMvc
        .perform(get(BASE_URL))
        .andExpectAll(
            status().isBadRequest(),
            jsonPath("$.traceId").value(is(TRACE_ID)),
            jsonPath("$.code").value(is(ResponseCode.BAD_REQUEST))
        );
  }

  @Test
  void shouldReturn404WithMessageKeyWhenApplicationNotFoundException() throws Exception {
    when(historyProcessService.getCompletedHistoryProcesses(any(), any()))
        .thenThrow(new ApplicationNotFoundException("app-1"));

    mockMvc
        .perform(get("/api/history/process-instances"))
        .andExpectAll(
            status().isNotFound(),
            jsonPath("$.traceId").value(is(TRACE_ID)),
            jsonPath("$.code").value(is(ResponseCode.NOT_FOUND)),
            jsonPath("$.messageKey").value(is("user-task.not-exists")),
            jsonPath("$.messageParameters.userTaskId").value(is("app-1")),
            jsonPath("$.message").value(is("Application with id 'app-1' not found")));
  }

  @Test
  void shouldReturn404WhenNoHandlerFoundException() throws Exception {
    mockMvc
        .perform(get("/someBadUrl"))
        .andExpectAll(
            status().isNotFound(),
            jsonPath("$.traceId").value(is(TRACE_ID)),
            jsonPath("$.code").value(is(ResponseCode.NOT_FOUND)));
  }
}
