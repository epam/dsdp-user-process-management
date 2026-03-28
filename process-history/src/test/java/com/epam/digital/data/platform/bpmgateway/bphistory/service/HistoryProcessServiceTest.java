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

package com.epam.digital.data.platform.bpmgateway.bphistory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.ProcessInstanceStatus;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.ReadOnlyHistoryProcessRepository;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.ReadOnlyBpmHistoryProcess;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
public class HistoryProcessServiceTest {

  @Mock
  private ReadOnlyHistoryProcessRepository readOnlyRepo;
  @Spy
  private HistoryProcessMapper mapper = Mappers.getMapper(HistoryProcessMapper.class);

  @InjectMocks
  private HistoryProcessService service;

  @Test
  @DisplayName("Test for getCompletedHistoryProcesses with valid SecurityContext and Pageable")
  void getCompletedHistoryProcesses_givenValidSecurityContextAndPageable_returnsBpmHistoryProcessDtoList() {
    // Arrange
    var pageable = PageRequest.of(0, 10, Sort.by("startTime").descending());
    var userName = "TestUser";

    var expectedStates = Set.of(
        ProcessInstanceStatus.COMPLETED.name(),
        ProcessInstanceStatus.EXTERNALLY_TERMINATED.name()
    );

    var process = new ReadOnlyBpmHistoryProcess();
    process.setProcessInstanceId("Test Process Instance Id");

    var dtos = List.of(process);

    doReturn(dtos).when(readOnlyRepo)
        .findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(userName, expectedStates,
            pageable);

    // Act
    var result = service.getCompletedHistoryProcesses(userName, pageable);

    // Assert
    verify(readOnlyRepo).findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(userName,
        expectedStates, pageable);
    assertThat(result).hasSize(1)
        .element(0)
        .extracting(HistoryProcess::getProcessInstanceId)
        .isEqualTo("Test Process Instance Id");
  }

  @Test
  @DisplayName("Test for getUncompletedHistoryProcesses with valid SecurityContext and Pageable")
  void getUncompletedHistoryProcesses_givenValidSecurityContextAndPageable_returnsBpmHistoryProcessDtoList() {
    var pageable = PageRequest.of(0, 10, Sort.by("startTime").descending());
    var userName = "TestUser";

    var expectedStates = Set.of(
        ProcessInstanceStatus.ACTIVE.name(),
        ProcessInstanceStatus.PENDING.name(),
        ProcessInstanceStatus.SUSPENDED.name()
    );

    var process = new ReadOnlyBpmHistoryProcess();
    process.setProcessInstanceId("Test Process Instance Id");

    var dtos = List.of(process);

    doReturn(dtos).when(readOnlyRepo)
        .findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(userName, expectedStates,
            pageable);

    var result = service.getUncompletedHistoryProcesses(userName, pageable);

    verify(readOnlyRepo).findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(userName,
        expectedStates, pageable);
    assertThat(result).hasSize(1)
        .element(0)
        .extracting(HistoryProcess::getProcessInstanceId)
        .isEqualTo("Test Process Instance Id");
  }

  @Test
  @DisplayName("Test for getHistoryProcessById")
  void getHistoryProcessById() {
    var process = new ReadOnlyBpmHistoryProcess();
    process.setProcessInstanceId("Test Process Instance Id");

    var dtos = List.of(process);

    doReturn(dtos).when(readOnlyRepo)
        .findAllByProcessInstanceIdIn(Set.of("Test Process Instance Id"));

    var result = service.getHistoryProcessById("Test Process Instance Id");

    verify(readOnlyRepo).findAllByProcessInstanceIdIn(Set.of("Test Process Instance Id"));
    assertThat(result)
        .extracting(HistoryProcess::getProcessInstanceId)
        .isEqualTo("Test Process Instance Id");
  }

  @Test
  @DisplayName("Test for countUncompletedHistoryProcesses with valid SecurityContext")
  void countUncompletedHistoryProcesses_givenValidSecurityContextAndPageable_returnsBpmHistoryProcessDtoList() {
    var userName = "TestUser";

    var expectedStates = Set.of(
        ProcessInstanceStatus.ACTIVE.name(),
        ProcessInstanceStatus.PENDING.name(),
        ProcessInstanceStatus.SUSPENDED.name()
    );


    doReturn(2L).when(readOnlyRepo)
        .countByStartUserIdAndStateIn(userName, expectedStates);

    var result = service.countUncompletedHistoryProcesses(userName);

    verify(readOnlyRepo).countByStartUserIdAndStateIn(userName,
        expectedStates);
    assertThat(result)
        .isEqualTo(2L);
  }
}