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

import static org.mockito.Mockito.mock;

import com.epam.digital.data.platform.bpmgateway.bphistory.audit.RestAuditEventsFacade;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryTaskMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.service.TraceService;
import com.epam.digital.data.platform.bpmgateway.bphistory.util.RequestParamHelper;
import com.epam.digital.data.platform.starter.actuator.livenessprobe.LivenessStateHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.mapstruct.factory.Mappers;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration
public class TestBeansConfig {

  @Bean
  public HistoryProcessMapper historyProcessMapper() {
    return Mappers.getMapper(HistoryProcessMapper.class);
  }

  @Bean
  public HistoryTaskMapper historyTaskMapper() {
    return Mappers.getMapper(HistoryTaskMapper.class);
  }

  @Bean
  public LivenessStateHandler livenessStateHandler() {
    return mock(LivenessStateHandler.class);
  }

  @Bean
  public TraceService logService() {
    return mock(TraceService.class);
  }

  @Bean
  public RestAuditEventsFacade restAuditEventsFacade() {
    return mock(RestAuditEventsFacade.class);
  }

  @Bean
  public ObjectMapper objectMapper() {
    return new ObjectMapper();
  }

  @Bean
  public RequestParamHelper requestParamHelper() {
    return new RequestParamHelper();
  }
}
