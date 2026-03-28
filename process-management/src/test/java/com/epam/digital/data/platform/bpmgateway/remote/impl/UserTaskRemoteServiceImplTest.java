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

package com.epam.digital.data.platform.bpmgateway.remote.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.bpmgateway.model.response.CompletedTaskResponse;
import com.epam.digital.data.platform.bpms.api.dto.DdmClaimTaskQueryDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmCompletedTaskDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmCountResultDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmTaskCountQueryDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmTaskQueryDto;
import com.epam.digital.data.platform.bpms.api.dto.DdmVariableValueDto;
import com.epam.digital.data.platform.bpms.client.TaskRestClient;
import com.epam.digital.data.platform.bpmgateway.mapper.UserTaskDtoMapper;
import com.epam.digital.data.platform.bpmgateway.model.request.Pageable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

@ExtendWith(MockitoExtension.class)
class UserTaskRemoteServiceImplTest {

  @Mock
  private TaskRestClient client;
  @Spy
  private UserTaskDtoMapper userTaskDtoMapper = Mappers.getMapper(UserTaskDtoMapper.class);
  @InjectMocks
  private UserTaskRemoteServiceImpl service;

  @Test
  void shouldSetCorrectProcessInstanceIdGetUserTasks() {
    var processInstanceId = "id";

    service.getUserTasks(processInstanceId, "assignee", new Pageable());

    var captor = ArgumentCaptor.forClass(DdmTaskQueryDto.class);
    verify(client).getTasksByParams(captor.capture(), any());
    var ddmTaskQueryDto = captor.getValue();
    assertThat(ddmTaskQueryDto.getProcessInstanceId()).isEqualTo(processInstanceId);
  }

  @Test
  void shouldSetCorrectProcessInstanceIdGetLightweightUserTasks() {
    var rootProcessInstanceId = "id";

    service.getLightweightUserTasks(rootProcessInstanceId, "assignee", new Pageable());

    var captor = ArgumentCaptor.forClass(DdmTaskQueryDto.class);
    verify(client).getLightweightTasksByParams(captor.capture(), any());
    var ddmTaskQueryDto = captor.getValue();
    assertThat(ddmTaskQueryDto.getRootProcessInstanceId()).isEqualTo(rootProcessInstanceId);
  }

  @Test
  void shouldCountCorrectUserTasksByAssignee() {
    var assignee = "assignee";

    when(client.getTaskCountByParams(any()))
        .thenReturn(DdmCountResultDto.builder().count(1).build());

    var actual = service.countUserTasks(assignee);

    var captor = ArgumentCaptor.forClass(DdmTaskCountQueryDto.class);
    verify(client).getTaskCountByParams(captor.capture());
    var ddmTaskQueryDto = captor.getValue();
    assertThat(ddmTaskQueryDto.getOrQueries()).hasSize(1);
    assertThat(ddmTaskQueryDto.getOrQueries().get(0).getAssignee()).isEqualTo(assignee);
    assertThat(actual.getCount()).isEqualTo(1);
  }

  @Test
  void shouldAssignUserTask() {
    var taskId = "id";
    var username = "username";

    service.assignUserTask(taskId, username);

    var captor = ArgumentCaptor.forClass(DdmClaimTaskQueryDto.class);
    verify(client).claimTaskById(eq(taskId), captor.capture());
    var capturedQueryDto = captor.getValue();
    assertThat(capturedQueryDto.getUserId()).isEqualTo(username);
  }

  @Test
  void shouldCompleteUserTask() {
    var taskId = "id";
    var processInstanceId = "processInstanceId";
    var taskVariables = Map.of("key", DdmVariableValueDto.builder().value("value").build());
    when(client.completeTaskById(eq(taskId), any()))
        .thenReturn(
            DdmCompletedTaskDto.builder().id(taskId).processInstanceId(processInstanceId).variables(taskVariables).build());

    var actual = service.completeTaskById(taskId);

    verify(client).completeTaskById(eq(taskId), any());
    assertThat(actual.getId()).isEqualTo(taskId);
    assertThat(actual.getProcessInstanceId()).isEqualTo(processInstanceId);
    assertThat(actual.getVariables())
        .isEqualTo(
            Map.of(
                "key",
                CompletedTaskResponse.VariableValueResponse.builder().value("value").build()));
  }
}
