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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.ApplicationNotFoundException;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.ProcessInstanceStatus;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.ReadOnlyHistoryProcessRepository;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.entity.ReadOnlyBpmHistoryProcess;

import java.util.List;
import java.util.Optional;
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

import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
public class HistoryProcessServiceTest {

  private static final String PROCESS_INSTANCE_ID = "Test Process Instance Id";
  private static final String USER_ID = "1c3a24ec-22fd-5ae9-9686-bd976cf98de0";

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
        ProcessInstanceStatus.EXTERNALLY_TERMINATED.name(),
        ProcessInstanceStatus.INTERNALLY_TERMINATED.name()
    );

    var process = new ReadOnlyBpmHistoryProcess();
    process.setProcessInstanceId(PROCESS_INSTANCE_ID);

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
        .isEqualTo(PROCESS_INSTANCE_ID);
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
    process.setProcessInstanceId(PROCESS_INSTANCE_ID);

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
        .isEqualTo(PROCESS_INSTANCE_ID);
  }

  @Test
  @DisplayName("Scoped by-id lookup returns the application when the caller is its initiator")
  void getProcessByIdAndStartUserIdOrThrow_initiatorMatches_returnsProcess() {
    var process = new ReadOnlyBpmHistoryProcess();
    process.setProcessInstanceId(PROCESS_INSTANCE_ID);

    doReturn(Optional.of(process)).when(readOnlyRepo)
      .findFirstByProcessInstanceIdAndStartUserId(PROCESS_INSTANCE_ID, USER_ID);

    var result = service.getProcessByIdAndStartUserId(PROCESS_INSTANCE_ID, USER_ID);

    verify(readOnlyRepo).findFirstByProcessInstanceIdAndStartUserId(PROCESS_INSTANCE_ID, USER_ID);
    assertThat(result.getProcessInstanceId()).isEqualTo(PROCESS_INSTANCE_ID);
  }

  @Test
  @DisplayName("Scoped by-id lookup throws for a non-initiator (A2: no unscoped fallback)")
  void getProcessByIdAndStartUserId_foreignInitiator_throws() {
    var anotherUser = "another-user";

    doReturn(Optional.empty()).when(readOnlyRepo)
      .findFirstByProcessInstanceIdAndStartUserId(PROCESS_INSTANCE_ID, anotherUser);

    assertThatThrownBy(() -> service.getProcessByIdAndStartUserId(PROCESS_INSTANCE_ID, anotherUser))
      .isInstanceOf(ApplicationNotFoundException.class);

    verify(readOnlyRepo, never()).findAllByProcessInstanceIdIn(any());
  }

  @Test
  @DisplayName("Ownership verification passes when the caller is the initiator")
  void verifyProcessOwnership_initiatorMatches_doesNotThrow() {
    doReturn(true).when(readOnlyRepo)
      .existsByProcessInstanceIdAndStartUserId(PROCESS_INSTANCE_ID, USER_ID);

    service.verifyProcessOwnership(PROCESS_INSTANCE_ID, USER_ID);

    verify(readOnlyRepo).existsByProcessInstanceIdAndStartUserId(PROCESS_INSTANCE_ID, USER_ID);
    verify(readOnlyRepo, never()).findFirstByProcessInstanceIdAndStartUserId(any(), any());
  }

  @Test
  @DisplayName("Ownership verification throws for a non-initiator")
  void verifyProcessOwnership_foreignInitiator_throws() {
    var anotherUser = "another-user";

    doReturn(false).when(readOnlyRepo)
      .existsByProcessInstanceIdAndStartUserId(PROCESS_INSTANCE_ID, anotherUser);

    assertThatThrownBy(() -> service.verifyProcessOwnership(PROCESS_INSTANCE_ID, anotherUser))
      .isInstanceOf(ApplicationNotFoundException.class);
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