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

package com.epam.digital.data.platform.bpmgateway.controller;

import com.epam.digital.data.platform.bpmgateway.BpmGatewayApplication;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryTaskService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.config.TestBeansConfig;
import com.epam.digital.data.platform.bpmgateway.mapper.DigitalServiceMapper;
import com.epam.digital.data.platform.settings.client.BpSettingsClient;
import com.epam.digital.data.platform.bpmgateway.util.EmployeeUsernameResolver;
import com.epam.digital.data.platform.bpmgateway.remote.SignatureFileValidationRemoteService;
import com.epam.digital.data.platform.bpmgateway.service.ProcessDefinitionService;
import com.epam.digital.data.platform.bpmgateway.service.UserTaskManagementService;
import com.epam.digital.data.platform.starter.security.PermitAllWebSecurityConfig;
import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import com.epam.digital.data.platform.storage.context.service.ApplicationContextService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;

@WebMvcTest
@TestPropertySource(properties = {"platform.security.enabled=false"})
@Import({TestBeansConfig.class, PermitAllWebSecurityConfig.class})
@ContextConfiguration(classes = BpmGatewayApplication.class)
@ActiveProfiles("test")
public abstract class BaseHistoryControllerTest {

  public static final UUID USER_ID = UUID.fromString("123e4567-e89b-12d3-a456-426655440000");
  public static final String KEY = "email@email.com";

  @Autowired
  protected MockMvc mockMvc;
  @MockitoBean
  protected HistoryTaskService taskService;
  @MockitoBean
  protected HistoryProcessService processService;
  @MockitoBean
  protected JwtInfoProvider jwtInfoProvider;
  @MockitoBean
  protected JwtSecurityContextUtils jwtSecurityContextUtils;
  @MockitoBean
  protected ProcessDefinitionService processDefinitionService;
  @MockitoBean
  protected UserTaskManagementService userTaskManagementService;
  @MockitoBean
  protected DigitalServiceMapper digitalServiceMapper;
  @MockitoBean
  protected ApplicationContextService applicationContextService;
  @MockitoBean
  protected SignatureFileValidationRemoteService signatureFileValidationRemoteService;
  @MockitoBean
  protected BpSettingsClient bpSettingsClient;
  @MockitoBean
  protected EmployeeUsernameResolver employeeUsernameResolver;
}
