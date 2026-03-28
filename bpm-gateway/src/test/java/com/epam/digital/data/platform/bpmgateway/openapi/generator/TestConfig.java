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

package com.epam.digital.data.platform.bpmgateway.openapi.generator;

import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryTaskMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryProcessService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.HistoryTaskService;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.JwtInfoProvider;
import com.epam.digital.data.platform.bpmgateway.bphistory.util.RequestParamHelper;
import com.epam.digital.data.platform.bpmgateway.mapper.DigitalServiceMapper;
import com.epam.digital.data.platform.bpmgateway.remote.SignatureFileValidationRemoteService;
import com.epam.digital.data.platform.bpmgateway.service.ProcessDefinitionService;
import com.epam.digital.data.platform.bpmgateway.service.UserTaskManagementService;
import com.epam.digital.data.platform.storage.form.service.ApplicationContextService;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("openapi")
public class TestConfig {

  @Bean
  @ConditionalOnMissingBean
  public ProcessDefinitionService testProcessDefinitionService() {
    return Mockito.mock(ProcessDefinitionService.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public UserTaskManagementService testUserTaskManagementService() {
    return Mockito.mock(UserTaskManagementService.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public DigitalServiceMapper restControllerMapper() {
    return Mockito.mock(DigitalServiceMapper.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public HistoryProcessService historyProcessService() {
    return Mockito.mock(HistoryProcessService.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public HistoryProcessMapper historyProcessMapper() {
    return Mockito.mock(HistoryProcessMapper.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public RequestParamHelper requestParamHelper() {
    return Mockito.mock(RequestParamHelper.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public JwtInfoProvider jwtInfoProvider() {
    return Mockito.mock(JwtInfoProvider.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public HistoryTaskService historyTaskService() {
    return Mockito.mock(HistoryTaskService.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public HistoryTaskMapper historyTaskMapper() {
    return Mockito.mock(HistoryTaskMapper.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public ApplicationContextService applicationContextService() {
    return Mockito.mock(ApplicationContextService.class);
  }

  @Bean
  @ConditionalOnMissingBean
  public SignatureFileValidationRemoteService signatureFileValidationRemoteService() {
    return Mockito.mock(SignatureFileValidationRemoteService.class);
  }
}
