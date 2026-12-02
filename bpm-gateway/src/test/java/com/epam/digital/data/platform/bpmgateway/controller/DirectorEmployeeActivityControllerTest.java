/*
 * Copyright 2026 EPAM Systems.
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

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.HistoryProcessResponse;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.response.RuntimeProcessResponse;
import com.epam.digital.data.platform.bpmgateway.exception.LegalRepresentativeAuthorizationException;
import com.epam.digital.data.platform.bpmgateway.service.DirectorEmployeeActivityService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class DirectorEmployeeActivityControllerTest extends BaseHistoryControllerTest {

  private static final UUID DELEGATION_ID = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
  private static final String BUSINESS_KEY = "bk-001";
  private static final String START_USER_ID = "some-start-user-id";

  @MockitoBean
  protected DirectorEmployeeActivityService directorEmployeeActivityService;

  @Test
  @DisplayName("GET history-instances returns 200 with process list")
  void getEmployeeHistoryInstances_shouldReturn200_whenValid() throws Exception {
    when(directorEmployeeActivityService.getEmployeeHistoryInstances(eq(DELEGATION_ID), any()))
        .thenReturn(List.of(buildHistoryResponse()));

    mockMvc.perform(get("/user-process-management/api/delegations/{id}/history-instances",
            DELEGATION_ID))
        .andExpectAll(
            status().isOk(),
            content().contentType(MediaType.APPLICATION_JSON),
            jsonPath("$[0].startUserId", is(START_USER_ID)),
            jsonPath("$[0].businessKey", is(BUSINESS_KEY)));
  }

  @Test
  @DisplayName("GET history-instances returns 403 when user is not legal representative")
  void getEmployeeHistoryInstances_shouldReturn403_whenNotLegalRepresentative() throws Exception {
    when(directorEmployeeActivityService.getEmployeeHistoryInstances(any(), any()))
        .thenThrow(new LegalRepresentativeAuthorizationException());

    mockMvc.perform(get("/user-process-management/api/delegations/{id}/history-instances",
            DELEGATION_ID))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("GET runtime-instances returns 200 with process list")
  void getEmployeeRuntimeInstances_shouldReturn200_whenValid() throws Exception {
    when(directorEmployeeActivityService.getEmployeeRuntimeInstances(eq(DELEGATION_ID), any()))
        .thenReturn(List.of(buildRuntimeResponse()));

    mockMvc.perform(get("/user-process-management/api/delegations/{id}/runtime-instances",
            DELEGATION_ID))
        .andExpectAll(
            status().isOk(),
            content().contentType(MediaType.APPLICATION_JSON),
            jsonPath("$[0].startUserId", is(START_USER_ID)),
            jsonPath("$[0].businessKey", is(BUSINESS_KEY)));
  }

  @Test
  @DisplayName("GET runtime-instances returns 403 when user is not legal representative")
  void getEmployeeRuntimeInstances_shouldReturn403_whenNotLegalRepresentative() throws Exception {
    when(directorEmployeeActivityService.getEmployeeRuntimeInstances(any(), any()))
        .thenThrow(new LegalRepresentativeAuthorizationException());

    mockMvc.perform(get("/user-process-management/api/delegations/{id}/runtime-instances",
            DELEGATION_ID))
        .andExpect(status().isForbidden());
  }

  private HistoryProcessResponse buildHistoryResponse() {
    var response = new HistoryProcessResponse();
    response.setStartUserId(START_USER_ID);
    response.setBusinessKey(BUSINESS_KEY);
    return response;
  }

  private RuntimeProcessResponse buildRuntimeResponse() {
    var response = new RuntimeProcessResponse();
    response.setStartUserId(START_USER_ID);
    response.setBusinessKey(BUSINESS_KEY);
    return response;
  }
}
