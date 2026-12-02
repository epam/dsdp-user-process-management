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

package com.epam.digital.data.platform.bpmgateway.config;

import com.epam.digital.data.platform.bpmgateway.audit.facade.RestAuditEventsFacade;
import com.epam.digital.data.platform.bpmgateway.bphistory.config.UnauthorizedRequestHandler;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryTaskService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.audit.service.TraceService;
import com.epam.digital.data.platform.bpmgateway.controller.ProcessHistoryController;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.errorhandling.exception.ResponseCode;
import com.epam.digital.data.platform.starter.security.WebSecurityConfig;
import com.epam.digital.data.platform.starter.security.jwt.DefaultAuthenticationEntryPoint;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@Import(TestBeansConfig.class)
@ContextConfiguration(
    classes = {ProcessHistoryController.class, UnauthorizedRequestHandler.class,
        WebSecurityConfig.class})
@ComponentScan(
    basePackages = {"com.epam.digital.data.platform.starter.security"},
    excludeFilters = {
        @ComponentScan.Filter(
            type = FilterType.ASSIGNABLE_TYPE,
            value = DefaultAuthenticationEntryPoint.class)
    })
@ActiveProfiles("test")
class UnauthorizedRequestHandlerTest {

  private static final String BASE_URL = "/api/history/tasks";
  private static final String TRACE_ID = "1";

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private HistoryTaskService taskService;
  @MockitoBean
  JwtInfoProvider jwtInfoProvider;
  @MockitoBean
  private HistoryProcessService historyProcessService;
  @MockitoBean
  private TraceService traceService;
  @MockitoBean
  private RestAuditEventsFacade restAuditEventsFacade;

  @BeforeEach
  void beforeEach() {
    when(traceService.getRequestId()).thenReturn(TRACE_ID);
  }

  @Test
  void shouldReturnResponseWithUnauthorizedCodeIfNoJwtProvided() throws Exception {
    mockMvc
        .perform(get(BASE_URL))
        .andExpect(status().isUnauthorized())
        .andExpectAll(
            jsonPath("$.traceId").value(is(TRACE_ID)),
            jsonPath("$.code").value(Matchers.is(ResponseCode.AUTHENTICATION_FAILED)),
            jsonPath("$.details").doesNotExist()
        );

    verify(restAuditEventsFacade).sendExceptionAudit(EventType.SECURITY_EVENT,
        ResponseCode.AUTHENTICATION_FAILED);
  }
}
