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

package com.epam.digital.data.platform.bpmgateway.bphistory.mapper;

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.ProcessInstanceStatus;
import com.epam.digital.data.platform.starter.security.SystemRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class HistoryProcessMapperTest {

  private final HistoryProcessMapper historyProcessMapper = new HistoryProcessMapperImpl();

  @Test
  void expectStatusTitleToReturnExternallyTerminated() {
    var processHistoryDto = new HistoryProcess();
    processHistoryDto.setState("EXTERNALLY_TERMINATED");
    assertEquals(
        "process-instance.status.title.externally-terminated",
        historyProcessMapper.toStatusTitle(processHistoryDto, SystemRole.OFFICER));
  }

  @Test
  void expectStatusTitleToReturnCompleted() {
    var processHistoryDto = new HistoryProcess();
    processHistoryDto.setState("COMPLETED");
    assertEquals(
        "process-instance.status.title.completed",
        historyProcessMapper.toStatusTitle(processHistoryDto, SystemRole.OFFICER));
  }

  @ParameterizedTest
  @CsvSource(nullValues = "null", value = {
      "COMPLETED,             Cancelled by timeout,                       CANCELLED_BY_TIMEOUT",
      "COMPLETED,             Cancelled by applicant,                     CANCELLED_BY_APPLICANT",
      "COMPLETED,             ' cancelled BY applicant ',                 CANCELLED_BY_APPLICANT",
      "COMPLETED,             Callback hasn't been received,              CALLBACK_NOT_RECEIVED",
      "COMPLETED,             Application rejected,                       REJECTED",
      "COMPLETED,             Rejected,                                   REJECTED",
      "COMPLETED,             İmtina edildi,                              REJECTED",
      "COMPLETED,             ' İMTİNA EDİLDİ ',                          REJECTED",
      "COMPLETED,             Your application for Technopark residency has been rejected, REJECTED",
      "COMPLETED,             Payment was failed,                         PAYMENT_FAILED",
      "COMPLETED,             Terminated by user after execution error,   TERMINATED_BY_USER_ERROR",
      "COMPLETED,             Application approved,                       COMPLETED",
      "COMPLETED,             Payment was completed successfully,         COMPLETED",
      "COMPLETED,             null,                                       COMPLETED",
      "INTERNALLY_TERMINATED, Cancelled by applicant,                     INTERNALLY_TERMINATED",
      "EXTERNALLY_TERMINATED, Cancelled by applicant,                     EXTERNALLY_TERMINATED",
  })
  void expectHistoryStatusCodeFromStateAndCompletionResult(String state, String completionResult,
      ProcessInstanceStatus expected) {
    var processHistoryDto = new HistoryProcess();
    processHistoryDto.setState(state);
    processHistoryDto.setCompletionResult(completionResult);

    var status = historyProcessMapper.toModel(processHistoryDto, SystemRole.CITIZEN).getStatus();

    assertEquals(expected, status.getCode());
    assertEquals(completionResult == null || !"COMPLETED".equals(state)
            ? historyProcessMapper.toStatusTitle(processHistoryDto, SystemRole.CITIZEN)
            : completionResult,
        status.getTitle());
  }

  @Test
  void expectRuntimeStatusCodeToStayTheState() {
    var processHistoryDto = new HistoryProcess();
    processHistoryDto.setState("PENDING");
    processHistoryDto.setCompletionResult("Cancelled by applicant");

    assertEquals(ProcessInstanceStatus.PENDING, historyProcessMapper
        .toRuntimeModel(processHistoryDto, SystemRole.CITIZEN).getStatus().getCode());
  }

  @Test
  void expectMessageKeyReturnedFromObjectEnum() {
    var processHistoryDto = new HistoryProcess();
    processHistoryDto.setState("PENDING");
    assertEquals(
        "process-instance.status.title.pending",
        historyProcessMapper.toStatusTitle(processHistoryDto, SystemRole.OFFICER));
  }
}
