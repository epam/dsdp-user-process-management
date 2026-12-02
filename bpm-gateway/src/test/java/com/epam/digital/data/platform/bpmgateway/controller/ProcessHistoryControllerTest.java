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

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.BpmHistoryTaskDto;
import com.epam.digital.data.platform.starter.security.dto.JwtClaimsDto;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class ProcessHistoryControllerTest extends BaseHistoryControllerTest {

  private static final String BASE_URL = "/api/history";

  @Test
  void expectListOfTasksWhenSuccessfulRequest() throws Exception {
    var task = BpmHistoryTaskDto.builder()
        .assignee(USER_ID.toString())
        .taskDefinitionKey(KEY)
        .build();
    var response = List.of(task);

    when(taskService.getHistoryTasks(any(), any())).thenReturn(response);
    when(jwtInfoProvider.getCurrentUserClaims()).thenReturn(new JwtClaimsDto());

    mockMvc
        .perform(get(BASE_URL + "/tasks"))
        .andExpectAll(
            status().isOk(),
            content().contentType(MediaType.APPLICATION_JSON),
            jsonPath("$[0].assignee", is(USER_ID.toString())),
            jsonPath("$[0].taskDefinitionKey", is(KEY)));
  }

  @Test
  void expectListOfProcessesWhenSuccessfulRequest() throws Exception {
    var process = new HistoryProcess();
    process.setStartUserId(USER_ID.toString());
    process.setBusinessKey(KEY);
    var response = List.of(process);

    when(processService.getCompletedHistoryProcesses(any(), any())).thenReturn(response);
    when(jwtInfoProvider.getCurrentUserClaims()).thenReturn(new JwtClaimsDto());

    mockMvc
        .perform(get(BASE_URL + "/process-instances"))
        .andExpectAll(
            status().isOk(),
            content().contentType(MediaType.APPLICATION_JSON),
            jsonPath("$[0].startUserId", is(USER_ID.toString())),
            jsonPath("$[0].businessKey", is(KEY)));
  }
}
