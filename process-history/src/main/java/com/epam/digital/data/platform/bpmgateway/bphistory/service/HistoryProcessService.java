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

import com.epam.digital.data.platform.bphistory.model.HistoryProcess;
import com.epam.digital.data.platform.bpmgateway.bphistory.exception.ApplicationNotFoundException;
import com.epam.digital.data.platform.bpmgateway.bphistory.mapper.HistoryProcessMapper;
import com.epam.digital.data.platform.bpmgateway.bphistory.model.ProcessInstanceStatus;
import com.epam.digital.data.platform.bpmgateway.bphistory.repository.ReadOnlyHistoryProcessRepository;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class HistoryProcessService {

  private static final Set<String> FINISHED_PROCESS_STATES = Set.of(
      ProcessInstanceStatus.COMPLETED.name(),
      ProcessInstanceStatus.EXTERNALLY_TERMINATED.name(),
      ProcessInstanceStatus.INTERNALLY_TERMINATED.name()
  );
  private static final Set<String> UNFINISHED_PROCESS_STATES = Set.of(
      ProcessInstanceStatus.ACTIVE.name(),
      ProcessInstanceStatus.PENDING.name(),
      ProcessInstanceStatus.SUSPENDED.name()
  );

  private final ReadOnlyHistoryProcessRepository readOnlyRepository;
  private final HistoryProcessMapper mapper;

  public List<HistoryProcess> getCompletedHistoryProcesses(String startUserId,
      Pageable pageable) {
    var historyProcesses = readOnlyRepository.findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(
        startUserId, FINISHED_PROCESS_STATES, pageable);
    return mapper.toDtoList(historyProcesses);
  }

  public List<HistoryProcess> getUncompletedHistoryProcesses(String startUserId, Pageable pageable) {
    var historyProcesses = readOnlyRepository.findAllByStartUserIdAndStateInAndSuperProcessInstanceIdIsNull(
        startUserId, UNFINISHED_PROCESS_STATES, pageable);
    return mapper.toDtoList(historyProcesses);
  }

  /**
   * History is written asynchronously (bpms -> Kafka -> history DB), so a just-started process may
   * not be visible yet. Not-found lookups are retried for a short window before giving up.
   */
  @Retryable(
      includes = ApplicationNotFoundException.class,
      maxRetriesString = "${history-lookup.max-retries:15}",
      delayString = "${history-lookup.delay:200}")
  public HistoryProcess getProcessByIdAndStartUserId(String processInstanceId, String startUserId) {
    log.info("Fetching history process by id and initiator: {}", processInstanceId);
    var historyProcess = readOnlyRepository.findFirstByProcessInstanceIdAndStartUserId(
        processInstanceId, startUserId)
        .orElseThrow(() -> {
          log.debug("Process not found or not owned by user. processInstanceId={}, userId={}",
              processInstanceId, startUserId);
          return new ApplicationNotFoundException(processInstanceId);
        });
    return mapper.toDto(historyProcess);
  }

  public void verifyProcessOwnership(String processInstanceId, String startUserId) {
    if (!readOnlyRepository.existsByProcessInstanceIdAndStartUserId(processInstanceId, startUserId)) {
      log.warn("Process not found or not owned by user. processInstanceId={}, userId={}",
          processInstanceId, startUserId);
      throw new ApplicationNotFoundException(processInstanceId);
    }
  }

  public long countUncompletedHistoryProcesses(String startUserId) {
    log.debug("Counting active process instances");
    var count = readOnlyRepository.countByStartUserIdAndStateIn(startUserId, UNFINISHED_PROCESS_STATES);
    log.debug("Counted {} active process instances", count);
    return count;
  }
}